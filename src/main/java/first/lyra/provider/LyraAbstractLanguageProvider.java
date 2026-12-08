package first.lyra.provider;

import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.LanguageProvider;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.javafmlmod.FMLModContainer;

import java.util.HashMap;
import java.util.Map;

public abstract class LyraAbstractLanguageProvider {

    private final String modid;
    private final Map<String, String> zh_cnLang = new HashMap<>();
    private final Map<String, String> en_usLang = new HashMap<>();

    protected LyraAbstractLanguageProvider(String modid) {
        this.modid = modid;
    }

    public void init() {
        ModList.get().getModContainerById(modid).ifPresent(container -> {
            if (container instanceof FMLModContainer fml) {
                fml.getEventBus().addListener((GatherDataEvent event) -> {
                    translations();
                    DataGenerator generator = event.getGenerator();
                    PackOutput output = generator.getPackOutput();
                    boolean client = event.includeClient();
                    generator.addProvider(client, new Provider(output, modid, "zh_cn", zh_cnLang));
                    generator.addProvider(client, new Provider(output, modid, "en_us", en_usLang));
                });
            }
        });
    }

    public abstract void translations();

    public void lang(String key, String zh_cn, String en_us) {
        zh_cnLang.put(key, zh_cn);
        en_usLang.put(key, en_us);
    }

    public static class Provider extends LanguageProvider {

        public final Map<String, String> extraLang;

        public Provider(PackOutput output, String modid, String locale, Map<String, String> extraLang) {
            super(output, modid, locale);
            this.extraLang = extraLang;
        }

        @Override
        protected void addTranslations() {
            extraLang.forEach(this::add);
        }
    }
}
