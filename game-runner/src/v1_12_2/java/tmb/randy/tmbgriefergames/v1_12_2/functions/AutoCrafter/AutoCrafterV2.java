package tmb.randy.tmbgriefergames.v1_12_2.functions.AutoCrafter;

import net.labymod.api.client.gui.screen.key.Key;
import net.labymod.api.event.Phase;
import net.labymod.api.event.client.input.KeyEvent;
import net.labymod.api.event.client.input.KeyEvent.State;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.minecraft.item.ItemStack;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.Const;
import tmb.randy.tmbgriefergames.core.enums.CompressionLevel;
import tmb.randy.tmbgriefergames.core.enums.Functions;
import tmb.randy.tmbgriefergames.core.functions.ActiveFunction;
import tmb.randy.tmbgriefergames.core.menu.MenuCommand;
import tmb.randy.tmbgriefergames.core.menu.RezepteMenu;
import tmb.randy.tmbgriefergames.core.menu.RezepteMenu.Compression;
import tmb.randy.tmbgriefergames.core.menu.RezepteMenu.CompressionRecipes;
import tmb.randy.tmbgriefergames.core.menu.RezepteMenu.MinecraftRecipes;
import tmb.randy.tmbgriefergames.core.menu.RezepteMenu.VanillaRecipe;
import tmb.randy.tmbgriefergames.v1_12_2.Helper;

/** Crafts via the /rezepte menu until the inventory is full, then compresses or drops the result. */
public class AutoCrafterV2 extends ActiveFunction {
    private enum Step {
        OPEN_RECIPES, OPEN_CRAFT_PAGE, CRAFT,
        OPEN_INVENTORY, DROP_ITEMS,
        GO_BACK, OPEN_COMPRESSION, COMPRESS, RESTART
    }

    /** Time in ms after which a compression click counts as answered, even without a new window. */
    private static final long COMP_ANSWER_TIMEOUT = 1000;
    private static final int TICKS_BETWEEN_CRAFTS = 6;
    private static final int FULL_INVENTORY_STACKS = 27;
    /** The first hotbar slot in the inventory window, its stack is kept to find the recipe again. */
    private static final int KEPT_SLOT = 36;

    private final MenuCommand openMenu = new MenuCommand(Const.Cmd.REZEPTE);
    private int cooldown;
    private long lastMenuClickAt = 0;
    /** Window of the last compression click, -1 if no answer is expected. */
    private int compressedWindowId = -1;
    private int compressionLevel;
    private ItemStack itemToCraft;
    private Step step = Step.OPEN_RECIPES;

    public AutoCrafterV2() {
        super(Functions.CRAFTV2.name());
    }

    @Override
    public void keyEvent(KeyEvent event) {
        if (event.state() == State.PRESS && event.key() == Key.ESCAPE && isEnabled())
            stop();
    }

    @Override
    public boolean start(String[] arguments) {
        if (!super.start(arguments))
            return false;

        ItemStack firstItem = Helper.getInventoryStack(0);
        if (!Helper.isEmpty(firstItem))
            itemToCraft = firstItem.copy();
        return true;
    }

    @Override
    public boolean stop() {
        if (!super.stop())
            return false;

        openMenu.cancel();
        itemToCraft = null;
        step = Step.OPEN_RECIPES;
        compressedWindowId = -1;
        return true;
    }

    @Override
    public void tickEvent(GameTickEvent event) {
        if (event.phase() != Phase.PRE || !isEnabled() || isWaitingForServer())
            return;

        String title = Helper.getChestTitle();

        switch (step) {
            case OPEN_RECIPES -> {
                if (title == null)
                    openMenu.request();
                else if (title.equals(RezepteMenu.TITLE))
                    click(RezepteMenu.MINECRAFT_RECIPES);
                else if (title.equals(MinecraftRecipes.TITLE))
                    step = Step.OPEN_CRAFT_PAGE;
            }
            case OPEN_CRAFT_PAGE -> {
                if (MinecraftRecipes.TITLE.equals(title))
                    openRecipeOfItem();
                else if (VanillaRecipe.TITLE.equals(title))
                    step = Step.CRAFT;
            }
            case CRAFT -> craft();
            case OPEN_INVENTORY -> {
                if (Helper.isInventoryScreen())
                    step = Step.DROP_ITEMS;
                else
                    Helper.openInventory();
            }
            case DROP_ITEMS -> dropItems();
            case GO_BACK -> {
                if (RezepteMenu.TITLE.equals(title))
                    step = Step.OPEN_COMPRESSION;
                else if (itemToCraft != null && (VanillaRecipe.TITLE.equals(title) || MinecraftRecipes.TITLE.equals(title)))
                    click(RezepteMenu.BACK);
            }
            case OPEN_COMPRESSION -> openCompression(title);
            case COMPRESS -> {
                if (title != null && Helper.isClickQueueEmpty())
                    compress();
            }
            case RESTART -> {
                if (MinecraftRecipes.TITLE.equals(title))
                    step = Step.OPEN_CRAFT_PAGE;
                else if (RezepteMenu.TITLE.equals(title))
                    click(RezepteMenu.MINECRAFT_RECIPES);
                else if (title != null)
                    click(RezepteMenu.BACK);
            }
        }
    }

