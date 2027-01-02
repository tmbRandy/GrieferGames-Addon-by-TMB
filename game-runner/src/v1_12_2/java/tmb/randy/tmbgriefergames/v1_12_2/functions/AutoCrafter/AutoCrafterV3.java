package tmb.randy.tmbgriefergames.v1_12_2.functions.AutoCrafter;

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.labymod.api.client.gui.screen.key.Key;
import net.labymod.api.event.client.chat.ChatReceiveEvent;
import net.labymod.api.event.client.input.KeyEvent;
import net.labymod.api.event.client.input.KeyEvent.State;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.input.Keyboard;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.Const;
import tmb.randy.tmbgriefergames.core.click.Click;
import tmb.randy.tmbgriefergames.core.config.AutoCrafterSubConfig;
import tmb.randy.tmbgriefergames.core.enums.AutoCrafterNewFinalAction;
import tmb.randy.tmbgriefergames.core.enums.CompressionLevel;
import tmb.randy.tmbgriefergames.core.enums.Functions;
import tmb.randy.tmbgriefergames.core.functions.ActiveFunction;
import tmb.randy.tmbgriefergames.core.helper.CompressionPlanner;
import tmb.randy.tmbgriefergames.core.menu.RezepteMenu;
import tmb.randy.tmbgriefergames.core.menu.RezepteMenu.Compression;
import tmb.randy.tmbgriefergames.core.menu.RezepteMenu.CompressionRecipes;
import tmb.randy.tmbgriefergames.core.menu.RezepteMenu.MinecraftRecipes;
import tmb.randy.tmbgriefergames.core.menu.RezepteMenu.VanillaRecipe;
import tmb.randy.tmbgriefergames.v1_12_2.Helper;

/** Takes the materials out of source chests, crafts them via the /rezepte menu and drops or compresses the result. */
public class AutoCrafterV3 extends ActiveFunction {
    private enum CompState {
        IDLE, OPEN_COMP, COMPRESSING, FINISHED
    }

    /** Time in ms after which a click counts as ignored by the server. */
    private static final long WINDOW_ANSWER_TIMEOUT = 2000;
    /** Time in ms until the server has confirmed or rejected the clicks of {@link #takeAllAtOnce}. */
    private static final long SERVER_ANSWER_TIME = 500;
    /** Number of visits in a row without items to take, after which a source chest counts as empty. */
    private static final int MAX_EMPTY_CHEST_VISITS = 3;
    /** Time in ms that the server has to send the items of an opened chest. */
    private static final long CHEST_CONTENT_TIMEOUT = 500;

    private ItemStack craftItem;
    private final Map<String, Integer> recipe = new HashMap<>();
    private final Map<String, BlockPos> sourceChests = new HashMap<>();
    private final Map<String, String> sourceNames = new HashMap<>();
    private final Map<String, Integer> maxStackSizes = new HashMap<>();
    private int maxRecipeCount = 0;
    private int variantPage = -1;
    private boolean displayedSelectMessage;

    private CompState compState = CompState.IDLE;
    /** Remaining compression steps, null as long as they were not determined. */
    private Deque<Integer> compSteps = null;
    private boolean retriedCompression = false;

    private int lastWindowId = 0;
    private long windowOpenedAt = 0;
    /** Window of the last click that the server answers with a new window, -1 if no answer is expected. */
    private int clickedWindowId = -1;
    private long clickedWindowAt = 0;
    private long tookAllAt = 0;
    private boolean tookFromWindow = false;
    private String emptyChestItem = null;
    private int emptyChestVisits = 0;
    private boolean menuRequested = false;
    private int tickCounter = 0;

    public AutoCrafterV3() {
        super(Functions.CRAFTV3.name());
    }

    @Override
    public void keyEvent(KeyEvent event) {
        if (isEnabled() && event.state() == State.PRESS && event.key() == Key.ESCAPE)
            stop();
    }

