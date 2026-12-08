package first.lyra.compat.component;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.event.IModBusEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.Consumer;
import java.util.stream.Stream;

/** 修改物品默认数据组件的事件，对齐 NeoForge 1.21.1 ModifyDefaultComponentsEvent。 */
public class ModifyDefaultComponentsEvent extends Event implements IModBusEvent {

    public Stream<Item> getAllItems() {
        return ForgeRegistries.ITEMS.getValues().stream();
    }

    public void modify(ItemLike item, Consumer<DataComponentPatch.Builder> modifier) {
        item.asItem().lyra$modifyDefaultComponents(modifier);
    }
}
