package tmb.randy.tmbgriefergames.v1_12_2.functions;

import net.labymod.api.event.client.chat.ChatReceiveEvent;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.item.ItemStack;
import tmb.randy.tmbgriefergames.api.events.FishEvent;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.Const;
import tmb.randy.tmbgriefergames.core.click.Click;
import tmb.randy.tmbgriefergames.core.config.AutoFisherSubConfig;
import tmb.randy.tmbgriefergames.core.enums.Functions;
import tmb.randy.tmbgriefergames.core.functions.ActiveFunction;
import tmb.randy.tmbgriefergames.v1_12_2.Helper;

/** Catches fish automatically, drops rubbish and optionally stores the catch in the ender chest. */
public class AutoFisher extends ActiveFunction {
    private static final long RECAST_DELAY_MS = 1000;
    private static final long ROD_SWITCH_DELAY_MS = 200;
    private static final long ITEM_REMOVER_RETRY_MS = 4000;
    private static final int TICKS_BETWEEN_CLICKS = 4;
    private static final int NOT_SORTING = -1;

    private boolean fished = false;
    private boolean waitForItemRemover = false;
    /** Set by the scheduler, used by the game thread. */
    private volatile boolean sortRequested = false;
    /** Next slot of the open container to check. Only slots of the player's own inventory, never of the ender chest. */
    private int nextSlot = NOT_SORTING;
    private int sortedWindowId = 0;
    private int clickCooldown = 0;

    public AutoFisher() {
        super(Functions.AUTOFISHER.name());
    }

    @Override
    public void tickEvent(GameTickEvent event) {
        sortNextItem();

        if (!config().getEnabled().get() || fished || !Helper.isItem(Helper.getHeldItem(), Const.Id.FISHING_ROD))
            return;

        EntityFishHook hook = Helper.getFishHook();
        if (hook != null && hook.motionY < Helper.FISH_BITE_MOTION_Y && hook.isInWater() && hook.motionX == 0 && hook.motionZ == 0)
            catchFish();
    }

    @Override
    public void fishEvent(FishEvent event) {
        if (Helper.getFishHook() != null)
            catchFish();
    }

    @Override
    public void chatReceiveEvent(ChatReceiveEvent event) {
        String message = event.chatMessage().getPlainText();

        // Pull the hook in before the item remover runs, otherwise it would be removed as well
        if (message.endsWith(Const.Chat.AUTOFISHER_ITEMS_WARNING)) {
            pullInBeforeItemRemover();
            Helper.runLater(ITEM_REMOVER_RETRY_MS, this::pullInBeforeItemRemover);
        } else if (message.endsWith(Const.Chat.AUTOFISHER_ITEMS_REMOVED) && waitForItemRemover) {
            waitForItemRemover = false;
            Helper.sendUseItemPacket();
        }
    }

    private void pullInBeforeItemRemover() {
        if (Helper.getPlayer() != null && Helper.getPlayer().fishEntity != null) {
            Helper.sendUseItemPacket();
            waitForItemRemover = true;
        }
    }

    private void catchFish() {
        boolean holdsItem = !Helper.isEmpty(Helper.getHeldItem());
        if (holdsItem)
            Helper.sendUseItemPacket();

        if (!fished) {
            fished = true;
            Helper.runLater(RECAST_DELAY_MS, () -> fished = false);
        }

        if (holdsItem)
            Helper.runLater(RECAST_DELAY_MS, this::castAgain);
    }

    private void castAgain() {
        ItemStack heldItem = Helper.getHeldItem();
        if (Helper.isEmpty(heldItem))
            return;

        if (Helper.hasDurabilityLeft(heldItem) && !waitForItemRemover) {
            Helper.sendUseItemPacket();
            sortRequested = true;
        } else {
            selectNextRod();
        }
    }

