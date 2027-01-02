package tmb.randy.tmbgriefergames.core.menu;

import tmb.randy.tmbgriefergames.core.helper.Commander;

/**
 * A command that opens a menu. {@link #request()} can be called every tick until the menu is open,
 * the command is only sent again if the server has not answered for a while.
 */
public final class MenuCommand {
    private static final long RETRY_DELAY_MS = 3000;

    private final String command;
    private boolean queued = false;
    private long sentAt = 0;

    public MenuCommand(String command) {
        this.command = command;
    }

    public void request() {
        if (queued || System.currentTimeMillis() - sentAt < RETRY_DELAY_MS)
            return;

        queued = true;
        Commander.queueExact(this, command, () -> {
            queued = false;
            sentAt = System.currentTimeMillis();
        });
    }

    /** Takes back a request that was not sent yet and allows the next one at once. */
    public void cancel() {
        Commander.cancel(this);
        queued = false;
        sentAt = 0;
    }
}
