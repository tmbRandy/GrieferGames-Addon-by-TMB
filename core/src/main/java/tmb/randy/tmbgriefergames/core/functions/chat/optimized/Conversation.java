package tmb.randy.tmbgriefergames.core.functions.chat.optimized;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.labymod.api.Laby;
import net.labymod.api.client.gui.icon.Icon;
import net.labymod.api.client.network.ClientPacketListener;
import net.labymod.api.client.network.NetworkPlayerInfo;
import tmb.randy.tmbgriefergames.core.functions.chat.ChatPartner;

/** The chat with one player. It is kept until the game closes or the user closes the chat. */
public class Conversation {

    private static final int MAX_ENTRIES = 200;

    private final List<ChatEntry> entries = new ArrayList<>();
    private ChatPartner partner;
    private Icon head;
    private int unread;
    private String draft = "";

    Conversation(ChatPartner partner) {
        this.partner = partner;
    }

    void add(ChatEntry entry) {
        entries.add(entry);
        if (entries.size() > MAX_ENTRIES)
            entries.removeFirst();
    }

    /** Rank and suffix of a player can change. */
    void updatePartner(ChatPartner partner) {
        this.partner = partner;
    }

    void addUnread() {
        unread++;
    }

    void markRead() {
        unread = 0;
    }

    public String name() {
        return partner.name();
    }

    public String display() {
        return partner.display();
    }

    public List<ChatEntry> entries() {
        return Collections.unmodifiableList(entries);
    }

    public int unread() {
        return unread;
    }

    /** The text that was typed but not sent yet. */
    public String draft() {
        return draft;
    }

    public void setDraft(String draft) {
        this.draft = draft;
    }

    public Icon head() {
        if (head == null) {
            ClientPacketListener listener = Laby.labyAPI().minecraft().getClientPacketListener();
            NetworkPlayerInfo info = listener == null ? null : listener.getNetworkPlayerInfo(name());
            head = info == null ? Icon.head(name()) : Icon.head(info.profile().getUniqueId());
        }
        return head;
    }
}
