package first.lyra.api;

import first.lyra.Lyra;
import first.lyra.MinecraftTestBootstrap;
import first.lyra.client.light.DynamicLight;
import first.lyra.client.render.AfterimageContext;
import first.lyra.client.render.Color;
import first.lyra.client.render.ModelContext;
import first.lyra.client.tooltip.LyraTooltipHandler;
import first.lyra.client.tooltip.RarityTextRenderer;
import first.lyra.client.tooltip.RarityTextRenderers;
import first.lyra.client.tooltip.TooltipProvider;
import first.lyra.common.dataComponent.LyraRarity;
import first.lyra.common.summonMark.SummonMarkInstance;
import first.lyra.common.summonMark.SummonMarkType;
import first.lyra.compat.attribute.AttributeCompat;
import first.lyra.register.LyraRegistries;
import first.lyra.register.SimpleMobEffectBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** 验证属性适配、药水效果构建器、召唤标记、稀有度渲染器、提示优先级与渲染上下文构建器。 */
class AttributeEffectAndTooltipApiTest {

    @BeforeAll
    static void bootstrap() {
        MinecraftTestBootstrap.ensureBootstrapped();
    }

    @AfterEach
    void cleanup() {
        LyraRegistries.RARITIES.clearFallbackForTest();
        RarityTextRenderers.clearForTest();
        LyraTooltipHandler.clearForTest();
    }

    @Test
    void attributeCompatDeterministicUuidAndOperations() {
        ResourceLocation idA = Lyra.rl("modifier_a");
        ResourceLocation idB = Lyra.rl("modifier_b");
        UUID uuid1 = AttributeCompat.idToUuid(idA);
        UUID uuid2 = AttributeCompat.idToUuid(Lyra.rl("modifier_a"));
        UUID uuidB = AttributeCompat.idToUuid(idB);

        assertEquals(uuid1, uuid2);
        assertNotEquals(uuid1, uuidB);
        assertEquals(AttributeModifier.Operation.ADDITION, AttributeCompat.ADD_VALUE);
        assertEquals(AttributeModifier.Operation.MULTIPLY_BASE, AttributeCompat.ADD_MULTIPLIED_BASE);
        assertEquals(AttributeModifier.Operation.MULTIPLY_TOTAL, AttributeCompat.ADD_MULTIPLIED_TOTAL);

        AttributeModifier modifier = AttributeCompat.create(idA, 3.5, AttributeCompat.ADD_MULTIPLIED_BASE);
        assertEquals(uuid1, modifier.getId());
        assertEquals(idA.toString(), modifier.getName());
        assertEquals(3.5, modifier.getAmount(), 1e-6);
        assertEquals(AttributeModifier.Operation.MULTIPLY_BASE, modifier.getOperation());
    }

    @Test
    void simpleMobEffectBuilderConstantAndCurveModifiers() {
        Attribute speedAttr = new RangedAttribute("attribute.lyra.test_speed", 0.1, 0.0, 10.0);
        Attribute attackAttr = new RangedAttribute("attribute.lyra.test_attack", 1.0, 0.0, 100.0);
        AtomicInteger tickedAmplifier = new AtomicInteger(-1);

        MobEffect effect = new SimpleMobEffectBuilder(MobEffectCategory.BENEFICIAL, 0x3366FF)
                .shouldApplyEffectTickThisTick((duration, amp) -> duration % 10 == 0)
                .applyEffectTick((entity, amp) -> tickedAmplifier.set(amp))
                .addAttributeModifier(speedAttr, Lyra.rl("flat_speed"), 0.2, AttributeCompat.ADD_MULTIPLIED_BASE)
                .addAttributeModifier(attackAttr, Lyra.rl("curve_attack"), amp -> 2.0 + amp * amp, AttributeCompat.ADD_VALUE)
                .build();

        assertEquals(MobEffectCategory.BENEFICIAL, effect.getCategory());
        assertEquals(0x3366FF, effect.getColor());
        assertTrue(effect.isDurationEffectTick(20, 0));
        assertFalse(effect.isDurationEffectTick(15, 0));

        effect.applyEffectTick(null, 3);
        assertEquals(3, tickedAmplifier.get());

        AttributeModifier speedMod = effect.getAttributeModifiers().get(speedAttr);
        AttributeModifier attackMod = effect.getAttributeModifiers().get(attackAttr);
        assertNotNull(speedMod);
        assertNotNull(attackMod);

        // 原版线性缩放: amount * (amplifier + 1)
        assertEquals(0.6, effect.getAttributeModifierValue(2, speedMod), 1e-6);
        // 自定义曲线函数: 2 + amp^2
        assertEquals(2.0, effect.getAttributeModifierValue(0, attackMod), 1e-6);
        assertEquals(6.0, effect.getAttributeModifierValue(2, attackMod), 1e-6);
        assertEquals(27.0, effect.getAttributeModifierValue(5, attackMod), 1e-6);
    }

