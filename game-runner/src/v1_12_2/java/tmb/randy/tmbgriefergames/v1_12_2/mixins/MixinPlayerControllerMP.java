package tmb.randy.tmbgriefergames.v1_12_2.mixins;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tmb.randy.tmbgriefergames.core.functions.ItemSaver.Click;
import tmb.randy.tmbgriefergames.v1_12_2.ItemGuard;

/**
 * Stops protected actions before the client simulates them. With only the packet blocked, the client
 * would show a placed block and lose track of the item, which would then no longer be protected.
 */
@Mixin(PlayerControllerMP.class)
public abstract class MixinPlayerControllerMP {

    @Shadow
    public abstract void resetBlockRemoving();

    @Inject(method = "processRightClickBlock", at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectPlacing(EntityPlayerSP player, WorldClient world, BlockPos pos,
        EnumFacing side, Vec3d hit, EnumHand hand, CallbackInfoReturnable<EnumActionResult> cir) {
        if (ItemGuard.blocksHeld(hand, Click.RIGHT))
            cir.setReturnValue(EnumActionResult.FAIL);
    }

    @Inject(method = "processRightClick", at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectUsing(EntityPlayer player, World world, EnumHand hand,
        CallbackInfoReturnable<EnumActionResult> cir) {
        if (ItemGuard.blocksHeld(hand, Click.RIGHT))
            cir.setReturnValue(EnumActionResult.FAIL);
    }

    @Inject(
        method = "interactWithEntity(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/EnumHand;)Lnet/minecraft/util/EnumActionResult;",
        at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectInteracting(EntityPlayer player, Entity target, EnumHand hand,
        CallbackInfoReturnable<EnumActionResult> cir) {
        if (ItemGuard.blocksHeld(hand, Click.RIGHT))
            cir.setReturnValue(EnumActionResult.FAIL);
    }

    @Inject(
        method = "interactWithEntity(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/RayTraceResult;Lnet/minecraft/util/EnumHand;)Lnet/minecraft/util/EnumActionResult;",
        at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectInteractingAt(EntityPlayer player, Entity target, RayTraceResult hit,
        EnumHand hand, CallbackInfoReturnable<EnumActionResult> cir) {
        if (ItemGuard.blocksHeld(hand, Click.RIGHT))
            cir.setReturnValue(EnumActionResult.FAIL);
    }

    @Inject(method = "attackEntity", at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectAttacking(EntityPlayer player, Entity target, CallbackInfo ci) {
        if (ItemGuard.blocksHeld(EnumHand.MAIN_HAND, Click.LEFT))
            ci.cancel();
    }

    @Inject(method = {"clickBlock", "onPlayerDamageBlock"}, at = @At("HEAD"), cancellable = true)
    private void tmbgriefergames$protectMining(BlockPos pos, EnumFacing side,
        CallbackInfoReturnable<Boolean> cir) {
        if (ItemGuard.blocksHeld(EnumHand.MAIN_HAND, Click.LEFT)) {
            resetBlockRemoving();
            cir.setReturnValue(false);
        }
    }
}