    /** Clicks the item in the recipe overview. Until the first craft the player picks the recipe manually. */
    private void openRecipeOfItem() {
        if (itemToCraft == null)
            return;

        if (Helper.isItem(itemToCraft, Const.Id.GOLD_INGOT)) {
            click(Helper.getGoldIngotRecipeSlot(1));
        } else {
            int slot = Helper.findContainerSlot(RezepteMenu.FIRST_PLAYER_SLOT, Helper.getContainerSize(), this::isItemToCraft);
            if (slot >= 0)
                click(slot);
        }
    }

    private void craft() {
        if (itemToCraft == null) {
            ItemStack result = Helper.getContainerStack(VanillaRecipe.RESULT);
            if (result == null)
                return;
            itemToCraft = result.copy();
        }

        if (countCraftedStacks() >= FULL_INVENTORY_STACKS) {
            switch (Addon.settings().getAutoCrafterConfig().getFinalActionV2().get()) {
                case COMP -> step = Step.GO_BACK;
                case DROP -> {
                    Helper.getPlayer().closeScreen();
                    step = Step.OPEN_INVENTORY;
                }
            }
        } else if (cooldown < TICKS_BETWEEN_CRAFTS) {
            cooldown++;
        } else {
            cooldown = 0;
            Helper.shiftClick(RezepteMenu.CONFIRM);
        }
    }

    private void dropItems() {
        if (!Helper.isInventoryScreen() || !Helper.isClickQueueEmpty())
            return;

        if (countCraftedStacks() <= 1) {
            Helper.getPlayer().closeScreen();
            step = Step.OPEN_RECIPES;
            return;
        }

        for (int slot = Helper.HOTBAR_SIZE; slot < Helper.getContainerSize(); slot++) {
            if (slot != KEPT_SLOT && isItemToCraft(Helper.getContainerStack(slot)))
                Helper.dropClick(slot);
        }
    }

    private void openCompression(String title) {
        if (RezepteMenu.TITLE.equals(title)) {
            click(RezepteMenu.COMPRESSION);
        } else if (CompressionRecipes.TITLE.equals(title)) {
            int slot = Helper.findInventorySlot(stack -> {
                if (!isItemToCraft(stack))
                    return false;
                CompressionLevel level = Helper.getCompressionLevel(stack);
                return level == null || level == CompressionLevel.NONE;
            });
            click(slot >= 0 ? Helper.toContainerSlot(slot, Helper.getChestSize()) : RezepteMenu.FIRST_HOTBAR_SLOT);
        } else if (Compression.TITLE.equals(title)) {
            compressionLevel = 1;
            step = Step.COMPRESS;
        }
    }

    /** Executes every compression level once, one after another. */
    private void compress() {
        ItemStack indicator = Helper.getContainerStack(RezepteMenu.PAGE_INDICATOR);
        int level = indicator == null ? -1 : Compression.parseLevel(indicator.getDisplayName());
        if (level < 0)
            return;

        int slot = RezepteMenu.navigate(level, compressionLevel);
        click(slot);

        if (slot == RezepteMenu.CONFIRM) {
            compressedWindowId = Helper.getWindowId();
            if (++compressionLevel > Compression.MAX_LEVEL)
                step = Step.RESTART;
        }
    }

    /** Closing or clicking a menu before the server has processed the last click would cancel that click. */
    private boolean isWaitingForServer() {
        long elapsed = System.currentTimeMillis() - lastMenuClickAt;
        return elapsed < RezepteMenu.CLICK_INTERVAL
            || (Helper.getWindowId() == compressedWindowId && elapsed < COMP_ANSWER_TIMEOUT);
    }

    private void click(int slot) {
        lastMenuClickAt = System.currentTimeMillis();
        compressedWindowId = -1;
        Helper.shiftClick(slot);
    }

    private boolean isItemToCraft(ItemStack stack) {
        return Helper.isSameItem(stack, itemToCraft);
    }

    private int countCraftedStacks() {
        return Helper.countInventory(this::isItemToCraft);
    }
}