    private void selectNextRod() {
        for (int i = 0; i < Helper.HOTBAR_SIZE; i++) {
            ItemStack stack = Helper.getInventoryStack(i);
            if (Helper.isItem(stack, Const.Id.FISHING_ROD) && Helper.hasDurabilityLeft(stack)) {
                Helper.setHotbarSlot(i);
                Helper.runLater(ROD_SWITCH_DELAY_MS, () -> {
                    Helper.sendUseItemPacket();
                    fished = false;
                });
                return;
            }
        }
        fished = false;
    }

    /**
     * Drops or stores one stack of the player's own inventory. This does not use the click queue, because the
     * queue only works while an inventory screen is open and its clicks could hit a slot that has changed since.
     * Minecraft itself accepts these clicks without a screen.
     */
    private void sortNextItem() {
        if (clickCooldown > 0)
            clickCooldown--;

        if (Helper.getPlayer() == null || !config().getEnabled().get()) {
            sortRequested = false;
            nextSlot = NOT_SORTING;
            return;
        }

        if (sortRequested) {
            sortRequested = false;
            sortedWindowId = Helper.getWindowId();
            nextSlot = getFirstInventorySlot();
        }

        if (nextSlot == NOT_SORTING || clickCooldown > 0)
            return;

        // The slot numbers belong to the window they were determined for
        if (Helper.getWindowId() != sortedWindowId) {
            nextSlot = NOT_SORTING;
            return;
        }

        // Nothing can be dropped while the player holds a stack with the mouse
        if (!Helper.isEmpty(Helper.getCursorStack()))
            return;

        int slot = Helper.findContainerSlot(nextSlot, Helper.getContainerSize(), stack -> isDroppable(stack) || isStorable(stack));
        if (slot == -1) {
            nextSlot = NOT_SORTING;
            return;
        }

        Helper.windowClick(slot, isDroppable(Helper.getContainerStack(slot)) ? Click.Mode.THROW : Click.Mode.QUICK_MOVE);
        nextSlot = slot + 1;
        clickCooldown = TICKS_BETWEEN_CLICKS;
    }

    /** First slot of the player's inventory in the open container. Other containers than the ender chest are left alone. */
    private static int getFirstInventorySlot() {
        if (!Helper.isContainerOpen())
            return Helper.HOTBAR_SIZE;

        // The size of the ender chest differs from player to player
        return Helper.isEnderChestOpen() ? Helper.getChestSize() : NOT_SORTING;
    }

    /** Rubbish, except for the rod the player is fishing with. */
    private boolean isDroppable(ItemStack stack) {
        return stack != Helper.getHeldItem() && isRubbish(stack);
    }

    /** Whether the stack belongs into the open ender chest and at least a part of it fits. */
    private boolean isStorable(ItemStack stack) {
        if (!config().getAllowEC().get() || !Helper.isEnderChestOpen())
            return false;

        if (stack == Helper.getHeldItem() || Helper.isItem(stack, Const.Id.FISHING_ROD) || isRubbish(stack))
            return false;

        int chestSize = Helper.getChestSize();
        return Helper.findEmptySlot(0, chestSize) != -1
            || Helper.findContainerSlot(0, chestSize, stored -> Helper.canMerge(stack, stored)) != -1;
    }

    private boolean isRubbish(ItemStack stack) {
        if (Helper.isEmpty(stack) || stack.hasDisplayName())
            return false;

        AutoFisherSubConfig config = config();
        String id = Helper.getRegistryName(stack);
        return switch (id) {
            case Const.Id.FISHING_ROD -> config.getAutoDropRods().get();
            case Const.Id.BOW -> config.getAutoDropBows().get();
            case Const.Id.ENCHANTED_BOOK -> config.getAutoDropBooks().get();
            case Const.Id.SADDLE -> config.getAutoDropSaddle().get();
            case Const.Id.LILY_PAD -> config.getAutoDropLilypads().get();
            case Const.Id.FISH, Const.Id.COOKED_FISH -> config.getAutoDropFish().get() && stack.getMetadata() <= 1;
            default -> false;
        };
    }

    private static AutoFisherSubConfig config() {
        return Addon.settings().getAutoFisherSubConfig();
    }
}
