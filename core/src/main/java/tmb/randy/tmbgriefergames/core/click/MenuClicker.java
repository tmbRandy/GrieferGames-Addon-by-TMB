package tmb.randy.tmbgriefergames.core.click;

import tmb.randy.tmbgriefergames.core.click.Click.Mode;
import tmb.randy.tmbgriefergames.core.enums.QueueType;

/**
 * Clicks in menus that the server opens again after every click. Further clicks into the old window
 * would be ignored, so the next one has to wait for the new window.
 */
public final class MenuClicker {
    /** Time in ms after which a click counts as ignored by the server. */
    private static final long ANSWER_TIMEOUT = 1000;
    /** Time in ms after which the server accepts clicks in a new window. */
    private static final long NEW_WINDOW_DELAY = 150;

    private int windowId = -1;
    private long windowOpenedAt = 0;
    private int clickedWindowId = -1;
    private long clickedAt = 0;

    public void click(int slot, Mode mode) {
        ClickManager manager = ClickManager.getSharedInstance();
        clickedWindowId = manager.getWindowId();
        clickedAt = System.currentTimeMillis();
        manager.addClick(QueueType.MEDIUM, new Click(clickedWindowId, slot, mode));
    }

    /** Has to be called every tick while the menu is open. */
    public boolean isWaiting() {
        long now = System.currentTimeMillis();
        int currentWindowId = ClickManager.getSharedInstance().getWindowId();
        if (currentWindowId != windowId) {
            windowId = currentWindowId;
            windowOpenedAt = now;
        }

        return now - windowOpenedAt < NEW_WINDOW_DELAY
            || currentWindowId == clickedWindowId && now - clickedAt < ANSWER_TIMEOUT;
    }
}
