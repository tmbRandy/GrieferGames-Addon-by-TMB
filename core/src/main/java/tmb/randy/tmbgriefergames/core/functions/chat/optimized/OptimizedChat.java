package tmb.randy.tmbgriefergames.core.functions.chat.optimized;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.labymod.api.Constants.Resources;
import net.labymod.api.Laby;
import net.labymod.api.client.Minecraft;
import net.labymod.api.client.gui.screen.key.Key;
import net.labymod.api.event.client.chat.ChatReceiveEvent;
import net.labymod.api.event.client.input.KeyEvent;
import net.labymod.api.event.client.input.KeyEvent.State;
import net.labymod.api.event.client.input.MouseButtonEvent;
import net.labymod.api.event.client.input.MouseButtonEvent.Action;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import tmb.randy.tmbgriefergames.api.events.CbChangedEvent;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.Const;
import tmb.randy.tmbgriefergames.core.activities.chat.ConversationActivity;
import tmb.randy.tmbgriefergames.core.enums.ChatMode;
import tmb.randy.tmbgriefergames.core.enums.Functions;
import tmb.randy.tmbgriefergames.core.functions.Function;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.ChatLine.Type;
import tmb.randy.tmbgriefergames.core.helper.Commander;

/**
 * Moves private messages out of the normal chat into one conversation per player. Payments and teleport requests
 * follow if the player already has a conversation, but they do not start one.
 * The conversations are shown by the chat bar and the conversation window.
 */
public class OptimizedChat extends Function {

    /** GrieferGames cuts off everything behind this, including the command. */
    private static final int MAX_MESSAGE_LENGTH = 100;
    private static final long CONFIRM_TIMEOUT_MILLIS = 8_000;
    private static final long REQUEST_HINT_MILLIS = 2_000;
    /** The parts of a long message arrive about every two seconds. */
    private static final long NEXT_PART_MILLIS = 10_000;
    private static final String PLAYER_NOT_FOUND = "Fehler: Spieler nicht gefunden.";

    private final Map<String, Conversation> conversations = new LinkedHashMap<>();
    private Conversation opened;
    private Conversation lastOpened;
    private boolean openLast;
    private long lastRequest;
    private ChatEntry openRequest;
    private int revision;

    public OptimizedChat() {
        super(Functions.OPTIMIZEDCHAT.name());
    }

    public static boolean isEnabled() {
        return Addon.settings().getChatConfig().getChatMode().get() == ChatMode.OPTIMIZED;
    }

    @Override
    public void chatReceiveEvent(ChatReceiveEvent event) {
        if (!isEnabled() || event.isCancelled()) return;

        String message = event.chatMessage().getPlainText();
        ChatLine line = ChatLine.parse(message);

        if (line == null) {
            if (isRequestHint(message) || (message.strip().equals(PLAYER_NOT_FOUND) && failUnconfirmed()))
                event.setCancelled(true);
            return;
        }

        if (!line.type().isMessage() && !conversations.containsKey(key(line.partner().name()))) {
            if (line.type().isTeleportRequest()) {
                // The server would now answer this request, and its hint belongs to the normal chat as well
                openRequest = null;
                lastRequest = 0;
                revision++;
            }
            return;
        }

        event.setCancelled(true);
        receive(line);
    }

    @Override
    public void keyEvent(KeyEvent event) {
        if (event.state() == State.PRESS && isLastChatHotkey(event.key())) {
            event.setCancelled(true);
            openLast = true;
        }
    }

    @Override
    public void mouseButtonEvent(MouseButtonEvent event) {
        if (event.action() == Action.CLICK && isLastChatHotkey(event.button())) {
            event.setCancelled(true);
            openLast = true;
        }
    }

    /** Shift and the key that opens the chat of Minecraft, if there is a conversation to show instead. */
    private boolean isLastChatHotkey(Key key) {
        Minecraft minecraft = Laby.labyAPI().minecraft();
        return isEnabled() && !conversations.isEmpty()
            && (minecraft.isKeyPressed(Key.L_SHIFT) || minecraft.isKeyPressed(Key.R_SHIFT))
            && !minecraft.minecraftWindow().isScreenOpened()
            && key.equals(minecraft.options().getInputMapping("key.chat").key());
    }

    /** The one that was opened last, or the one with the latest entry if it was closed or none was opened yet. */
    private Conversation lastConversation() {
        if (conversations.containsValue(lastOpened)) return lastOpened;
        return Collections.max(conversations.values(), Comparator.comparingLong(
            conversation -> conversation.entries().getLast().time()));
    }

    @Override
    public void tickEvent(GameTickEvent event) {
        // Not right when the key is pressed, as the window would receive its character
        if (openLast) {
            openLast = false;
            if (!conversations.isEmpty())
                Laby.labyAPI().minecraft().minecraftWindow().displayScreen(new ConversationActivity(this, lastConversation()));
        }

        for (Conversation conversation : conversations.values()) {
            for (ChatEntry entry : conversation.entries()) {
                if (entry.isTimedOut(CONFIRM_TIMEOUT_MILLIS))
                    fail(entry);
            }
        }
    }

    /** Marks the message the server is rejecting as failed. Returns false if none is waiting for an answer. */
    private boolean failUnconfirmed() {
        for (Conversation conversation : conversations.values()) {
            for (ChatEntry entry : conversation.entries()) {
                if (entry.isAwaitingConfirmation()) {
                    fail(entry);
                    return true;
                }
            }
        }
        return false;
    }