    @Override
    public void chatReceiveEvent(ChatReceiveEvent event) {
        if (!isEnabled())
            return;

        String message = event.chatMessage().getPlainText();
        if (Const.Chat.CHEST_IN_USE.equals(message))
            event.setCancelled(true);
        else if (Const.Chat.NO_VANILLA_RECIPE.equals(message))
            stop();
    }

    @Override
    public void tickEvent(GameTickEvent event) {
        if (!isEnabled())
            return;

        // The click queues are cleared when a window opens, so clicks would get lost in its first tick
        int windowId = Helper.getWindowId();
        if (windowId != lastWindowId) {
            lastWindowId = windowId;
            windowOpenedAt = System.currentTimeMillis();
            tookFromWindow = false;
            return;
        }

        if (isDelayed())
            return;

        StuckProtection.tick(Helper.getContainer());

        if (craftItem == null)
            selectRecipe();
        else if (sourceChests.keySet().containsAll(recipe.keySet()))
            craft();
        else
            scanSourceChest();
    }

    @Override
    public boolean stop() {
        if (super.stop())
            resetState();
        return true;
    }

    private void resetState() {
        displayedSelectMessage = false;
        variantPage = -1;
        craftItem = null;
        recipe.clear();
        sourceChests.clear();
        sourceNames.clear();
        maxStackSizes.clear();
        maxRecipeCount = 0;
        compState = CompState.IDLE;
        compSteps = null;
        clickedWindowId = -1;
        tookAllAt = 0;
        emptyChestItem = null;
        emptyChestVisits = 0;
        menuRequested = false;
        StuckProtection.reset();
    }

    private boolean isDelayed() {
        if (tickCounter < config().getDelay().get()) {
            tickCounter++;
            return true;
        }
        tickCounter = 0;
        return false;
    }

    // ---------------------------------------------------------------- Setup

    private void selectRecipe() {
        ItemStack firstItem = Helper.getInventoryStack(0);
        if (Helper.isEmpty(firstItem)) {
            Addon.displayNotification(Addon.translate("autoCrafter.noItemFound"));
            stop();
            return;
        }

        String title = Helper.getChestTitle();
        if (title == null) {
            requestMenu();
            return;
        }
        menuRequested = false;

        if (!Helper.isClickQueueEmpty())
            return;

        switch (title) {
            case RezepteMenu.TITLE -> Helper.shiftClick(RezepteMenu.MINECRAFT_RECIPES);
            case MinecraftRecipes.TITLE -> Helper.shiftClick(isGoldIngot(firstItem) ? getGoldIngotSlot() : RezepteMenu.FIRST_HOTBAR_SLOT);
            case VanillaRecipe.TITLE -> saveRecipe(firstItem);
        }
    }

    private void saveRecipe(ItemStack firstItem) {
        ItemStack result = Helper.getContainerStack(VanillaRecipe.RESULT);
        if (!getItemKey(firstItem).equals(getItemKey(result)))
            return;

        ItemStack pageIndicator = Helper.getContainerStack(RezepteMenu.PAGE_INDICATOR);
        if (Helper.isItem(pageIndicator, Const.Id.SKULL)) {
            if (!displayedSelectMessage) {
                Addon.displayNotification(Addon.translate("autoCrafter.chooseVariant"));
                displayedSelectMessage = true;
            }

            if (!Keyboard.isKeyDown(Key.ENTER.getId()))
                return;

            variantPage = VanillaRecipe.parseVariant(pageIndicator.getDisplayName());
            if (variantPage < 0)
                return;
        }

        craftItem = result;
        for (int slot : VanillaRecipe.INGREDIENTS) {
            ItemStack stack = Helper.getContainerStack(slot);
            if (stack != null && !Helper.isItem(stack, Const.Id.STAINED_GLASS_PANE))
                recipe.merge(getItemKey(stack), 1, Integer::sum);
        }
        Helper.closeScreen();
        Addon.displayNotification(Addon.translate("autoCrafter.recipeSavedV3"));
    }

