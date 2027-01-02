package tmb.randy.tmbgriefergames.v1_12_2.mixins;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.SPacketJoinGame;
import net.minecraft.network.play.server.SPacketHeldItemChange;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tmb.randy.tmbgriefergames.v1_12_2.ItemGuard;

/** Follows the slot that the server selects by itself. */
@Mixin(NetHandlerPlayClient.class)
public class MixinNetHandlerPlayClient {

    @Inject(method = "handleJoinGame", at = @At("TAIL"))
    private void tmbgriefergames$resetSlot(SPacketJoinGame packet, CallbackInfo ci) {
        ItemGuard.resetServerSlot();
    }

    @Inject(method = "handleHeldItemChange", at = @At("TAIL"))
    private void tmbgriefergames$updateSlot(SPacketHeldItemChange packet, CallbackInfo ci) {
        ItemGuard.setServerSlot(packet.getHeldItemHotbarIndex());
    }
}
