package tmb.randy.tmbgriefergames.core.helper;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.labymod.api.Laby;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.chat.ChatMessageSendEvent;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.api.events.CbChangedEvent;

public class Commander {

    /**
     * @param owner  null for a normal command, otherwise the object the exact command was queued for
     * @param onSent called right before an exact command is sent
     */
    private record Entry(String command, Object owner, Runnable onSent) {}

    private static final Commander INSTANCE = new Commander();
    private static final int COOLDOWN = 40;

    /** Commands are also queued by timer threads. */
    private final Queue<Entry> queue = new ConcurrentLinkedQueue<>();
    private int counter = 0;
    private Entry dispatching = null;

    public static Commander INSTANCE() {
        return INSTANCE;
    }

    public static void queue(String command) {
        INSTANCE.queue.offer(new Entry(command, null, null));
    }

    /** Queues a command that is sent exactly as it is, without type correction or splitting. */
    public static void queueExact(Object owner, String command, Runnable onSent) {
        INSTANCE.queue.offer(new Entry(command, owner, onSent));
    }

    /** Removes the exact commands of the owner that were not sent yet. */
    public static void cancel(Object owner) {
        INSTANCE.queue.removeIf(entry -> entry.owner() == owner);
    }

    /** Whether the message that is being sent right now must not be changed. */
    public static boolean isSendingExact() {
        return INSTANCE.dispatching != null && INSTANCE.dispatching.owner() != null;
    }

    @Subscribe
    public void onGameTick(GameTickEvent event) {
        if(!Addon.isGG())
            return;

        if (counter > 0) {
            counter--;
            return;
        }

        Entry entry = queue.poll();
        if (entry != null) {
            dispatching = entry;
            try {
                if (entry.onSent() != null)
                    entry.onSent().run();
                if (entry.owner() == null)
                    Laby.labyAPI().minecraft().chatExecutor().chat(entry.command());
                else
                    Laby.labyAPI().minecraft().chatExecutor().chat(entry.command(), false);
            } finally {
                dispatching = null;
            }
            counter = COOLDOWN;
        }
    }

    @Subscribe
    public void onChatMessageSend(ChatMessageSendEvent event) {

        if(!Addon.isGG())
            return;

        String message = event.getMessage();
        if (message == null) return;
        if (!message.startsWith("/")) {
            return;
        }

        if (dispatching != null)
            return;

        queue(message);
        event.setCancelled(true);
    }


    @Subscribe
    public void cbChangedEvent(CbChangedEvent event) {
        if(!Addon.isGG())
            return;

        counter = 0;
        dispatching = null;
        queue.clear();
    }

    public static boolean canSend() {
        return INSTANCE.counter == 0 && INSTANCE.queue.isEmpty();
    }

}
