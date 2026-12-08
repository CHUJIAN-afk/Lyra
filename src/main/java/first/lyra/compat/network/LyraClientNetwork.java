package first.lyra.compat.network;

import first.lyra.client.render.CameraShake;
import first.lyra.compat.attachment.AttachmentStorage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/** 仅客户端网络辅助，隔离 Minecraft 客户端类访问以避免服务端静态分析崩溃。 */
@OnlyIn(Dist.CLIENT)
public final class LyraClientNetwork {

    private LyraClientNetwork() {
    }

    public static @Nullable Player clientPlayer() {
        return Minecraft.getInstance().player;
    }

    public static @Nullable RegistryAccess clientRegistryAccess() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) {
            return minecraft.level.registryAccess();
        }
        if (minecraft.getConnection() != null) {
            return minecraft.getConnection().registryAccess();
        }
        return null;
    }

    public static void applyEntityAttachmentSync(int entityId, ResourceLocation attachmentId, boolean initialSync, byte[] data) {
        Level level = Minecraft.getInstance().level;
        if (level != null) {
            Entity entity = level.getEntity(entityId);
            if (entity != null) {
                AttachmentStorage.handleClientSync(entity, attachmentId, initialSync, data, level.registryAccess());
            }
        }
    }

    public static void applyCameraShake(float amount) {
        CameraShake.add(amount);
    }
}