    private void scanSourceChest() {
        String title = Helper.getChestTitle();
        if (title == null)
            return;

        if (RezepteMenu.isRecipeTitle(title)) {
            Helper.closeScreen();
            return;
        }

        ItemStack material = getOnlyItemInChest();
        if (material == null) {
            Addon.displayNotification(Addon.translate("autoCrafter.mixedChest"));
            Helper.closeScreen();
            return;
        }

        BlockPos chestPos = Helper.getBlockPosLookingAt();
        if (chestPos == null)
            return;

        String itemKey = getItemKey(material);
        sourceChests.put(itemKey, chestPos);
        maxStackSizes.put(itemKey, material.getMaxStackSize());
        sourceNames.put(itemKey, material.getDisplayName());
        Helper.closeScreen();

        if (sourceChests.keySet().containsAll(recipe.keySet())) {
            Addon.displayNotification(Addon.translate("autoCrafter.startedCrafting"));
            int reservedSlots = config().getFinalActionV3().get() == AutoCrafterNewFinalAction.COMP ? 10 : 2;
            maxRecipeCount = Helper.getMaxCrafts(recipe, maxStackSizes, Helper.INVENTORY_SIZE - reservedSlots);
        } else {
            Addon.displayNotification(Addon.translate("autoCrafter.setChestForMaterial", material.getDisplayName()));
        }
    }

    // ---------------------------------------------------------------- Crafting

    private void craft() {
        if (isWaitingForNewWindow())
            return;

        AutoCrafterNewFinalAction finalAction = config().getFinalActionV3().get();
        boolean compressed = finalAction == AutoCrafterNewFinalAction.COMP && compState == CompState.FINISHED;

        if (compressed || countStacks(getItemKey(craftItem)) <= 1) {
            takeMaterialsOrCraft();
        } else {
            switch (finalAction) {
                case DROP -> dropCraftedItems();
                case COMP -> compress();
            }
        }
    }

    private void takeMaterialsOrCraft() {
        if (Helper.isInventoryScreen())
            Helper.closeScreen();

        String nextItem = getNextItemToTake();

        if (!Helper.isContainerOpen()) {
            if (nextItem == null)
                requestMenu();
            else
                openSourceChest(nextItem);
            return;
        }

        switch (Helper.getChestTitle()) {
            case null -> {}
            case RezepteMenu.TITLE -> {
                menuRequested = false;
                if (nextItem != null)
                    Helper.closeScreen();
                else if (Helper.isClickQueueEmpty())
                    Helper.shiftClick(RezepteMenu.MINECRAFT_RECIPES);
            }
            case MinecraftRecipes.TITLE -> {
                if (nextItem != null)
                    Helper.closeScreen();
                else if (Helper.isClickQueueEmpty())
                    openRecipe();
            }
            case VanillaRecipe.TITLE -> {
                if (!Helper.isClickQueueEmpty())
                    return;

                if (nextItem != null)
                    Helper.closeScreen();
                else
                    craftRecipe();
            }
            default -> takeMaterials(nextItem);
        }
    }

    private void openSourceChest(String itemKey) {
        BlockPos chestPos = sourceChests.get(itemKey);
        if (chestPos == null) {
            Addon.displayNotification(Addon.translate("autoCrafter.noSourceFound"));
            return;
        }

        BlockPos lookingAt = Helper.getBlockPosLookingAt();
        if (lookingAt == null)
            return;

        if (!lookingAt.equals(chestPos))
            Helper.lookAtBlockPos(chestPos);
        else if (!Helper.getPlayer().isSneaking())
            Helper.rightClickBlockLookingAt();
    }

    private void openRecipe() {
        if (isGoldIngot(craftItem)) {
            Helper.shiftClick(getGoldIngotSlot());
            return;
        }

        String craftItemKey = getItemKey(craftItem);
        int slot = Helper.findInventorySlot(stack -> craftItemKey.equals(getItemKey(stack)));
        if (slot >= 0)
            Helper.shiftClick(Helper.toContainerSlot(slot, Helper.getChestSize()));
    }

