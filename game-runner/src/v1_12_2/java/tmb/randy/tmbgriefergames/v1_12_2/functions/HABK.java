package tmb.randy.tmbgriefergames.v1_12_2.functions;

import net.labymod.api.event.client.input.MouseButtonEvent;
import net.labymod.api.event.client.input.MouseButtonEvent.Action;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.enums.Functions;
import tmb.randy.tmbgriefergames.core.functions.Function;
import tmb.randy.tmbgriefergames.core.functions.ItemSaver;
import tmb.randy.tmbgriefergames.core.functions.ItemSaver.ProtectedItem;
import tmb.randy.tmbgriefergames.v1_12_2.Helper;
import tmb.randy.tmbgriefergames.v1_12_2.ItemGuard;

/** Half automatic bow sword: after shooting the bow it switches to the sword in slot 1 and back. */
public class HABK extends Function {
    private static final long SWITCH_DELAY_MS = 5;

    public HABK() {
        super(Functions.HABK.name());
    }

    @Override
    public void mouseButtonEvent(MouseButtonEvent event) {
        if (!Addon.settings().getSwordsSubConfig().getHABKenabled().get() || !event.button().isRight() || event.action() != Action.RELEASE)
            return;

        int selectedSlot = Helper.getHotbarSlot();
        ItemStack heldItem = Helper.getInventoryStack(selectedSlot);
        ItemStack firstItem = Helper.getInventoryStack(0);

        if (ItemGuard.find(heldItem) == ProtectedItem.BIRTH_BOW) {
            // The item protection already keeps this bow from shooting
            if (ItemSaver.isEnabled())
                return;

            Helper.setHotbarSlot(ItemSaver.findHotbarSlotforItem());
            Addon.displayNotification("§4§l" + Addon.translate("itemSaver.item_saver_message_birth_bow"));
            event.setCancelled(true);
        } else if (heldItem != null && heldItem.getItem() instanceof ItemBow && firstItem != null && firstItem.getItem() instanceof ItemSword) {
            Helper.runLater(SWITCH_DELAY_MS, () -> {
                Helper.setHotbarSlot(0);
                Helper.runLater(Addon.settings().getSwordsSubConfig().getHABKcooldown().get(), () -> Helper.setHotbarSlot(selectedSlot));
            });
        }
    }
}
