package first.lyra.compat.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import first.lyra.compat.network.ByteBufCodecs;
import first.lyra.compat.network.StreamCodec;
import io.netty.buffer.ByteBuf;

/** 不可破坏组件，对齐 1.21.1 net.minecraft.world.item.component.Unbreakable。 */
public record Unbreakable(boolean showInTooltip) {

    public static final Codec<Unbreakable> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("show_in_tooltip", true).forGetter(Unbreakable::showInTooltip)
    ).apply(instance, Unbreakable::new));

    public static final StreamCodec<ByteBuf, Unbreakable> STREAM_CODEC = ByteBufCodecs.BOOL.map(Unbreakable::new, Unbreakable::showInTooltip);
}
