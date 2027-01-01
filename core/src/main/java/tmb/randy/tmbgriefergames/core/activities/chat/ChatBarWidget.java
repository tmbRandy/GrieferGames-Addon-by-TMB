package tmb.randy.tmbgriefergames.core.activities.chat;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.gui.lss.property.annotation.AutoWidget;
import net.labymod.api.client.gui.screen.Parent;
import net.labymod.api.client.gui.screen.widget.AbstractWidget;
import net.labymod.api.client.gui.screen.widget.widgets.ComponentWidget;
import net.labymod.api.client.gui.screen.widget.widgets.DivWidget;
import net.labymod.api.client.gui.screen.widget.widgets.layout.list.HorizontalListWidget;
import net.labymod.api.client.gui.screen.widget.widgets.layout.list.VerticalListWidget;
import net.labymod.api.client.gui.screen.widget.widgets.renderer.IconWidget;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.Conversation;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.OptimizedChat;

/**
 * The heads of all open conversations, in several rows if one is too short. They stand above the main chat or,
 * while a conversation is open, hang below its window like tabs.
 */
@AutoWidget
public class ChatBarWidget extends VerticalListWidget<HorizontalListWidget> {

    /** Size of a head including the gap to the next one, see chatbar.lss. */
    private static final int HEAD_SIZE = 21;
    /** The open chat has buttons above its right end if there are no tabs. */
    private static final int CHAT_BUTTONS_WIDTH = 30;
    private static final int MAX_UNREAD = 99;

    private final OptimizedChat chat;
    private final Consumer<Conversation> onClick;
    /** Null if the bar belongs to the main chat. */
    private final Supplier<ChatAnchor> window;
    private ChatAnchor anchor;
    private int revision = -1;
    private int height;

    ChatBarWidget(OptimizedChat chat, Consumer<Conversation> onClick) {
        this(chat, onClick, null);
    }

    /** @param window the lower edge of the window the bar is attached to */
    ChatBarWidget(OptimizedChat chat, Consumer<Conversation> onClick, Supplier<ChatAnchor> window) {
        this.chat = chat;
        this.onClick = onClick;
        this.window = window;
        addId("chat-bar");
        if (window != null)
            addId("tabs");
    }

    static int columns(float width) {
        return Math.max(1, (int) (width / HEAD_SIZE));
    }

    static int height(OptimizedChat chat, float width) {
        return Math.ceilDiv(chat.conversations().size(), columns(width)) * HEAD_SIZE;
    }

    private ChatAnchor findAnchor() {
        if (window != null) return window.get();
        ChatAnchor main = ChatAnchor.find(getRoot().bounds().getHeight());
        return new ChatAnchor(main.left(), main.top(), main.width() - CHAT_BUTTONS_WIDTH);
    }

    @Override
    public void initialize(Parent parent) {
        super.initialize(parent);

        anchor = findAnchor();
        revision = chat.revision();

        int columns = columns(anchor.width());
        height = height(chat, anchor.width());
        updatePosition();

        HorizontalListWidget row = null;
        int index = 0;
        for (Conversation conversation : chat.conversations()) {
            if (index++ % columns == 0) {
                row = new HorizontalListWidget();
                row.addId("chat-bar-row");
                addChild(row);
            }
            row.addEntry(createHead(conversation));
        }
    }

    /** Rebuilds the bar if a conversation changed and keeps it at the chat, whose height changes with its messages. */
    void update() {
        ChatAnchor current = findAnchor();
        if (revision != chat.revision() || current.width() != anchor.width()) {
            reInitialize();
        } else if (!current.equals(anchor)) {
            anchor = current;
            updatePosition();
        }
    }

    private void updatePosition() {
        setVariable("--chat-bar-left", anchor.left());
        setVariable("--chat-bar-top", window != null ? anchor.top() : Math.max(0, anchor.top() - height));
    }

    private AbstractWidget<?> createHead(Conversation conversation) {
        DivWidget head = new DivWidget();
        head.addId("chat-head");
        // The window already shows the name, and the tooltip would cover the next heads
        if (conversation == chat.opened())
            head.addId("opened");
        else
            head.setHoverComponent(Component.text(conversation.display()));
        head.setPressable(() -> onClick.accept(conversation));
        head.createContextMenuLazy(menu -> ConversationMenu.fill(menu, chat, conversation));

        IconWidget face = new IconWidget(conversation.head());
        face.addId("face");
        head.addChild(face);

        if (conversation.unread() > 0) {
            DivWidget badge = new DivWidget();
            badge.addId("badge");
            int unread = Math.min(conversation.unread(), MAX_UNREAD);
            badge.addChild(ComponentWidget.text(String.valueOf(unread)).addId("badge-count"));
            if (unread > 9)
                badge.addId("wide");
            head.addChild(badge);
        }
        return head;
    }
}
