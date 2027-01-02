package tmb.randy.tmbgriefergames.v1_12_2.functions;

import java.util.ArrayList;
import java.util.List;
import net.labymod.api.client.gui.screen.key.Key;
import net.labymod.api.event.client.chat.ChatReceiveEvent;
import net.labymod.api.event.client.input.KeyEvent;
import net.labymod.api.event.client.input.KeyEvent.State;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.apache.commons.lang3.ArrayUtils;
import org.lwjgl.input.Keyboard;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.Const;
import tmb.randy.tmbgriefergames.core.click.Click;
import tmb.randy.tmbgriefergames.core.click.MenuClicker;
import tmb.randy.tmbgriefergames.core.enums.Functions;
import tmb.randy.tmbgriefergames.core.enums.QueueType;
import tmb.randy.tmbgriefergames.core.functions.Function;
import tmb.randy.tmbgriefergames.core.menu.HopperMenu;
import tmb.randy.tmbgriefergames.core.menu.HopperRadius;
import tmb.randy.tmbgriefergames.core.menu.StorageMenus.CompressionSelection;
import tmb.randy.tmbgriefergames.core.menu.StorageMenus.EndlessChest;
import tmb.randy.tmbgriefergames.core.menu.StorageMenus.SpawnerStorage;
import tmb.randy.tmbgriefergames.core.menu.StorageMenus.SpecialItems;
import tmb.randy.tmbgriefergames.v1_12_2.Helper;

/**
 * Moves stacks between a chest and the inventory with the arrow keys (UP: inventory -> chest, DOWN: chest -> inventory).
 * If the player holds a stack on the cursor, only stacks of that item are moved.
 */
public class ItemShifter extends Function {
    private static final int SMALL_CHEST = 27;
    private static final int LARGE_CHEST = 54;

    private final List<Click> plannedClicks = new ArrayList<>();
    private final MenuClicker radiusClicker = new MenuClicker();
    private final HopperRadius radius = new HopperRadius();
    private boolean maxOutRadius = false;

    public ItemShifter() {
        super(Functions.ITEMSHIFTER.name());
    }

    @Override
    public void tickEvent(GameTickEvent event) {
        String title = Helper.getChestTitle();
        if (maxOutRadius)
            maxOutHopperRadius(title);

        boolean up = isPressed(Key.ARROW_UP);
        if (isPressed(Key.ARROW_LEFT) && up && isPressed(Key.ARROW_RIGHT))
            return;

        if (title == null || !Helper.isChestScreen() || !Helper.clicks().isClickQueueEmpty(QueueType.SLOW))
            return;

        if (up) {
            if (title.equals(HopperMenu.TITLE))
                maxOutRadius = true;
            else
                shiftStacks(false);
        } else if (isPressed(Key.ARROW_DOWN) && !Addon.getActiveFunction(Functions.COMP.name()).isEnabled()) {
            shiftOutOfChest(title);
        }
    }

    @Override
    public void keyEvent(KeyEvent event) {
        if (event.state() == State.PRESS && Addon.allKeysPressed(Addon.settings().getInventoryDrop().get())
            && Helper.isInventoryScreen() && Helper.isClickQueueEmpty()) {
            Helper.dropItems(Helper.HOTBAR_SIZE, stack -> true, false);
        }
    }

    private static boolean isPressed(Key key) {
        return Keyboard.isKeyDown(key.getId());
    }

    /** Goes on until the maximum or the plot border is reached, even if the key is released. */
    private void maxOutHopperRadius(String title) {
        if (!HopperMenu.TITLE.equals(title)) {
            maxOutRadius = false;
            radius.reset();
        } else if (!radiusClicker.isWaiting() && Helper.getContainerStack(HopperMenu.RADIUS) != null) {
            maxOutRadius = radius.clickTowards(HopperRadius.MAX, AutoHopper.getCurrentRadius(), radiusClicker);
        }
    }

