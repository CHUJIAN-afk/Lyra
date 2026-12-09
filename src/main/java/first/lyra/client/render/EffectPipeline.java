package first.lyra.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import static org.lwjgl.opengl.GL33.*;
import com.mojang.blaze3d.vertex.VertexFormat;
import first.lyra.client.config.ClientConfig;
import net.minecraft.client.Minecraft;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.util.ArrayList;
import java.util.List;

public final class EffectPipeline {

    private static final List<HdrTarget> levels = new ArrayList<>();
    private static int meshVao;
    private static int meshVbo;
    private static int meshEbo;
    private static int fullscreenVao;
    private static HdrTarget highlight;
    private static HdrTarget output;
    private static EffectShader extractShader;
    private static EffectShader downsampleShader;
    private static EffectShader upsampleShader;
    private static EffectShader compositeShader;
    private static EffectShader textureShader;
    private static EffectShader resolveShader;

    public static void setTextureShader(EffectShader shader) {
        textureShader = shader;
    }

    public static void setResolveShader(EffectShader shader) {
        resolveShader = shader;
    }

    public static EffectShader textureShader() {
        return textureShader;
    }

    public static void composite(RenderTarget source) {
        var main = Minecraft.getInstance().getMainRenderTarget();
        composite(source, main, false);
        HdrTarget.bind(main, true);
    }