    private void craftRecipe() {
        int slot = RezepteMenu.CONFIRM;

        if (variantPage != -1) {
            ItemStack pageIndicator = Helper.getContainerStack(RezepteMenu.PAGE_INDICATOR);
            int currentPage = pageIndicator == null ? -1 : VanillaRecipe.parseVariant(pageIndicator.getDisplayName());
            if (currentPage < 0)
                return;
            slot = RezepteMenu.navigate(currentPage, variantPage);
        }

        if (slot == RezepteMenu.CONFIRM) {
            clickAndWaitForNewWindow(slot);
            compState = CompState.IDLE;
        } else {
            Helper.shiftClick(slot);
        }
    }

    // ---------------------------------------------------------------- Source chests

    private void takeMaterials(String nextItem) {
        if (!Helper.isClickQueueEmpty() || System.currentTimeMillis() - tookAllAt < SERVER_ANSWER_TIME)
            return;

        // Closing the chest would drop a stack that is still held with the mouse
        if (Helper.CAN_TAKE_ALL_AT_ONCE && !Helper.isEmpty(Helper.getCursorStack())) {
            placeHeldStack();
            tookAllAt = System.currentTimeMillis();
            return;
        }

        // Null if the chest is empty or contains different items
        ItemStack material = getOnlyItemInChest();
        String itemKey = getItemKey(material);
        if (!recipe.containsKey(itemKey)) {
            leaveEmptyChest(nextItem);
            return;
        }

        int maxStackSize = maxStackSizes.getOrDefault(itemKey, material.getMaxStackSize());
        int neededStacks = Helper.getNeededStacks(maxRecipeCount, recipe.get(itemKey), maxStackSize) - countStacks(itemKey);

        List<Integer> slotsToTake = new ArrayList<>();
        for (int i = 0; i < Helper.getChestSize() && slotsToTake.size() < neededStacks; i++) {
            ItemStack stack = Helper.getContainerStack(i);
            if (itemKey.equals(getItemKey(stack)) && Helper.isFullStack(stack))
                slotsToTake.add(i);
        }

        if (slotsToTake.isEmpty()) {
            if (neededStacks > 0)
                leaveEmptyChest(itemKey);
            else
                Helper.closeScreen();
            return;
        }

        tookFromWindow = true;
        emptyChestVisits = 0;

        if (Helper.CAN_TAKE_ALL_AT_ONCE && recipe.size() == 1)
            takeAllAtOnce(slotsToTake);
        else
            slotsToTake.forEach(Helper::shiftClick);
    }

    /**
     * Takes all stacks within one tick, like holding an item and using shift + double click.
     * GrieferGames only accepts that many clicks at once while an item is held with the mouse.
     */
    private void takeAllAtOnce(List<Integer> slots) {
        boolean holdFirstStack = slots.size() > 2;

        for (int i = 0; i < slots.size(); i++) {
            // An emptied storage chest no longer lets the held stack go, so it is placed before the last stack is taken
            if (holdFirstStack && i == slots.size() - 1)
                placeHeldStack();

            Helper.windowClick(slots.get(i), holdFirstStack && i == 0 ? Click.Mode.PICKUP : Click.Mode.QUICK_MOVE);
        }

        tookAllAt = System.currentTimeMillis();
    }

    /** Places the stack that is held with the mouse in the inventory, or back in the chest if the inventory is full. */
    private void placeHeldStack() {
        int slot = Helper.findEmptySlot(Helper.getChestSize(), Helper.getContainerSize());
        if (slot < 0)
            slot = Helper.findEmptySlot(0, Helper.getChestSize());
        if (slot >= 0)
            Helper.windowClick(slot, Click.Mode.PICKUP);
    }

