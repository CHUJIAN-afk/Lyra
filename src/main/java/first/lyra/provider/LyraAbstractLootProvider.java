package first.lyra.provider;

import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.data.GlobalLootModifierProvider;
import net.minecraftforge.common.loot.LootTableIdCondition;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.javafmlmod.FMLModContainer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 向箱子与实体战利品表追加战利品：子表生成到 with/ 下，再由全局战利品修饰器挂到目标表。
public abstract class LyraAbstractLootProvider {

    private final String modid;
    private final Map<ResourceLocation, List<LootPool.Builder>> entityLoot = new LinkedHashMap<>();
    private final Map<ResourceLocation, List<LootPool.Builder>> chestLoot = new LinkedHashMap<>();

    protected LyraAbstractLootProvider(String modid) {
        this.modid = modid;
    }

    public void init() {
        ModList.get().getModContainerById(modid).ifPresent(container -> {
            if (container instanceof FMLModContainer fml) {
                fml.getEventBus().addListener((GatherDataEvent event) -> {
                    loot();
                    DataGenerator generator = event.getGenerator();
                    PackOutput output = generator.getPackOutput();
                    generator.addProvider(event.includeServer(), new LootTables(output, modid, entityLoot, chestLoot));
                    generator.addProvider(event.includeServer(), new LootModifiers(output, modid, entityLoot.keySet(), chestLoot.keySet()));
                });
            }
        });
    }

    public abstract void loot();

    public void addEntityLoot(EntityType<?> entityType, LootPool.Builder builder) {
        entityLoot.computeIfAbsent(entityType.getDefaultLootTable(), key -> new ArrayList<>()).add(builder);
    }

    public void addChestLoot(ResourceLocation lootTable, LootPool.Builder builder) {
        chestLoot.computeIfAbsent(lootTable, key -> new ArrayList<>()).add(builder);
    }

    private static ResourceLocation subTable(String modid, ResourceLocation lootTable) {
        return new ResourceLocation(modid, "with/" + lootTable.getPath());
    }

    private static class LootTables extends LootTableProvider {

        private LootTables(PackOutput output, String modid, Map<ResourceLocation, List<LootPool.Builder>> entityLoot, Map<ResourceLocation, List<LootPool.Builder>> chestLoot) {
            super(output, Set.of(), List.of(
                    new SubProviderEntry(() -> subProvider(modid, entityLoot), LootContextParamSets.ENTITY),
                    new SubProviderEntry(() -> subProvider(modid, chestLoot), LootContextParamSets.CHEST)
            ));
        }

        private static LootTableSubProvider subProvider(String modid, Map<ResourceLocation, List<LootPool.Builder>> loot) {
            return output -> loot.forEach((lootTable, pools) -> {
                LootTable.Builder builder = LootTable.lootTable();
                pools.forEach(builder::withPool);
                output.accept(subTable(modid, lootTable), builder);
            });
        }
    }

    private static class LootModifiers extends GlobalLootModifierProvider {

        private final String modid;
        private final Set<ResourceLocation> entityLoot;
        private final Set<ResourceLocation> chestLoot;

        private LootModifiers(PackOutput output, String modid, Set<ResourceLocation> entityLoot, Set<ResourceLocation> chestLoot) {
            super(output, modid);
            this.modid = modid;
            this.entityLoot = entityLoot;
            this.chestLoot = chestLoot;
        }

        @Override
        protected void start() {
            addModifiers(entityLoot);
            addModifiers(chestLoot);
        }

        private void addModifiers(Set<ResourceLocation> lootTables) {
            lootTables.forEach(lootTable -> add(lootTable.getPath(), new LyraAddTableLootModifier(
                    new LootItemCondition[]{LootTableIdCondition.builder(lootTable).build()},
                    subTable(modid, lootTable))));
        }
    }
}
