package tmb.randy.tmbgriefergames.v1_12_2.functions;

import net.labymod.api.event.Phase;
import net.labymod.api.event.client.chat.ChatReceiveEvent;
import net.labymod.api.event.client.input.MouseButtonEvent;
import net.labymod.api.event.client.input.MouseButtonEvent.Action;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.minecraft.item.ItemStack;
import tmb.randy.tmbgriefergames.api.enums.HopperState;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.Const;
import tmb.randy.tmbgriefergames.core.click.Click.Mode;
import tmb.randy.tmbgriefergames.core.click.MenuClicker;
import tmb.randy.tmbgriefergames.core.config.HopperSubConfig;
import tmb.randy.tmbgriefergames.core.enums.Functions;
import tmb.randy.tmbgriefergames.core.enums.HopperFinalAction;
import tmb.randy.tmbgriefergames.core.functions.Function;
import tmb.randy.tmbgriefergames.core.helper.HopperTracker;
import tmb.randy.tmbgriefergames.core.menu.HopperMenu;
import tmb.randy.tmbgriefergames.core.menu.HopperRadius;
import tmb.randy.tmbgriefergames.v1_12_2.Helper;

/** Applies the saved hopper settings once every time the hopper menu is opened. */
public class AutoHopper extends Function {
    /** The menu is not open for a moment while the server replaces it after a click. */
    private static final int TICKS_UNTIL_CLOSED = 5;
    /** Protects against endless clicking if the server does not accept a setting. */
    private static final int MAX_CLICKS = 30;

    private final MenuClicker clicker = new MenuClicker();
    private final HopperRadius radius = new HopperRadius();
    private int ticksWithoutMenu = 0;
    private int clicks = 0;
    private boolean filterClicked = false;
    private boolean finished = false;

    public AutoHopper() {
        super(Functions.AUTOHOPPER.name());
    }

    /** Sneaking while clicking a hopper opens the GrieferGames settings instead of the hopper inventory. */
    @Override
    public void mouseButtonEvent(MouseButtonEvent event) {
        if (!event.button().isRight() || event.action() != Action.CLICK || !config().getAutoSneak().get() || Helper.mc().currentScreen != null)
            return;

        // While connecting hoppers the click chooses the target
        if (HopperTracker.getCurrentHopperState() == HopperState.NONE && Helper.isHopper(Helper.getBlockPosAtCrosshair())) {
            event.setCancelled(true);
            Helper.sneakRightClickBlockAtCrosshair();
        }
    }

    @Override
    public void chatReceiveEvent(ChatReceiveEvent event) {
        radius.onChatMessage(event.chatMessage().getPlainText());
    }

    @Override
    public void tickEvent(GameTickEvent event) {
        if (event.phase() != Phase.PRE)
            return;

        if (!config().getEnabled().get()) {
            reset();
            return;
        }

        String title = Helper.getChestTitle();
        if (title == null) {
            if (++ticksWithoutMenu == TICKS_UNTIL_CLOSED)
                reset();
            return;
        }

        ticksWithoutMenu = 0;
        if (finished || clicks >= MAX_CLICKS || clicker.isWaiting())
            return;

        if (title.equals(HopperMenu.TITLE)) {
            // Empty until the server has sent the content of the menu
            if (Helper.getContainerStack(HopperMenu.STACK_SIZE) != null && !applyFilter() && !applyRadius() && !applyStackSize())
                applyFinalAction();
        } else if (title.equals(HopperMenu.MultiConnections.TITLE) && config().getFinalAction().get() == HopperFinalAction.MULTICONNECTION) {
            click(HopperMenu.MultiConnections.ADD_CONNECTION, Mode.PICKUP);
        }
    }

    private void reset() {
        radius.reset();
        clicks = 0;
        filterClicked = false;
        finished = false;
    }

    private boolean applyFilter() {
        ItemStack filter = Helper.getContainerStack(HopperMenu.FILTER);
        ItemStack source = Helper.getContainerStack(HopperMenu.FILTER_SOURCE);
        if (!config().getFilterItem().get() || filterClicked || Helper.isEmpty(source) || Helper.isSameItem(filter, source))
            return false;

        filterClicked = true;
        click(HopperMenu.FILTER_SOURCE, Mode.QUICK_MOVE);
        return true;
    }

    private boolean applyRadius() {
        int wanted = config().getRadius().get();
        if (wanted < 0 || !radius.clickTowards(wanted, getCurrentRadius(), clicker))
            return false;

        clicks++;
        return true;
    }

    /** Returns 0 if the hopper does not collect items. The menu has no button to decrease the radius then. */
    static int getCurrentRadius() {
        return Helper.isItem(Helper.getContainerStack(HopperMenu.RADIUS_DECREASE), Const.Id.SKULL)
            ? Helper.getCount(Helper.getContainerStack(HopperMenu.RADIUS)) : 0;
    }

    private boolean applyStackSize() {
        int wantedSize = switch (config().getStackSize().get()) {
            case SINGLEITEM -> 1;
            case TWELVE -> 12;
            case FULLSTACK -> 64;
            case NONE -> -1;
        };

        if (wantedSize < 0 || Helper.getCount(Helper.getContainerStack(HopperMenu.STACK_SIZE)) == wantedSize)
            return false;

        click(HopperMenu.STACK_SIZE, Mode.PICKUP);
        return true;
    }

    private void applyFinalAction() {
        switch (config().getFinalAction().get()) {
            case CLOSE -> Helper.getPlayer().closeScreen();
            case CONNECT -> click(HopperMenu.CONNECT, Mode.PICKUP);
            case MULTICONNECTION -> click(HopperMenu.MULTI_CONNECT, Mode.PICKUP);
            case NONE -> finished = true;
        }
    }

    private void click(int slot, Mode mode) {
        clicks++;
        clicker.click(slot, mode);
    }

    private static HopperSubConfig config() {
        return Addon.settings().getHopperSubConfig();
    }
}