    /**
     * Closes a source chest without items to take and stops after several such visits in a row.
     * A chest that the server refuses to open never gets here, so it does not count as empty.
     */
    private void leaveEmptyChest(String itemKey) {
        if (tookFromWindow || itemKey == null) {
            Helper.closeScreen();
            return;
        }

        // The items may still be on their way
        if (System.currentTimeMillis() - windowOpenedAt < CHEST_CONTENT_TIMEOUT)
            return;

        Helper.closeScreen();

        if (!itemKey.equals(emptyChestItem)) {
            emptyChestItem = itemKey;
            emptyChestVisits = 0;
        }

        if (++emptyChestVisits >= MAX_EMPTY_CHEST_VISITS) {
            Addon.displayNotification(Addon.translate("autoCrafter.emptySource", sourceNames.getOrDefault(itemKey, itemKey)));
            stop();
        }
    }

    // ---------------------------------------------------------------- Final actions

    private void dropCraftedItems() {
        if (Helper.getChestTitle() != null) {
            Helper.closeScreen();
        } else if (Helper.isContainerOpen() || !Helper.isInventoryScreen()) {
            Helper.openInventory();
        } else if (Helper.isClickQueueEmpty()) {
            String craftItemKey = getItemKey(craftItem);
            Helper.dropItems(Helper.HOTBAR_SIZE, stack -> craftItemKey.equals(getItemKey(stack)), true);
        }
    }

    private void compress() {
        if (compState == CompState.IDLE) {
            Helper.closeScreen();
            compState = CompState.OPEN_COMP;
        }

        String title = Helper.getChestTitle();
        switch (compState) {
            case OPEN_COMP -> openCompression(title);
            case COMPRESSING -> executeCompSteps(title);
        }
    }

    private void openCompression(String title) {
        if (title == null) {
            requestMenu();
            return;
        }

        if (!Helper.isClickQueueEmpty())
            return;

        switch (title) {
            case RezepteMenu.TITLE -> {
                menuRequested = false;
                // The server sends the menu together with the current inventory
                if (Helper.getContainerStack(RezepteMenu.COMPRESSION) == null)
                    return;

                if (getNeededCompSteps().isEmpty())
                    finishCompression();
                else
                    clickAndWaitForNewWindow(RezepteMenu.COMPRESSION);
            }
            case CompressionRecipes.TITLE -> clickAndWaitForNewWindow(getBestCompSlot());
            case Compression.TITLE -> {
                compSteps = null;
                retriedCompression = false;
                compState = CompState.COMPRESSING;
            }
            case VanillaRecipe.TITLE -> Helper.closeScreen();
        }
    }

    private void executeCompSteps(String title) {
        if (title == null) {
            compState = CompState.OPEN_COMP;
            return;
        }

        if (!Helper.isClickQueueEmpty())
            return;

        ItemStack indicator = Helper.getContainerStack(RezepteMenu.PAGE_INDICATOR);
        int level = indicator == null ? -1 : Compression.parseLevel(indicator.getDisplayName());
        if (level < 0)
            return;

        if (compSteps == null)
            compSteps = getNeededCompSteps();

        if (compSteps.isEmpty()) {
            finishCompression();
            return;
        }

        int slot = RezepteMenu.navigate(level, compSteps.peek());
        clickAndWaitForNewWindow(slot);
        if (slot == RezepteMenu.CONFIRM)
            compSteps.poll();
    }

    private void finishCompression() {
        Helper.closeScreen();
        compState = CompState.FINISHED;
    }

    private Deque<Integer> getNeededCompSteps() {
        int[] itemsPerLevel = new int[CompressionLevel.values().length];
        String craftItemKey = getItemKey(craftItem);

        for (int i = 0; i < Helper.INVENTORY_SIZE; i++) {
            ItemStack stack = Helper.getInventoryStack(i);
            CompressionLevel level = Helper.getCompressionLevel(stack);
            if (level != null && craftItemKey.equals(getItemKey(stack)))
                itemsPerLevel[level.getLevel()] += Helper.getCount(stack);
        }

        return CompressionPlanner.getNeededSteps(itemsPerLevel, Compression.MAX_LEVEL);
    }

