package first.lyra.compat.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.Nullable;

/** 携带 RegistryAccess 的网络缓冲区，对齐 1.21.1 RegistryFriendlyByteBuf。 */
public class RegistryFriendlyByteBuf extends FriendlyByteBuf {

    private final @Nullable RegistryAccess registryAccess;

    public RegistryFriendlyByteBuf(ByteBuf source, @Nullable RegistryAccess registryAccess) {
        super(source);
        this.registryAccess = registryAccess;
    }

    public @Nullable RegistryAccess registryAccess() {
        return registryAccess;
    }
}