    @Test
    void summonMarkTypeHooksAndTooltips() {
        AtomicInteger postHits = new AtomicInteger();
        SummonMarkType markType = new SummonMarkType(
                Lyra.rl("mark_test"),
                4.5f,
                2.0f,
                0.25f,
                null,
                (tracker, inst, target, source, dmg) -> dmg * 1.5f,
                (tracker, inst, target, source, dmg) -> postHits.incrementAndGet(),
                null
        );

        SummonMarkInstance instance = markType.createInstance(null, null);
        assertEquals(200, instance.getDuration());
        assertFalse(instance.isUsed());
        instance.setUsed(true);
        assertTrue(instance.isUsed());

        assertEquals(15.0f, markType.damagePre(null, instance, null, null, 10.0f), 1e-5f);
        markType.damagePost(null, instance, null, null, 15.0f);
        assertEquals(1, postHits.get());
        assertEquals(3, markType.getTooltips().size());
    }

    @Test
    void rarityTextRenderersAndTooltipPriorityOrder() {
        LyraRarity mythic = new LyraRarity();
        LyraRarity unregistered = new LyraRarity();
        ResourceLocation mythicId = Lyra.rl("test_mythic");
        LyraRegistries.RARITIES.registerFallback(mythicId, mythic);

        assertThrows(IllegalArgumentException.class, () -> RarityTextRenderers.register(unregistered, 0xFFFF0000));
        assertThrows(IllegalStateException.class, () -> RarityTextRenderers.get(mythicId));

        RarityTextRenderers.register(mythic, 0xFF123456);
        assertThrows(IllegalStateException.class, () -> RarityTextRenderers.register(mythic, 0xFF654321));

        RarityTextRenderer renderer = RarityTextRenderers.get(mythicId);
        assertNotNull(renderer);
        TextColor color = RarityTextRenderers.nameColor(mythicId, null);
        assertNotNull(color);
        assertEquals(0x123456, color.getValue());

        LyraTooltipHandler.register(new TooltipProvider(10, (stack, player) -> List.of(Component.literal("late"))));
        LyraTooltipHandler.register(new TooltipProvider(-5, (stack, player) -> List.of(Component.literal("early"))));
        LyraTooltipHandler.register(new TooltipProvider(0, (stack, player) -> List.of()));
        LyraTooltipHandler.register(new TooltipProvider(1, (stack, player) -> List.of(Component.literal("mid"))));

        List<String> lines = LyraTooltipHandler.collect(null, null).stream().map(Component::getString).toList();
        assertEquals(List.of("early", "mid", "late"), lines);
    }

    @Test
    void renderDataValueObjectsAndBuilders() {
        Color opaque = Color.ofOpaque(0x123456);
        assertEquals(255, opaque.getAlpha());
        assertEquals(0x12, opaque.getRed());
        assertEquals(0x34, opaque.getGreen());
        assertEquals(0x56, opaque.getBlue());

        Color clamped = Color.ofARGB(2.0f, -1.0f, 0.5f, 1.0f);
        assertEquals(255, clamped.getAlpha());
        assertEquals(0, clamped.getRed());
        assertEquals(127, clamped.getGreen());
        assertEquals(255, clamped.getBlue());

        DynamicLight light = new DynamicLight()
                .at(1, 2, 3)
                .color(255, 128, 0)
                .intensity(2.5f)
                .range(12f)
                .spot(15f, 35f)
                .direction(0, 0, 1)
                .startRadius(0.5f)
                .sourceRadius(0.2f)
                .volumetric(0.8f)
                .shadows(true);
        assertTrue(light.spotlight);
        assertTrue(light.castShadows);
        assertEquals(12f, light.range);
        light.reset();
        assertFalse(light.spotlight);
        assertFalse(light.castShadows);
        assertEquals(8f, light.range);

        ModelContext model = new ModelContext().scale(2f).translateOffset(1, 2, 3).rotationOffset(10, 20, 30).alphaDistanceFactor(0.5f);
        assertEquals(2f, model.scaleY);
        assertEquals(30f, model.rollOffset);
        assertEquals(0.5f, model.alphaDistanceFactor);

        AfterimageContext afterimage = new AfterimageContext().color(opaque).alpha(0.7f).lifetime(15);
        assertEquals(opaque, afterimage.color);
        assertEquals(0.7f, afterimage.alpha);
        assertEquals(15, afterimage.lifetime);
    }
}