    /** The remaining parts make no sense without the failed one. */
    private void fail(ChatEntry entry) {
        Commander.cancel(entry);
        entry.fail();
        revision++;
    }

    @Override
    public void cbChangedEvent(CbChangedEvent event) {
        // The command queue is cleared as well, so the remaining parts are never sent
        for (Conversation conversation : conversations.values())
            conversation.entries().forEach(ChatEntry::fail);
        openRequest = null;
        revision++;
    }

    /** Sends the text to the player, split into as many messages as needed. Commands are executed instead. */
    public void send(Conversation conversation, String input) {
        // The server kicks players who send control characters or the paragraph sign
        String text = input.replaceAll("[\\p{Cntrl}§\\s]+", " ").strip();
        if (text.isEmpty()) return;

        if (text.startsWith("/")) {
            Laby.labyAPI().minecraft().chatExecutor().chat(PlayerCommand.complete(text, conversation.name()));
            return;
        }

        String command = Const.Cmd.MSG + conversation.name() + " ";
        List<String> parts = split(text, MAX_MESSAGE_LENGTH - command.length());
        ChatEntry entry = new ChatEntry(text, parts);
        conversation.add(entry);
        for (String part : parts) {
            Commander.queueExact(entry, command + part, entry::onDispatch);
        }
        revision++;
    }

    /** Executes a command on the player, e.g. to ignore them. The reason can be null. */
    public void execute(Conversation conversation, String command, String reason) {
        String target = command + conversation.name();
        Commander.queueExact(this, reason == null ? target : target + " " + reason, null);
    }

    /** Splits between words where possible. */
    static List<String> split(String text, int maxLength) {
        List<String> parts = new ArrayList<>();
        while (text.length() > maxLength) {
            int end = text.lastIndexOf(' ', maxLength);
            if (end <= 0) {
                end = maxLength;
                if (Character.isHighSurrogate(text.charAt(end - 1)))
                    end--;
            }
            parts.add(text.substring(0, end).strip());
            text = text.substring(end).strip();
        }
        if (!text.isEmpty())
            parts.add(text);
        return parts;
    }

    /** The server always answers the latest request, so older ones must not offer it. */
    public boolean isAnswerable(ChatEntry request) {
        return request == openRequest;
    }

    public void answerRequest(boolean accept) {
        openRequest = null;
        revision++;
        Commander.queue(accept ? Const.Cmd.TPACCEPT : Const.Cmd.TPDENY);
    }

    /** The conversation whose window is open, null if there is none. */
    public Conversation opened() {
        return opened;
    }

    public void setOpened(Conversation conversation) {
        opened = conversation;
        if (conversation != null) {
            lastOpened = conversation;
            conversation.markRead();
        }
        revision++;
    }

    public void close(Conversation conversation) {
        conversation.entries().forEach(Commander::cancel);
        conversations.remove(key(conversation.name()));
        revision++;
    }

    public Collection<Conversation> conversations() {
        return Collections.unmodifiableCollection(conversations.values());
    }

    /** Changes with every change of a conversation, so that the widgets know when to rebuild. */
    public int revision() {
        return revision;
    }

    private void receive(ChatLine line) {
        Conversation conversation = conversations.computeIfAbsent(
            key(line.partner().name()), name -> new Conversation(line.partner()));
        conversation.updatePartner(line.partner());
        revision++;

        if (line.type() == Type.MESSAGE_OUT && confirm(conversation, line.text())) return;

        if (line.type().isMessage() && appendPart(conversation, line)) {
            // The parts of a long message count as one
            if (line.type().isIncoming() && conversation != opened && conversation.unread() == 0)
                conversation.addUnread();
            return;
        }

        ChatEntry entry = new ChatEntry(line);
        conversation.add(entry);
        if (line.type().isTeleportRequest()) {
            lastRequest = System.currentTimeMillis();
            openRequest = entry;
        }

        if (line.type().isIncoming() && conversation != opened) {
            conversation.addUnread();
            Laby.labyAPI().minecraft().sounds().playSound(Resources.SOUND_CHAT_MESSAGE, 0.35F, 1.0F);
        }
    }

    /** Puts a long message that was sent in several parts back together, even if something else came in between. */
    private static boolean appendPart(Conversation conversation, ChatLine line) {
        String recipient = line.type().isIncoming() ? Laby.labyAPI().getName() : conversation.name();
        int limit = MAX_MESSAGE_LENGTH - Const.Cmd.MSG.length() - recipient.length() - 1;
        for (ChatEntry entry : conversation.entries().reversed()) {
            if (entry.type() == line.type())
                return entry.append(line, limit, NEXT_PART_MILLIS);
        }
        return false;
    }

    /** Own messages are already shown when they are sent, the answer of the server only confirms them. */
    private static boolean confirm(Conversation conversation, String text) {
        for (ChatEntry entry : conversation.entries()) {
            if (entry.confirm(text)) return true;
        }
        return false;
    }

    /** The server explains how to answer a teleport request, the window has buttons for that. */
    private boolean isRequestHint(String message) {
        return System.currentTimeMillis() - lastRequest < REQUEST_HINT_MILLIS
            && !message.contains("»") && !message.contains("┃")
            && (message.contains(Const.Cmd.TPACCEPT) || message.contains(Const.Cmd.TPDENY)
            || message.matches(".*Anfrage.*Sekunden.*"));
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
