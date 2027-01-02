package tmb.randy.tmbgriefergames.v1_8_9.mixins;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tmb.randy.tmbgriefergames.core.functions.ItemSaver.Click;
import tmb.randy.tmbgriefergames.v1_8_9.ItemGuard;

/**
 * Stops protected actions before the client simulates them. With only the packet blocked, the client
 * would show a placed block and lose track of the item, which would then no longer be protected.
 */
@Mixin(PlayerControllerMP.class)
public abstract class MixinPlayerControllerMP {

    @Shadow
    public abstract void resetBlockRemoving();

    @Inject(method = "onPlayerRightClick", at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectPlacing(EntityPlayerSP player, WorldClient world, ItemStack stack,
        BlockPos pos, EnumFacing side, Vec3 hit, CallbackInfoReturnable<Boolean> cir) {
        if (ItemGuard.blocks(stack, Click.RIGHT) || ItemGuard.blocksHeld(Click.RIGHT))
            cir.setReturnValue(false);
    }

    @Inject(method = "sendUseItem", at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectUsing(EntityPlayer player, World world, ItemStack stack,
        CallbackInfoReturnable<Boolean> cir) {
        if (ItemGuard.blocks(stack, Click.RIGHT) || ItemGuard.blocksHeld(Click.RIGHT))
            cir.setReturnValue(false);
    }

    @Inject(method = "interactWithEntitySendPacket", at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectInteracting(EntityPlayer player, Entity target,
        CallbackInfoReturnable<Boolean> cir) {
        if (ItemGuard.blocksHeld(Click.RIGHT))
            cir.setReturnValue(false);
    }

    @Inject(method = "isPlayerRightClickingOnEntity", at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectInteractingAt(EntityPlayer player, Entity target,
        MovingObjectPosition hit, CallbackInfoReturnable<Boolean> cir) {
        if (ItemGuard.blocksHeld(Click.RIGHT))
            cir.setReturnValue(false);
    }

    @Inject(method = "attackEntity", at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectAttacking(EntityPlayer player, Entity target, CallbackInfo ci) {
        if (ItemGuard.blocksHeld(Click.LEFT))
            ci.cancel();
    }

    @Inject(method = {"clickBlock", "onPlayerDamageBlock"}, at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectMining(BlockPos pos, EnumFacing side,
        CallbackInfoReturnable<Boolean> cir) {
        if (ItemGuard.blocksHeld(Click.LEFT)) {
            resetBlockRemoving();
            cir.setReturnValue(false);
        }
    }
}
