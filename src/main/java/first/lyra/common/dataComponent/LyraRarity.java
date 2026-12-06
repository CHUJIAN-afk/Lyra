package first.lyra.common.dataComponent;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import first.lyra.Lyra;
import first.lyra.client.tooltip.RarityTextRenderers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLLoader;

import java.util.Optional;

public record LyraRarity(int color, Optional<ResourceLocation> textEffect) {
    public static final LyraRarity Gray = new LyraRarity(0x828282);
    public static final LyraRarity White = new LyraRarity(0xFFFFFF);
    public static final LyraRarity Blue = new LyraRarity(0x9696FF);
    public static final LyraRarity Green = new LyraRarity(0x96FF96);
    public static final LyraRarity Orange = new LyraRarity(0xFFC896);
    public static final LyraRarity LightRed = new LyraRarity(0xFF9696);
    public static final LyraRarity Pink = new LyraRarity(0xFF96FF);
    public static final LyraRarity LightPurple = new LyraRarity(0xD2A0FF);
    public static final LyraRarity Lime = new LyraRarity(0x96FF0A);
    public static final LyraRarity Yellow = new LyraRarity(0xFFFF0A);
    public static final LyraRarity Cyan = new LyraRarity(0x05C8FF);
    public static final LyraRarity Red = new LyraRarity(0xFF2864);
    public static final LyraRarity Purple = new LyraRarity(0xB428FF);
    public static final LyraRarity Rainbow = new LyraRarity(-1, Lyra.rl("rainbow"));

    public static final Codec<LyraRarity> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("color").forGetter(rarity -> rarity.color),
            ResourceLocation.CODEC.optionalFieldOf("text_effect").forGetter(LyraRarity::textEffect)
    ).apply(instance, LyraRarity::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, LyraRarity> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public LyraRarity(int color) {
        this(color, Optional.empty());
    }

    public LyraRarity(int color, ResourceLocation textEffect) {
        this(color, Optional.of(textEffect));
    }

    @Override
    public int color() {
        if (textEffect.isPresent() && FMLLoader.getDist().isClient()) {
            return RarityTextRenderers.color(textEffect.get(), color);
        }
        return color;
    }
}
