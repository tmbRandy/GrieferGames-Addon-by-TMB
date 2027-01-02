package tmb.randy.tmbgriefergames.v1_8_9;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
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
        if (stack == null)
            return null;

        NBTTagList list = stack.getEnchantmentTagList();
        if (list == null || list.tagCount() == 0)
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

    /** Whether the item in the player's hand must not be used for this click. */
    public static boolean blocksHeld(Click click) {
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        return player != null && blocks(player.getHeldItem(), click);
    }

    public static void setServerSlot(int slot) {
        serverSlot = slot;
    }

    public static void resetServerSlot() {
        serverSlot = UNKNOWN_SLOT;
    }

    /** Whether this outgoing packet must not reach the server. */
    public static boolean blocksPacket(Packet<?> packet) {
        if (packet instanceof C09PacketHeldItemChange change) {
            setServerSlot(change.getSlotId());
            return false;
        }

        if (packet instanceof C02PacketUseEntity use)
            return blocksAnyHeld(use.getAction() == C02PacketUseEntity.Action.ATTACK ? Click.LEFT : Click.RIGHT);

        if (packet instanceof C08PacketPlayerBlockPlacement placement)
            return blocks(placement.getStack(), Click.RIGHT) || blocksAnyHeld(Click.RIGHT);

        if (packet instanceof C07PacketPlayerDigging digging) {
            return switch (digging.getStatus()) {
                case START_DESTROY_BLOCK, STOP_DESTROY_BLOCK -> blocksAnyHeld(Click.LEFT);
                // Releasing a drawn bow shoots the arrow
                case RELEASE_USE_ITEM -> blocksAnyHeld(Click.RIGHT);
                default -> false;
            };
        }

        return false;
    }

    /** Checks the item in the hand for the client and the one in the hand for the server. */
    private static boolean blocksAnyHeld(Click click) {
        if (blocksHeld(click))
            return true;

        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        int slot = serverSlot;
        return player != null && slot >= 0 && slot < 9 && blocks(player.inventory.getStackInSlot(slot), click);
    }
}
