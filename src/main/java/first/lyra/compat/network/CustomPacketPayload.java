package first.lyra.compat.network;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/** 独立实现的 1.21.1 CustomPacketPayload 接口。 */
public interface CustomPacketPayload {

    @NotNull Type<? extends CustomPacketPayload> type();

    record Type<T extends CustomPacketPayload>(ResourceLocation id) {
    }
}
