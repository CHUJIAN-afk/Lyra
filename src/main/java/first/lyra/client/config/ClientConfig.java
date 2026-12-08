package first.lyra.client.config;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.ForgeConfigSpec;

@OnlyIn(Dist.CLIENT)
public class ClientConfig {

    private static final ForgeConfigSpec.Builder Builder = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue AlphaModify = Builder.define("alpha_modify", true);

    public static final ForgeConfigSpec.BooleanValue DebugMode = Builder.define("debug_mode", false);

    public static final ForgeConfigSpec.BooleanValue DynamicLights = Builder.define("dynamic_lights", true);
    public static final ForgeConfigSpec.IntValue MaxLights = Builder.defineInRange("max_lights", 128, 1, 512);
    public static final ForgeConfigSpec.BooleanValue Bloom = Builder.define("bloom", true);
    public static final ForgeConfigSpec.BooleanValue BloomWithShaders = Builder.define("bloom_with_shaders", true);
    public static final ForgeConfigSpec.IntValue BloomLevels = Builder.defineInRange("bloom_levels", 5, 2, 10);
    public static final ForgeConfigSpec.DoubleValue BloomThreshold = Builder.defineInRange("bloom_threshold", 1.001, 0.0, 10.0);
    public static final ForgeConfigSpec.DoubleValue BloomStrength = Builder.defineInRange("bloom_strength", 0.7, 0.0, 2.0);

    public static final ForgeConfigSpec Spec = Builder.build();
}