    public static void composite(RenderTarget source, RenderTarget target, boolean accumulateAlpha) {
        RenderState state = new RenderState();
        HdrTarget.bind(target, true);
        glDisable(GL_SCISSOR_TEST);
        glDisable(GL_DEPTH_TEST);
        glDepthMask(false);
        glDisable(GL_CULL_FACE);
        glEnable(GL_BLEND);
        glBlendEquation(GL14.GL_FUNC_ADD);
        glBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA,
                accumulateAlpha ? GL11.GL_ONE : GL11.GL_ZERO, accumulateAlpha ? GL11.GL_ONE_MINUS_SRC_ALPHA : GL11.GL_ONE);
        glColorMask(true, true, true, accumulateAlpha);
        resolveShader.setSampler("Source", HdrTarget.color(source));
        resolveShader.apply();
        drawFullscreenQuad();
        resolveShader.clear();
        state.restore();
    }

    public static void setExtractShader(EffectShader shader) {
        extractShader = shader;
    }

    public static void setDownsampleShader(EffectShader shader) {
        downsampleShader = shader;
    }

    public static void setUpsampleShader(EffectShader shader) {
        upsampleShader = shader;
    }

    public static void setCompositeShader(EffectShader shader) {
        compositeShader = shader;
    }

    public static void drawFullscreenQuad() {
        if (fullscreenVao == 0) {
            fullscreenVao = glGenVertexArrays();
        }
        int previous = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        glBindVertexArray(fullscreenVao);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        glBindVertexArray(previous);
    }

    public static void draw(com.mojang.blaze3d.vertex.MeshData mesh) {
        try (mesh) {
            var state = mesh.drawState();
            var format = state.format();
            int previousVao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
            int previousVbo = glGetInteger(GL_ARRAY_BUFFER_BINDING);
            if (meshVao == 0) {
                meshVao = glGenVertexArrays();
                meshVbo = glGenBuffers();
                meshEbo = glGenBuffers();
            }
            glBindVertexArray(meshVao);
            glBindBuffer(GL_ARRAY_BUFFER, meshVbo);
            glBufferData(GL_ARRAY_BUFFER, mesh.vertexBuffer(), GL_STREAM_DRAW);
            for (var element : format.getElements()) {
                int type = switch (element.type()) {
                    case FLOAT -> GL_FLOAT;
                    case UBYTE -> GL_UNSIGNED_BYTE;
                    case BYTE -> GL_BYTE;
                    case USHORT -> GL_UNSIGNED_SHORT;
                    case SHORT -> GL_SHORT;
                    case UINT -> GL_UNSIGNED_INT;
                    case INT -> GL_INT;
                };
                glEnableVertexAttribArray(element.id());
                if (type != GL_FLOAT && !element.normalized()) {
                    glVertexAttribIPointer(element.id(), element.count(), type, format.getVertexSize(), format.getOffset(element));
                } else {
                    glVertexAttribPointer(element.id(), element.count(), type, element.normalized(), format.getVertexSize(), format.getOffset(element));
                }
            }
            if (state.mode() == VertexFormat.Mode.QUADS) {
                glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, meshEbo);
                var indices = mesh.indexBuffer();
                if (indices == null) {
                    var data = org.lwjgl.system.MemoryUtil.memAllocInt(state.indexCount());
                    for (int i = 0; i < state.vertexCount(); i += 4) {
                        data.put(i).put(i + 1).put(i + 2).put(i + 2).put(i + 3).put(i);
                    }
                    glBufferData(GL_ELEMENT_ARRAY_BUFFER, data.flip(), GL_STREAM_DRAW);
                    org.lwjgl.system.MemoryUtil.memFree(data);
                    glDrawElements(GL_TRIANGLES, state.indexCount(), GL_UNSIGNED_INT, 0L);
                } else {
                    glBufferData(GL_ELEMENT_ARRAY_BUFFER, indices, GL_STREAM_DRAW);
                    glDrawElements(GL_TRIANGLES, state.indexCount(), state.indexType() == VertexFormat.IndexType.SHORT ? GL_UNSIGNED_SHORT : GL_UNSIGNED_INT, 0L);
                }
            } else {
                glDrawArrays(GL_TRIANGLES, 0, state.vertexCount());
            }
            for (var element : format.getElements()) {
                glDisableVertexAttribArray(element.id());
            }
            glBindVertexArray(previousVao);
            glBindBuffer(GL_ARRAY_BUFFER, previousVbo);
        }
    }

    public static RenderTarget bloom(RenderTarget source) {
        RenderTarget result = source;
        if (ClientConfig.Bloom.get() && (!IrisCompat.isUsingShaderPack() || ClientConfig.BloomWithShaders.get())) {
            RenderState state = new RenderState();
            glDisable(GL_SCISSOR_TEST);
            glColorMask(true, true, true, true);
            glDisable(GL_DEPTH_TEST);
            glDepthMask(false);
            glDisable(GL_BLEND);
            glDisable(GL_CULL_FACE);
            int count = ClientConfig.BloomLevels.get();
            while (levels.size() > count) {
                levels.removeLast().destroyBuffers();
            }
            highlight = HdrTarget.resize(highlight, Math.max(1, source.width / 2), Math.max(1, source.height / 2), false);
            highlight.bindWrite(true);
            extractShader.setSampler("Source", HdrTarget.color(source));
            extractShader.safeGetUniform("Threshold").set(ClientConfig.BloomThreshold.get().floatValue());
            extractShader.apply();
            drawFullscreenQuad();
            extractShader.clear();
            RenderTarget input = highlight;
            for (int i = 0; i < count; i++) {
                HdrTarget level = HdrTarget.resize(i < levels.size() ? levels.get(i) : null,
                        Math.max(1, input.width / 2), Math.max(1, input.height / 2), false);
                if (i == levels.size()) {
                    levels.add(level);
                } else {
                    levels.set(i, level);
                }
                level.bindWrite(true);
                downsampleShader.setSampler("Source", HdrTarget.color(input));
                downsampleShader.safeGetUniform("TexelSize").set(1f / input.width, 1f / input.height);
                downsampleShader.apply();
                drawFullscreenQuad();
                downsampleShader.clear();
                input = level;
            }
            glEnable(GL_BLEND);
            glBlendEquation(GL14.GL_FUNC_ADD);
            glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
            for (int i = levels.size() - 2; i >= 0; i--) {
                levels.get(i).bindWrite(true);
                upsampleShader.setSampler("Source", levels.get(i + 1).getColorTextureId());
                upsampleShader.apply();
                drawFullscreenQuad();
                upsampleShader.clear();
            }
            glDisable(GL_BLEND);
            output = HdrTarget.resize(output, source.width, source.height, false);
            output.bindWrite(true);
            compositeShader.setSampler("Source", HdrTarget.color(source));
            compositeShader.setSampler("Bloom", levels.getFirst().getColorTextureId());
            compositeShader.safeGetUniform("Strength").set(ClientConfig.BloomStrength.get().floatValue());
            compositeShader.safeGetUniform("Threshold").set(ClientConfig.BloomThreshold.get().floatValue());
            compositeShader.apply();
            drawFullscreenQuad();
            compositeShader.clear();
            state.restore();
            result = output;
        }
        return result;
    }

    public static void close() {
        HdrTarget.releaseBindings();
        if (meshVao != 0) {
            glDeleteVertexArrays(meshVao);
            glDeleteBuffers(meshVbo);
            glDeleteBuffers(meshEbo);
            meshVao = 0;
        }
        if (fullscreenVao != 0) {
            glDeleteVertexArrays(fullscreenVao);
            fullscreenVao = 0;
        }
        for (HdrTarget level : levels) {
            level.destroyBuffers();
        }
        levels.clear();
        if (highlight != null) {
            highlight.destroyBuffers();
            highlight = null;
        }
        if (output != null) {
            output.destroyBuffers();
            output = null;
        }
    }
}
