package tmb.randy.tmbgriefergames.core.functions.chat.optimized;

import java.util.ArrayList;
import java.util.List;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.ChatLine.Type;

/** One bubble of a conversation. */
public class ChatEntry {

    public enum State {SENDING, SENT, FAILED}

    /** The message split outside of this chat cuts after this many characters, even within a word. */
    private static final int CLASSIC_PART_LENGTH = 97;

    private final Type type;
    private String text;
    private final long started = System.currentTimeMillis();
    private long time = started;
    /** The latest message of the server in this entry, which tells whether another part follows. */
    private String lastPart;

    /** The parts of an own message that the server has not confirmed yet. */
    private final List<String> unconfirmed;
    private final int parts;
    private int dispatched;
    private long lastDispatch;
    private State state;

    /** An entry the server sent. */
    ChatEntry(ChatLine line) {
        this.type = line.type();
        this.text = line.text();
        this.lastPart = line.text();
        this.unconfirmed = List.of();
        this.parts = 1;
        this.state = State.SENT;
    }

    /** An own message that is sent in one or more parts. */
    ChatEntry(String text, List<String> parts) {
        this.type = Type.MESSAGE_OUT;
        this.text = text;
        this.unconfirmed = new ArrayList<>(parts);
        this.parts = parts.size();
        this.state = State.SENDING;
    }

    /**
     * Adds the next part of a long message that was split because of the message limit. Such a part
     * is so long that the first word of the next one did not fit anymore.
     *
     * @param limit the longest text that fits into one message
     * @return whether the message belongs to this entry
     */
    boolean append(ChatLine line, int limit, long timeout) {
        if (type != line.type() || lastPart == null || line.text().isEmpty()
            || System.currentTimeMillis() - time > timeout) return false;

        String firstWord = line.text().split(" ", 2)[0];
        boolean cutInWord = lastPart.length() == CLASSIC_PART_LENGTH;
        if (!cutInWord && lastPart.length() + 1 + firstWord.length() <= limit) return false;

        text += (cutInWord ? "" : " ") + line.text();
        lastPart = line.text();
        time = System.currentTimeMillis();
        return true;
    }

    /** Whether both are messages of the same player in a row, which are shown in one bubble. */
    public boolean isFollowedBy(ChatEntry next, long maxGap) {
        return type == next.type && type.isMessage()
            && state == State.SENT && next.state == State.SENT
            && next.started - time <= maxGap;
    }

    void onDispatch() {
        dispatched++;
        lastDispatch = System.currentTimeMillis();
    }

    /** Returns whether the message from the server is a part of this entry. */
    boolean confirm(String part) {
        int confirmed = parts - unconfirmed.size();
        if (unconfirmed.isEmpty() || dispatched <= confirmed) return false;

        // The server can change the text, so a part that is on its way is also accepted without an exact match
        int index = unconfirmed.indexOf(part);
        if (index < 0 && state == State.FAILED) return false;

        unconfirmed.remove(Math.max(index, 0));
        time = System.currentTimeMillis();
        if (unconfirmed.isEmpty())
            state = State.SENT;
        return true;
    }

    /** Whether a part was sent that the server has not answered yet. */
    boolean isAwaitingConfirmation() {
        return state == State.SENDING && dispatched > confirmedParts();
    }

    boolean isTimedOut(long timeout) {
        return isAwaitingConfirmation() && System.currentTimeMillis() - lastDispatch > timeout;
    }

    void fail() {
        if (state == State.SENDING)
            state = State.FAILED;
    }

    public Type type() {
        return type;
    }

    public String text() {
        return text;
    }

    public long time() {
        return time;
    }

    public State state() {
        return state;
    }

    public int parts() {
        return parts;
    }

    public int confirmedParts() {
        return parts - unconfirmed.size();
    }
}
