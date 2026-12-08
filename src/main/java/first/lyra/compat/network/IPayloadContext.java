package first.lyra.compat.network;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkDirection;

import java.util.concurrent.CompletableFuture;

/** 载荷处理上下文，封装线程调度与收发侧玩家查询。 */
public interface IPayloadContext {

    CompletableFuture<Void> enqueueWork(Runnable task);

    Player player();

    NetworkDirection direction();
}
