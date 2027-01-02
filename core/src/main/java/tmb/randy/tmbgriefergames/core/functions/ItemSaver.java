package tmb.randy.tmbgriefergames.core.functions;

import java.util.Map;
import net.labymod.api.Laby;
import net.labymod.api.client.entity.player.ClientPlayer;
import net.labymod.api.client.world.item.ItemStack;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.enums.Functions;

/**
 * Knows the valuable items and what must never be done with them. The blocking itself happens in the
 * ItemGuard of each version, which checks every outgoing packet.
 */
public class ItemSaver extends Function {

    private static final long MESSAGE_COOLDOWN_NANOS = 2_000_000_000L;

    private static volatile long lastMessage = System.nanoTime() - MESSAGE_COOLDOWN_NANOS;

    public ItemSaver() {
        super(Functions.ITEMSAVER.name());
    }

    public enum Click {
        LEFT, RIGHT
    }

    /** The valuable items, recognized by their enchantments (id to level). */
    public enum ProtectedItem {
        BONZE_SWORD(Click.LEFT, "item_saver_message_sword", Map.of(16, 21, 34, 3, 20, 2, 61, 5, 21, 21)),
        BIRTH_SWORD(Click.LEFT, "item_saver_message_sword", Map.of(16, 21, 20, 2, 61, 5, 21, 21)),
        // The third enchantment differs between the versions, these two are always there
        SOS(Click.RIGHT, "item_saver_message_sos", Map.of(18, -6, 7, -6)),
        BIRTH_BOW(Click.RIGHT, "item_saver_message_birth_bow", Map.of(48, 22, 49, 4, 51, 1, 19, 4, 21, 22));

        private final Click blockedClick;
        private final String message;
        private final Map<Integer, Integer> enchantments;

        ProtectedItem(Click blockedClick, String message, Map<Integer, Integer> enchantments) {
            this.blockedClick = blockedClick;
            this.message = message;
            this.enchantments = enchantments;
        }

        /**
         * Finds the valuable item with these enchantments. The order and additional enchantments do
         * not matter, so a modified item stays protected.
         *
         * @return null if the item is not a valuable one
         */
        public static ProtectedItem find(Map<Integer, Integer> enchantments) {
            for (ProtectedItem item : values()) {
                if (enchantments.entrySet().containsAll(item.enchantments.entrySet()))
                    return item;
            }
            return null;
        }
    }

    /** LabyMod only allows this protection on GrieferGames, so it must stay off everywhere else. */
    public static boolean isEnabled() {
        return Addon.settings().getItemProtection().get() && Addon.isGG();
    }

    /** Whether this click has to be blocked. Tells the player why, if so. */
    public static boolean blocks(ProtectedItem item, Click click) {
        if (item == null || item.blockedClick != click || !isEnabled())
            return false;

        showMessage(item);
        return true;
    }

    /** A held mouse button or a printer tries it again every tick, so the message has a cooldown. */
    private static void showMessage(ProtectedItem item) {
        long now = System.nanoTime();
        if (now - lastMessage < MESSAGE_COOLDOWN_NANOS)
            return;

        lastMessage = now;
        // Packets can be sent from any thread
        Laby.labyAPI().minecraft().executeOnRenderThread(
            () -> Addon.displayNotification("§4§l" + Addon.translate("itemSaver." + item.message)));
    }

    public static int findHotbarSlotforItem() {
        ClientPlayer player = Laby.labyAPI().minecraft().getClientPlayer();

        for (int i = 0; i < 9; i++) {
            if (player.inventory().itemStackAt(i).isAir())
                return i;
        }

        for (int i = 0; i < 9; i++) {
            if (player.inventory().itemStackAt(i).isBlock())
                return i;
        }

        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.inventory().itemStackAt(i);
            if (stack.isItem() && !stack.hasDataComponentContainer())
                return i;
        }

        return (player.inventory().getSelectedIndex() + 1) % 9;
    }
}
