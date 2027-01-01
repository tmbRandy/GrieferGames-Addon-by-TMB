package tmb.randy.tmbgriefergames.core.activities.chat;

import net.labymod.api.client.gui.screen.Parent;
import net.labymod.api.client.gui.screen.activity.AutoActivity;
import net.labymod.api.client.gui.screen.activity.Link;
import net.labymod.api.client.gui.screen.activity.types.IngameOverlayActivity;
import net.labymod.api.client.gui.screen.NamedScreen;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.Conversation;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.OptimizedChat;

/** Shows the chat bar while playing. The heads can be clicked while the chat is open. */
@AutoActivity
@Link("chatbar.lss")
public class ChatBarOverlay extends IngameOverlayActivity {

    private final OptimizedChat chat;
    private ChatBarWidget bar;

    public ChatBarOverlay(OptimizedChat chat) {
        this.chat = chat;
    }

    @Override
    public void initialize(Parent parent) {
        super.initialize(parent);
        bar = new ChatBarWidget(chat, this::openConversation);
        document().addChild(bar);
    }

    @Override
    public void tick() {
        super.tick();
        if (bar != null && isVisible())
            bar.update();
    }

    // The conversation window has its own bar
    @Override
    public boolean isVisible() {
        return OptimizedChat.isEnabled() && !chat.conversations().isEmpty() && chat.opened() == null && Addon.isGG();
    }

    @Override
    public boolean isAcceptingInput() {
        return isVisible() && NamedScreen.CHAT_INPUT.isScreen(labyAPI.minecraft().minecraftWindow().currentScreen());
    }

    // Above the chat, which has 75
    @Override
    public int getPriority() {
        return 80;
    }

    private void openConversation(Conversation conversation) {
        labyAPI.minecraft().minecraftWindow().displayScreen(new ConversationActivity(chat, conversation));
    }
}
