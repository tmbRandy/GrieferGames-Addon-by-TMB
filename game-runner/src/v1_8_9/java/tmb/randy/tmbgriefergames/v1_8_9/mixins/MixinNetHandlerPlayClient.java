package tmb.randy.tmbgriefergames.v1_8_9.mixins;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S09PacketHeldItemChange;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tmb.randy.tmbgriefergames.v1_8_9.ItemGuard;

/** Follows the slot that the server selects by itself. */
@Mixin(NetHandlerPlayClient.class)
public class MixinNetHandlerPlayClient {

    @Inject(method = "handleJoinGame", at = @At("TAIL"))
    private void tmbgriefergames$resetSlot(S01PacketJoinGame packet, CallbackInfo ci) {
        ItemGuard.resetServerSlot();
    }

    @Inject(method = "handleHeldItemChange", at = @At("TAIL"))
    private void tmbgriefergames$updateSlot(S09PacketHeldItemChange packet, CallbackInfo ci) {
        ItemGuard.setServerSlot(packet.getHeldItemHotbarIndex());
    }
}