    /** Slot of the crafted item with the lowest compression level in the open menu. */
    private int getBestCompSlot() {
        String craftItemKey = getItemKey(craftItem);
        int bestSlot = RezepteMenu.FIRST_HOTBAR_SLOT;
        int bestLevel = Integer.MAX_VALUE;

        for (int i = RezepteMenu.FIRST_PLAYER_SLOT; i < RezepteMenu.FIRST_PLAYER_SLOT + Helper.INVENTORY_SIZE; i++) {
            ItemStack stack = Helper.getContainerStack(i);
            CompressionLevel level = Helper.getCompressionLevel(stack);
            if (level != null && level.getLevel() < bestLevel && craftItemKey.equals(getItemKey(stack))) {
                bestSlot = i;
                bestLevel = level.getLevel();
            }
        }
        return bestSlot;
    }

    // ---------------------------------------------------------------- Menu clicks

    private void requestMenu() {
        if (!menuRequested) {
            RezepteMenu.open();
            menuRequested = true;
        }
    }

    /**
     * The server needs a moment for these clicks and answers with a new window.
     * Closing the window before that cancels the click.
     */
    private void clickAndWaitForNewWindow(int slot) {
        clickedWindowId = Helper.getWindowId();
        clickedWindowAt = System.currentTimeMillis();
        Helper.shiftClick(slot);
    }

    private boolean isWaitingForNewWindow() {
        if (clickedWindowId == -1)
            return false;

        long elapsed = System.currentTimeMillis() - clickedWindowAt;
        if (elapsed < RezepteMenu.CLICK_INTERVAL)
            return true;

        if (Helper.getWindowId() == clickedWindowId) {
            if (elapsed < WINDOW_ANSWER_TIMEOUT)
                return true;

            // The click was ignored, so the remaining steps are determined again
            if (!retriedCompression) {
                retriedCompression = true;
                compSteps = null;
            }
        }

        clickedWindowId = -1;
        return false;
    }

    // ---------------------------------------------------------------- Items

    private static boolean isGoldIngot(ItemStack stack) {
        return Helper.isItem(stack, Const.Id.GOLD_INGOT);
    }

    private static int getGoldIngotSlot() {
        return Helper.getGoldIngotRecipeSlot(config().getGoldBlockToIngot().get() ? 9 : 1);
    }

    /** The first stack of the open chest, null if the chest is empty or contains different items. */
    private ItemStack getOnlyItemInChest() {
        ItemStack first = null;
        for (int i = 0; i < Helper.getChestSize(); i++) {
            ItemStack stack = Helper.getContainerStack(i);
            if (stack == null)
                continue;

            if (first == null)
                first = stack;
            else if (!getItemKey(first).equals(getItemKey(stack)))
                return null;
        }
        return first;
    }

    /** Identifies an item in the recipe, null for an empty stack. */
    private String getItemKey(ItemStack stack) {
        if (Helper.isEmpty(stack))
            return null;

        String name = Helper.getRegistryName(stack);
        return Helper.isMetaFreeMaterial(Helper.getRegistryName(craftItem), name) ? name : name + ":" + stack.getMetadata();
    }

    private int countStacks(String itemKey) {
        return Helper.countInventory(stack -> itemKey.equals(getItemKey(stack)));
    }

    private String getNextItemToTake() {
        for (Map.Entry<String, Integer> material : recipe.entrySet()) {
            int neededStacks = Helper.getNeededStacks(maxRecipeCount, material.getValue(), maxStackSizes.getOrDefault(material.getKey(), 64));
            if (countStacks(material.getKey()) < neededStacks)
                return material.getKey();
        }
        return null;
    }

    private static AutoCrafterSubConfig config() {
        return Addon.settings().getAutoCrafterConfig();
    }
}
