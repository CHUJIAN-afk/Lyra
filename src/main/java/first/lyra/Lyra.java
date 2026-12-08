package first.lyra;

import com.tterrag.registrate.Registrate;
import com.tterrag.registrate.util.nullness.NonNullSupplier;
import first.lyra.client.LyraClientSetup;
import first.lyra.compat.component.DataComponents;
import first.lyra.compat.component.ModifyDefaultComponentsEvent;
import first.lyra.compat.network.LyraNetwork;
import first.lyra.compat.network.RegisterPayloadHandlersEvent;
import first.lyra.compat.registry.LyraCompatRegistries;
import first.lyra.register.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Lyra.MODID)
public class Lyra {

    public static final String MODID = "lyra";
    public static final NonNullSupplier<Registrate> REGISTRATE = NonNullSupplier.lazy(() -> Registrate.create(MODID));

    public static ResourceLocation rl(String path) {
        return new ResourceLocation(MODID, path.toLowerCase());
    }

    public Lyra() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        LyraCompatRegistries.init();
        DataComponents.init(modBus);
        LyraAttachmentRegister.init();
        LyraAttributeRegister.init();
        LyraDataComponentRegister.init();
        LyraParticleRegister.init();
        LyraRegistries.init();
        LyraRarityRegister.init(modBus);
        LyraDamageRegister.init(modBus);
        LyraLootModifierRegister.init(modBus);
        new LyraLanguageProvider(MODID).init();
        new LyraLootProvider(MODID).init();
        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onLoadComplete);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> LyraClientSetup::init);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModLoader.get().postEvent(new RegisterPayloadHandlersEvent());
            LyraNetwork.initChannel();
        });
    }

    private void onLoadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(() -> ModLoader.get().postEvent(new ModifyDefaultComponentsEvent()));
    }
}
