package tmb.randy.tmbgriefergames.core.menu;

import tmb.randy.tmbgriefergames.core.Const;
import tmb.randy.tmbgriefergames.core.click.Click.Mode;
import tmb.randy.tmbgriefergames.core.click.MenuClicker;

/** Changes the radius in the {@link HopperMenu} with as few clicks as possible. */
public final class HopperRadius {
    public static final int MAX = 15;

    private boolean jumpedToMax = false;
    /** Close to the plot border the server refuses to jump to the maximum, but still accepts single steps. */
    private boolean jumpRefused = false;
    private boolean borderReached = false;

    public void reset() {
        jumpedToMax = false;
        jumpRefused = false;
        borderReached = false;
    }

    public void onChatMessage(String message) {
        if (!message.endsWith(Const.Chat.PLOT_BORDER_REACHED))
            return;

        if (jumpedToMax)
            jumpRefused = true;
        else
            borderReached = true;
    }

    /**
     * Does the next click on the way to the wanted radius.
     *
     * @param current 0 if the hopper does not collect items
     * @return false if the radius is set or cannot be increased any further
     */
    public boolean clickTowards(int wanted, int current, MenuClicker clicker) {
        if (wanted == current || wanted > current && borderReached)
            return false;

        boolean increase = wanted > current;
        // A normal click changes the radius by one, a shift click jumps to the maximum or to zero
        int singleClicks = Math.abs(wanted - current);
        int clicksWithJump = 1 + (increase ? MAX - wanted : wanted);
        boolean jump = clicksWithJump < singleClicks && !(increase && jumpRefused) || wanted == 0;

        jumpedToMax = jump && increase;
        clicker.click(increase ? HopperMenu.RADIUS_INCREASE : HopperMenu.RADIUS_DECREASE, jump ? Mode.QUICK_MOVE : Mode.PICKUP);
        return true;
    }
}
