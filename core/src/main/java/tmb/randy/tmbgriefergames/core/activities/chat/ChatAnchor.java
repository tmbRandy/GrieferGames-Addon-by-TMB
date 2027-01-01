package tmb.randy.tmbgriefergames.core.activities.chat;

import java.util.ArrayList;
import java.util.List;
import net.labymod.api.Laby;
import net.labymod.api.client.chat.advanced.ChatMessagesWidget;
import net.labymod.api.client.chat.advanced.IngameChatTab;
import net.labymod.api.client.chat.prefix.ChatPrefix;
import net.labymod.api.client.gui.screen.activity.activities.ingame.chat.WindowAccessor;
import net.labymod.api.client.gui.screen.activity.types.IngameOverlayActivity;
import net.labymod.api.client.gui.screen.widget.Widget;
import net.labymod.api.client.gui.screen.widget.WrappedWidget;
import net.labymod.api.client.gui.screen.widget.attributes.bounds.Bounds;
import net.labymod.api.client.options.MinecraftOptions;
import net.labymod.api.client.render.font.RenderableComponent;
import net.labymod.api.configuration.labymod.chat.AdvancedChatMessage;
import net.labymod.api.configuration.labymod.chat.ChatWindow;
import net.labymod.api.util.math.MathHelper;
import net.labymod.api.util.time.TimeUtil;
import tmb.randy.tmbgriefergames.core.Addon;

/** The edge the chat bar is attached to, usually the upper one of what is visible of the main chat. */
record ChatAnchor(float left, float top, float width) {

    /** A closed chat shows each message for ten seconds. */
    private static final long VISIBLE_MILLIS = 10_000;

    // Values of the LabyMod chat, see ChatMessagesWidget
    private static final int MULTI_LINE_INDENT = 4;
    private static final int SCROLLBAR_WIDTH = 4;

    private static final float VANILLA_CHAT_LEFT = 2;
    private static final float VANILLA_LINE_HEIGHT = 9;
    private static final float VANILLA_CHAT_BOTTOM = 40;
    private static final float VANILLA_CHAT_BOTTOM_1_8 = 28;

    static ChatAnchor find(float screenHeight) {
        boolean open = Laby.references().chatAccessor().isChatOpen();
        if (Laby.references().chatAccessor() instanceof IngameOverlayActivity chat && chat.isVisible()) {
            List<Widget> widgets = new ArrayList<>();
            collect(chat.document(), WindowAccessor.class, widgets);

            // The widgets have the same order as the windows
            int index = 0;
            for (ChatWindow window : Laby.references().advancedChatController().getWindows()) {
                if (window.isMainWindow() && index < widgets.size()) {
                    Widget widget = widgets.get(index);
                    if (widget.bounds().getWidth() > 0)
                        return new ChatAnchor(widget.bounds().getLeft(), findTop(window, widget, open), widget.bounds().getWidth());
                }
                index++;
            }
        }
        return findVanilla(screenHeight);
    }

    private static float findTop(ChatWindow window, Widget widget, boolean open) {
        List<Widget> contents = new ArrayList<>();
        collect(widget, ChatMessagesWidget.class, contents);

        // With tabs, the open chat always fills its window
        if (contents.isEmpty() || !(window.getActiveTab() instanceof IngameChatTab tab)
            || open && ((WindowAccessor) widget).isAttachedToTop())
            return open ? widget.bounds().getTop() : widget.bounds().getBottom();

        MinecraftOptions options = Laby.labyAPI().minecraft().options();
        Bounds bounds = contents.getFirst().bounds();
        double scale = options.getChatScale();
        float textHeight = Laby.references().textRendererProvider().getRenderer().getLineHeight();
        int lineHeight = MathHelper.ceil((int) (textHeight * (options.getChatLineSpacing() + 1)) * scale);

        float height = open ? bounds.getHeight() : Math.min(bounds.getHeight(), options.getChatHeightClosed());
        int max = (int) height / lineHeight;
        int lines = 0;
        // Starts with the newest message
        for (AdvancedChatMessage message : tab.getMessages()) {
            if (lines >= max || !open && TimeUtil.getMillis() - message.timestamp() >= VISIBLE_MILLIS) break;
            if (message.isVisible())
                lines += countLines(tab, message, bounds.getWidth(), scale);
        }
        lines = Math.min(lines, max);
        return (int) bounds.getBottom() - lines * lineHeight;
    }

    private static int countLines(IngameChatTab tab, AdvancedChatMessage message, float chatWidth, double scale) {
        int prefixWidth = MULTI_LINE_INDENT;
        for (var element : Laby.labyAPI().chatProvider().prefixRegistry().getElements()) {
            ChatPrefix prefix = element.getValue();
            if (prefix.isVisible(tab, message))
                prefixWidth += prefix.getWidth(message, scale);
        }

        // The message caches its lines for this width, so it has to be the same as in the chat
        int width = MathHelper.ceil((chatWidth - prefixWidth - SCROLLBAR_WIDTH) / scale);
        int lines = 0;
        for (RenderableComponent line : message.getRenderableComponents(width))
            lines += line.getLines();
        return lines;
    }

    /** The chat of Minecraft, which is used if the advanced chat of LabyMod is turned off. */
    private static ChatAnchor findVanilla(float screenHeight) {
        MinecraftOptions options = Laby.labyAPI().minecraft().options();
        float scale = (float) options.getChatScale();
        int lines = Addon.getConnection().countVisibleChatLines();
        float bottom = Laby.labyAPI().minecraft().getVersion().startsWith("1.8") ? VANILLA_CHAT_BOTTOM_1_8 : VANILLA_CHAT_BOTTOM;
        return new ChatAnchor(VANILLA_CHAT_LEFT, screenHeight - bottom - lines * VANILLA_LINE_HEIGHT * scale, options.getChatWidth());
    }

    private static void collect(Widget widget, Class<?> type, List<Widget> output) {
        if (type.isInstance(widget)) {
            output.add(widget);
            return;
        }
        // The entries of a list do not have their content as a child
        if (widget instanceof WrappedWidget wrapped) {
            collect(wrapped.childWidget(), type, output);
            return;
        }
        for (Widget child : widget.getChildren())
            collect(child, type, output);
    }
}
