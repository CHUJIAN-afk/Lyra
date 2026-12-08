package first.lyra.compat.component;

import java.util.function.Consumer;

/** 注入到 Item 的默认数据组件读取与修改接口。 */
public interface ILyraItemExtension {

    default DataComponentMap components() {
        throw new UnsupportedOperationException("Implemented via Mixin");
    }

    default void lyra$modifyDefaultComponents(Consumer<DataComponentPatch.Builder> modifier) {
        throw new UnsupportedOperationException("Implemented via Mixin");
    }
}
