package tmb.randy.tmbgriefergames.v1_12_2;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.CPacketUseEntity;
import net.minecraft.network.play.client.CPacketPlayerDigging;
import net.minecraft.network.play.client.CPacketPlayerTryUseItem;
import net.minecraft.network.play.client.CPacketPlayerTryUseItemOnBlock;
import net.minecraft.network.play.client.CPacketHeldItemChange;
import net.minecraft.util.EnumHand;
import tmb.randy.tmbgriefergames.core.functions.ItemSaver;
import tmb.randy.tmbgriefergames.core.functions.ItemSaver.Click;
import tmb.randy.tmbgriefergames.core.functions.ItemSaver.ProtectedItem;

/**
 * Keeps valuable items from being used. Every packet to the server passes {@link #blocksPacket},
 * no matter if the player, the game or another mod sends it.
 */
public final class ItemGuard {

    private static final int UNKNOWN_SLOT = -1;

    /**
     * The slot the server uses for the next action. It differs from the slot the client shows when a
     * mod switches slots only with packets.
     */
    private static volatile int serverSlot = UNKNOWN_SLOT;

    private ItemGuard() {}

    public static ProtectedItem find(ItemStack stack) {
        if (stack == null || stack.isEmpty())
            return null;

        NBTTagList list = stack.getEnchantmentTagList();
        if (list.tagCount() == 0)
            return null;

        Map<Integer, Integer> enchantments = new HashMap<>();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound enchantment = list.getCompoundTagAt(i);
            enchantments.put((int) enchantment.getShort("id"), (int) enchantment.getShort("lvl"));
        }
        return ProtectedItem.find(enchantments);
    }

    public static boolean blocks(ItemStack stack, Click click) {
        return ItemSaver.blocks(find(stack), click);
    }

    /** Whether the item in this hand of the player must not be used for this click. */
    public static boolean blocksHeld(EnumHand hand, Click click) {
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        return player != null && blocks(player.getHeldItem(hand), click);
    }

    public static void setServerSlot(int slot) {
        serverSlot = slot;
    }

    public static void resetServerSlot() {
        serverSlot = UNKNOWN_SLOT;
    }

    /** Whether this outgoing packet must not reach the server. */
    public static boolean blocksPacket(Packet<?> packet) {
        if (packet instanceof CPacketHeldItemChange change) {
            setServerSlot(change.getSlotId());
            return false;
        }

        if (packet instanceof CPacketUseEntity use) {
            return use.getAction() == CPacketUseEntity.Action.ATTACK
                ? blocksAnyHeld(EnumHand.MAIN_HAND, Click.LEFT)
                : blocksAnyHeld(use.getHand(), Click.RIGHT);
        }

        if (packet instanceof CPacketPlayerTryUseItemOnBlock use)
            return blocksAnyHeld(use.getHand(), Click.RIGHT);

        if (packet instanceof CPacketPlayerTryUseItem use)
            return blocksAnyHeld(use.getHand(), Click.RIGHT);

        if (packet instanceof CPacketPlayerDigging digging) {
            return switch (digging.getAction()) {
                case START_DESTROY_BLOCK, STOP_DESTROY_BLOCK -> blocksAnyHeld(EnumHand.MAIN_HAND, Click.LEFT);
                // Releasing a drawn bow shoots the arrow
                case RELEASE_USE_ITEM -> blocksAnyHeld(EnumHand.MAIN_HAND, Click.RIGHT)
                    || blocksAnyHeld(EnumHand.OFF_HAND, Click.RIGHT);
                default -> false;
            };
        }

        return false;
    }

    /** Checks the item in the hand for the client and the one in the hand for the server. */
    private static boolean blocksAnyHeld(EnumHand hand, Click click) {
        if (blocksHeld(hand, click))
            return true;

        // The other hand does not depend on the selected slot
        if (hand == EnumHand.OFF_HAND)
            return false;

        EntityPlayerSP player = Minecraft.getMinecraft().player;
        int slot = serverSlot;
        return player != null && slot >= 0 && slot < 9 && blocks(player.inventory.getStackInSlot(slot), click);
    }
}