    @Override
    public void chatReceiveEvent(ChatReceiveEvent event) {
        if (maxOutRadius)
            radius.onChatMessage(event.chatMessage().getPlainText());
    }

    private void shiftOutOfChest(String title) {
        ItemStack firstItem = Helper.getInventoryStack(0);
        String firstItemName = Helper.isEmpty(firstItem) ? null : firstItem.getDisplayName();

        if (title.equals(CompressionSelection.TITLE)) {
            takeAvailableCompression();
        } else if (title.equals(firstItemName)) {
            if (!Helper.isInventoryFull()) {
                shiftClick(EndlessChest.TAKE_ALL);
                sendClicks();
            }
        } else if (title.equals(SpecialItems.TITLE)) {
            if (Helper.isInventoryFull())
                return;

            int slot = Helper.findContainerSlot(0, Helper.getChestSize(), stack -> stack.hasDisplayName() && stack.getDisplayName().equals(firstItemName));
            if (slot >= 0) {
                shiftClick(slot);
                sendClicks();
            }
        } else {
            shiftStacks(true);
        }
    }

    /** Takes all available items of the highest compression level that has any. */
    private void takeAvailableCompression() {
        for (int slot = CompressionSelection.LAST_OPTION; slot >= CompressionSelection.FIRST_OPTION; slot--) {
            int available = getAvailableCount(Helper.getContainerStack(slot));
            if (available > 0) {
                for (int i = 0; i < available; i++)
                    shiftClick(slot);
                sendClicks();
                return;
            }
        }
    }

    private static int getAvailableCount(ItemStack stack) {
        for (String line : Helper.getLore(stack)) {
            if (line.startsWith(Const.Lore.VERFUEGBAR_COLOR) && line.endsWith(Const.Lore.VERFUEGBAR_SUFFIX))
                return Integer.parseInt(line.replace(Const.Lore.VERFUEGBAR_COLOR, "").replace(Const.Lore.VERFUEGBAR_SUFFIX, "").replace(".", ""));
        }
        return 0;
    }

    private void shiftStacks(boolean outOfChest) {
        int chestSize = Helper.getChestSize();
        int containerSize = Helper.getContainerSize();
        if (chestSize != SMALL_CHEST && chestSize != LARGE_CHEST)
            return;

        int from = outOfChest ? 0 : chestSize;
        int fromEnd = outOfChest ? chestSize : containerSize;
        int destination = outOfChest ? chestSize : 0;
        int destinationEnd = outOfChest ? containerSize : chestSize;

        int depositSlot = Helper.findEmptySlot(destination, destinationEnd);
        if (depositSlot < 0)
            depositSlot = Helper.findEmptySlot(from, fromEnd);

        // Puts down a stack that is held on the cursor, it is then the only item to move
        ItemStack itemToMove = null;
        if (depositSlot >= 0) {
            Helper.windowClick(depositSlot, Click.Mode.PICKUP);
            itemToMove = Helper.getContainerStack(depositSlot);
        }

        int emptySlots = Helper.countEmptySlots(destination, destinationEnd);
        boolean spawnerStorage = Helper.isChestOpen(SpawnerStorage.TITLE);

        for (int slot = from; slot < fromEnd && emptySlots > 0; slot++) {
            ItemStack stack = Helper.getContainerStack(slot);
            if (stack == null || spawnerStorage && ArrayUtils.contains(SpawnerStorage.MENU_ITEM_IDS, Item.getIdFromItem(stack.getItem())))
                continue;

            if (itemToMove == null || stack.getItem() == itemToMove.getItem() && stack.getDisplayName().equals(itemToMove.getDisplayName())) {
                shiftClick(slot);
                emptySlots--;
            }
        }
        sendClicks();
    }

    private void shiftClick(int slot) {
        plannedClicks.add(new Click(Helper.getWindowId(), slot, Click.Mode.QUICK_MOVE));
    }

    private void sendClicks() {
        plannedClicks.forEach(click -> Helper.clicks().addClick(QueueType.SLOW, click));
        plannedClicks.clear();
    }
}
