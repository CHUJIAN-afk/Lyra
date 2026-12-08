package first.lyra.mixin.compat;

import first.lyra.compat.component.DataComponentType;
import first.lyra.compat.component.ILyraItemPropertiesExtension;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@Mixin(Item.Properties.class)
public class ItemPropertiesComponentMixin implements ILyraItemPropertiesExtension {

    @Unique
    private @Nullable List<PendingComponent<?>> lyra$pendingComponents;

    @Override
    public <T> Item.Properties component(Supplier<? extends DataComponentType<T>> type, T value) {
        if (lyra$pendingComponents == null) {
            lyra$pendingComponents = new ArrayList<>();
        }
        lyra$pendingComponents.add(new PendingComponent<>(type, value));
        return (Item.Properties) (Object) this;
    }

    @Override
    public List<PendingComponent<?>> lyra$getPendingComponents() {
        return lyra$pendingComponents != null ? List.copyOf(lyra$pendingComponents) : List.of();
    }
}
