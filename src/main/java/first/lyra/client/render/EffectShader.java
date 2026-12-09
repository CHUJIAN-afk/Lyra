package first.lyra.client.render;

import first.lyra.Lyra;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.lwjgl.opengl.GL33.*;

/** OpenGL program for Lyra passes that use instancing, HDR or integer texture data. */
public final class EffectShader implements AutoCloseable {
    private static final Pattern INCLUDE = Pattern.compile("(?m)^\\s*#moj_import\\s+<lyra:([^>]+)>\\s*$");
    private final Map<String, Uniform> uniforms = new HashMap<>();
    private final Map<String, Integer> textures = new LinkedHashMap<>();
    private final int program;
    private int[] savedTextures = new int[0];
    private int[] savedSamplers = new int[0];
    private int activeTexture;

    public EffectShader(ResourceManager resources, String vertex, String fragment) {
        int vs = compile(resources, vertex + ".vsh", GL_VERTEX_SHADER);
        int fs = 0;
        int linked = glCreateProgram();
        try {
            fs = compile(resources, fragment + ".fsh", GL_FRAGMENT_SHADER);
            glAttachShader(linked, vs);
            glAttachShader(linked, fs);
            glBindAttribLocation(linked, 0, "Position");
            glBindAttribLocation(linked, 1, "Color");
            glBindAttribLocation(linked, 2, "UV0");
            glBindAttribLocation(linked, 3, "UV1");
            glBindAttribLocation(linked, 4, "UV2");
            glBindAttribLocation(linked, 5, "Normal");
            glLinkProgram(linked);
            if (glGetProgrami(linked, GL_LINK_STATUS) == GL_FALSE) {
                throw new IllegalStateException(fragment + ": " + glGetProgramInfoLog(linked));
            }
        } catch (RuntimeException failure) {
            glDeleteProgram(linked);
            throw failure;
        } finally {
            glDeleteShader(vs);
            if (fs != 0) {
                glDeleteShader(fs);
            }
        }
        program = linked;
    }

    private static String source(ResourceManager resources, String path) throws IOException {
        try (var stream = resources.open(Lyra.rl("shaders/" + path))) {
            String code = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            var matcher = INCLUDE.matcher(code);
            var result = new StringBuilder();
            while (matcher.find()) {
                matcher.appendReplacement(result, Matcher.quoteReplacement(source(resources, "include/" + matcher.group(1))));
            }
            return matcher.appendTail(result).toString();
        }
    }

    private static int compile(ResourceManager resources, String path, int type) {
        String code;
        try {
            code = source(resources, "core/" + path);
        } catch (IOException exception) {
            throw new UncheckedIOException(path, exception);
        }
        int shader = glCreateShader(type);
        glShaderSource(shader, code);
        glCompileShader(shader);
        if (glGetShaderi(shader, GL_COMPILE_STATUS) == GL_FALSE) {
            String log = glGetShaderInfoLog(shader);
            glDeleteShader(shader);
            throw new IllegalStateException(path + ": " + log);
        }
        return shader;
    }

    public int getId() {
        return program;
    }

    public Uniform safeGetUniform(String name) {
        return uniforms.computeIfAbsent(name, key -> new Uniform(glGetUniformLocation(program, key)));
    }

    public void setSampler(String name, int texture) {
        textures.put(name, texture);
    }

    public void apply() {
        glUseProgram(program);
        activeTexture = glGetInteger(GL_ACTIVE_TEXTURE);
        if (savedTextures.length < textures.size()) {
            savedTextures = new int[textures.size()];
            savedSamplers = new int[textures.size()];
        }
        int unit = 0;
        for (var entry : textures.entrySet()) {
            glActiveTexture(GL_TEXTURE0 + unit);
            savedTextures[unit] = glGetInteger(GL_TEXTURE_BINDING_2D);
            savedSamplers[unit] = glGetInteger(GL_SAMPLER_BINDING);
            glBindSampler(unit, 0);
            glBindTexture(GL_TEXTURE_2D, entry.getValue());
            safeGetUniform(entry.getKey()).set(unit);
            unit++;
        }
        glActiveTexture(activeTexture);
    }

    public void clear() {
        for (int i = 0; i < textures.size(); i++) {
            glActiveTexture(GL_TEXTURE0 + i);
            glBindTexture(GL_TEXTURE_2D, savedTextures[i]);
            glBindSampler(i, savedSamplers[i]);
        }
        glActiveTexture(activeTexture);
    }

    public void close() {
        glDeleteProgram(program);
    }

    public final class Uniform {
        private final int location;

        private Uniform(int location) {
            this.location = location;
        }

        public void set(int value) {
            glUseProgram(program);
            glUniform1i(location, value);
        }

        public void set(int x, int y) {
            glUseProgram(program);
            glUniform2i(location, x, y);
        }

        public void set(float value) {
            glUseProgram(program);
            glUniform1f(location, value);
        }

        public void set(float x, float y) {
            glUseProgram(program);
            glUniform2f(location, x, y);
        }

        public void set(float x, float y, float z) {
            glUseProgram(program);
            glUniform3f(location, x, y, z);
        }

        public void set(float x, float y, float z, float w) {
            glUseProgram(program);
            glUniform4f(location, x, y, z, w);
        }

        public void set(Matrix4fc matrix) {
            glUseProgram(program);
            try (MemoryStack stack = MemoryStack.stackPush()) {
                glUniformMatrix4fv(location, false, matrix.get(stack.mallocFloat(16)));
            }
        }
    }
}
