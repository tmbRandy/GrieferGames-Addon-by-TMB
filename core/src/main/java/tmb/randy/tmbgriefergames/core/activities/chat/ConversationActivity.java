package tmb.randy.tmbgriefergames.core.activities.chat;

import net.labymod.api.client.component.Component;
import net.labymod.api.client.gui.icon.catalog.IconsCommon;
import net.labymod.api.client.gui.icon.catalog.IconsLabyConnect;
import net.labymod.api.client.gui.mouse.MutableMouse;
import net.labymod.api.client.gui.screen.Parent;
import net.labymod.api.client.gui.screen.ScreenContext;
import net.labymod.api.client.gui.screen.activity.AutoActivity;
import net.labymod.api.client.gui.screen.activity.Link;
import net.labymod.api.client.gui.screen.activity.Links;
import net.labymod.api.client.gui.screen.activity.types.SimpleActivity;
import net.labymod.api.client.gui.screen.key.MouseButton;
import net.labymod.api.client.gui.screen.widget.attributes.bounds.Bounds;
import net.labymod.api.client.gui.screen.widget.attributes.bounds.BoundsType;
import net.labymod.api.client.gui.screen.widget.widgets.ComponentWidget;
import net.labymod.api.client.gui.screen.widget.widgets.input.ButtonWidget;
import net.labymod.api.client.gui.screen.widget.widgets.input.TextFieldWidget;
import net.labymod.api.client.gui.screen.widget.widgets.layout.FlexibleContentWidget;
import net.labymod.api.client.gui.screen.widget.widgets.layout.ScrollWidget;
import net.labymod.api.client.gui.screen.widget.widgets.renderer.IconWidget;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.Conversation;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.OptimizedChat;

/** The window with the bubbles of one conversation and the other ones as tabs below. It can be moved by its header. */
@AutoActivity
@Links({@Link("chatbar.lss"), @Link("conversation.lss")})
public class ConversationActivity extends SimpleActivity {

    private static final float MAX_WIDTH = 270;
    private static final float MAX_HEIGHT = 240;
    private static final float MARGIN = 10;
    private static final int MAX_VISIBLE_LINES = 5;
    /** The tabs start behind the round corner of the window. */
    private static final float TABS_INSET = 6;

    /** Space for the chat input and the hotbar below the window. */
    private static final float BOTTOM = 40;

    /** Where the user moved the window. Until then, it stands next to the chat. */
    private static boolean moved;
    private static float movedX;
    private static float movedY;

    private final OptimizedChat chat;
    private Conversation conversation;

    private ChatBarWidget bar;
    private ChatAnchor barAnchor;
    private int barHeight;
    private FlexibleContentWidget window;
    private FlexibleContentWidget header;
    private FlexibleContentWidget footer;
    private ConversationEntriesWidget entries;
    private TextFieldWidget input;
    private int inputHeight;

    private boolean dragging;
    private double dragX;
    private double dragY;

    public ConversationActivity(OptimizedChat chat, Conversation conversation) {
        this.chat = chat;
        this.conversation = conversation;
    }

    @Override
    public void initialize(Parent parent) {
        super.initialize(parent);

        window = new FlexibleContentWidget();
        window.addId("window");
        window.addContent(createHeader());

        entries = new ConversationEntriesWidget(chat, conversation);
        ScrollWidget scroll = new ScrollWidget(entries);
        scroll.addId("scroll");
        window.addFlexibleContent(scroll);
        window.addContent(createFooter());

        document().addChild(window);
        updatePosition();

        bar = new ChatBarWidget(chat, this::show, () -> barAnchor);
        document().addChild(bar);
    }

    private FlexibleContentWidget createHeader() {
        header = new FlexibleContentWidget();
        header.addId("header");
        header.createContextMenuLazy(menu -> ConversationMenu.fill(menu, chat, conversation));

        IconWidget face = new IconWidget(conversation.head());
        face.addId("header-face");
        header.addContent(face);

        header.addFlexibleContent(ComponentWidget.text(conversation.display()).addId("header-name"));

        ButtonWidget closeChat = ButtonWidget.icon(IconsCommon.TRASH, this::closeConversation);
        closeChat.addId("header-button");
        closeChat.setHoverComponent(Component.translatable("tmbgriefergames.optimizedChat.closeChat"));
        header.addContent(closeChat);

        ButtonWidget closeWindow = ButtonWidget.icon(IconsCommon.CLOSE_SMALL, this::displayPreviousScreen);
        closeWindow.addId("header-button");
        closeWindow.setHoverComponent(Component.translatable("tmbgriefergames.optimizedChat.closeWindow"));
        header.addContent(closeWindow);
        return header;
    }

