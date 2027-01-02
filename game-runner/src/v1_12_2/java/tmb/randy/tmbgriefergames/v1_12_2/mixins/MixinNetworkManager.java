package tmb.randy.tmbgriefergames.v1_12_2.mixins;

import io.netty.util.concurrent.Future;
import io.netty.util.concurrent.GenericFutureListener;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tmb.randy.tmbgriefergames.v1_12_2.ItemGuard;

/** All ways to send a packet end in dispatchPacket, also for other mods and for queued packets. */
@Mixin(NetworkManager.class)
public class MixinNetworkManager {

    @Inject(method = "dispatchPacket", at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectItems(Packet<?> packet,
        GenericFutureListener<? extends Future<? super Void>>[] listeners, CallbackInfo ci) {
        if (ItemGuard.blocksPacket(packet))
            ci.cancel();
    }
}
