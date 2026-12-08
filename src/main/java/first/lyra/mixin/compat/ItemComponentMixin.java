package first.lyra.mixin.compat;

import first.lyra.compat.component.DataComponentMap;
import first.lyra.compat.component.DataComponentPatch;
import first.lyra.compat.component.ILyraItemExtension;
import first.lyra.compat.component.ILyraItemPropertiesExtension;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.Consumer;

@Mixin(Item.class)
public class ItemComponentMixin implements ILyraItemExtension {

    @Unique
    private List<ILyraItemPropertiesExtension.PendingComponent<?>> lyra$pendingComponents = List.of();

    @Unique
    private @Nullable DataComponentMap lyra$defaultComponents;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void lyra$initComponents(Item.Properties properties, CallbackInfo ci) {
        lyra$pendingComponents = properties.lyra$getPendingComponents();
        if (lyra$pendingComponents.isEmpty()) {
            lyra$defaultComponents = DataComponentMap.EMPTY;
        }
    }

    @Override
    public DataComponentMap components() {
        if (lyra$defaultComponents == null) {
            DataComponentMap.Builder builder = DataComponentMap.builder();
            for (ILyraItemPropertiesExtension.PendingComponent<?> entry : lyra$pendingComponents) {
                entry.applyTo(builder);
            }
            lyra$defaultComponents = builder.build();
            lyra$pendingComponents = List.of();
        }
        return lyra$defaultComponents;
    }

    @Override
    public void lyra$modifyDefaultComponents(Consumer<DataComponentPatch.Builder> modifier) {
        DataComponentPatch.Builder builder = DataComponentPatch.builder();
        modifier.accept(builder);
        lyra$defaultComponents = components().applyPatch(builder.build());
    }
}