    private FlexibleContentWidget createFooter() {
        footer = new FlexibleContentWidget();
        footer.addId("footer");

        input = new TextFieldWidget();
        input.addId("input");
        input.multiline(MAX_VISIBLE_LINES);
        input.maximalLength(Integer.MAX_VALUE);
        input.placeholder(Component.translatable("tmbgriefergames.optimizedChat.placeholder"));
        input.setText(conversation.draft());
        input.setCursorAtEnd();
        input.updateListener(conversation::setDraft);
        input.submitHandler(text -> submit());
        input.setFocused(true);
        footer.addFlexibleContent(input);

        ButtonWidget send = ButtonWidget.icon(IconsLabyConnect.SEND, this::submit);
        send.addId("send-button");
        footer.addContent(send);
        updateInputHeight();
        return footer;
    }

    @Override
    public void onOpenScreen() {
        super.onOpenScreen();
        chat.setOpened(conversation);
    }

    @Override
    public void onCloseScreen() {
        super.onCloseScreen();
        chat.setOpened(null);
    }

    @Override
    public void tick() {
        super.tick();
        if (bar == null) return;
        // Closed with the menu of its head
        if (!chat.conversations().contains(conversation)) {
            displayPreviousScreen();
            return;
        }
        // Another row of tabs needs more space below the window
        if (barHeight != ChatBarWidget.height(chat, barAnchor.width()))
            updatePosition();
        bar.update();
        entries.update();
    }

    @Override
    public void render(ScreenContext context) {
        if (input != null)
            updateInputHeight();
        super.render(context);
    }

    /** The field grows with its lines, but the row around it needs to know its height. */
    private void updateInputHeight() {
        int height = (int) Math.ceil(input.getContentHeight(BoundsType.OUTER));
        if (height == inputHeight && footer.getVariable("--input-height") != null) return;

        inputHeight = height;
        footer.setVariable("--input-height", height);
        if (footer.isInitialized()) {
            footer.updateBounds();
            document().updateBounds();
        }
    }

    private void submit() {
        chat.send(conversation, input.getText());
        input.setText("");
        conversation.setDraft("");
        input.setFocused(true);
    }

    private void show(Conversation conversation) {
        if (this.conversation == conversation) return;
        this.conversation = conversation;
        chat.setOpened(conversation);
        reload();
    }

    private void closeConversation() {
        chat.close(conversation);
        displayPreviousScreen();
    }

    /** Always back to the game, not to the chat input the window was opened from. */
    @Override
    public boolean displayPreviousScreen() {
        labyAPI.minecraft().minecraftWindow().displayScreenRaw(null);
        return true;
    }

    @Override
    public boolean shouldRenderBackground() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseClicked(MutableMouse mouse, MouseButton button) {
        boolean handled = super.mouseClicked(mouse, button);
        input.setFocused(true);

        if (!handled && button == MouseButton.LEFT && header.isHovered()) {
            dragging = true;
            dragX = mouse.getX() - window.bounds().getLeft();
            dragY = mouse.getY() - window.bounds().getTop();
            return true;
        }
        return handled;
    }

    @Override
    public boolean mouseDragged(MutableMouse mouse, MouseButton button, double deltaX, double deltaY) {
        if (!dragging)
            return super.mouseDragged(mouse, button, deltaX, deltaY);

        moved = true;
        movedX = (float) (mouse.getX() - dragX);
        movedY = (float) (mouse.getY() - dragY);
        updatePosition();
        bar.update();
        return true;
    }

    @Override
    public boolean mouseReleased(MutableMouse mouse, MouseButton button) {
        dragging = false;
        return super.mouseReleased(mouse, button);
    }

    private void updatePosition() {
        Bounds screen = bounds();
        float width = Math.min(MAX_WIDTH, screen.getWidth() - 2 * MARGIN);
        float barWidth = width - 2 * TABS_INSET;
        barHeight = ChatBarWidget.height(chat, barWidth);
        float height = Math.min(MAX_HEIGHT, screen.getHeight() - barHeight - 2 * MARGIN);

        float left = movedX;
        float top = movedY;
        if (!moved) {
            ChatAnchor anchor = ChatAnchor.find(screen.getHeight());
            left = anchor.left() + anchor.width() + MARGIN;
            top = screen.getHeight() - BOTTOM - height;
        }

        window.setVariable("--window-width", width);
        window.setVariable("--window-height", height);
        left = Math.max(MARGIN, Math.min(left, screen.getWidth() - width - MARGIN));
        top = Math.max(MARGIN, Math.min(top, screen.getHeight() - height - barHeight - MARGIN));
        window.setVariable("--window-left", left);
        window.setVariable("--window-top", top);
        barAnchor = new ChatAnchor(left + TABS_INSET, top + height, barWidth);
    }
}
