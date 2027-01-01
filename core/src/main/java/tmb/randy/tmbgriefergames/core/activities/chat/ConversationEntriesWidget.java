package tmb.randy.tmbgriefergames.core.activities.chat;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.TextComponent;
import net.labymod.api.client.component.event.ClickEvent;
import net.labymod.api.client.component.format.TextDecoration;
import net.labymod.api.client.gui.lss.property.annotation.AutoWidget;
import net.labymod.api.client.gui.screen.Parent;
import net.labymod.api.client.gui.screen.widget.Widget;
import net.labymod.api.client.gui.screen.widget.widgets.ComponentWidget;
import net.labymod.api.client.gui.screen.widget.widgets.DivWidget;
import net.labymod.api.client.gui.screen.widget.widgets.input.ButtonWidget;
import net.labymod.api.client.gui.screen.widget.widgets.layout.list.HorizontalListWidget;
import net.labymod.api.client.gui.screen.widget.widgets.layout.list.VerticalListWidget;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.ChatEntry;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.ChatEntry.State;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.Conversation;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.OptimizedChat;

/** The bubbles of a conversation. */
@AutoWidget
public class ConversationEntriesWidget extends VerticalListWidget<Widget> {

    private static final Pattern URL = Pattern.compile("https?://\\S+");
    private static final long MAX_GAP_MILLIS = 60_000;

    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm");
    private final OptimizedChat chat;
    private final Conversation conversation;
    private int revision;

    ConversationEntriesWidget(OptimizedChat chat, Conversation conversation) {
        this.chat = chat;
        this.conversation = conversation;
        addId("entries");
    }

    @Override
    public void initialize(Parent parent) {
        super.initialize(parent);
        revision = chat.revision();

        // Messages of the same player in a row share a bubble
        List<ChatEntry> group = new ArrayList<>();
        for (ChatEntry entry : conversation.entries()) {
            if (!group.isEmpty() && !group.getLast().isFollowedBy(entry, MAX_GAP_MILLIS)) {
                addChild(createRow(group));
                group.clear();
            }
            group.add(entry);
        }
        if (!group.isEmpty())
            addChild(createRow(group));
    }

    /** Rebuilds the bubbles if a conversation changed. */
    void update() {
        if (revision != chat.revision())
            reInitialize();
    }

    private Widget createRow(List<ChatEntry> group) {
        ChatEntry entry = group.getLast();
        VerticalListWidget<Widget> bubble = new VerticalListWidget<>();
        bubble.addId("bubble");
        for (ChatEntry message : group)
            bubble.addChild(ComponentWidget.component(describe(message)).addId("text"));

        if (chat.isAnswerable(entry))
            bubble.addChild(createRequestButtons());

        bubble.addChild(ComponentWidget.text(describeState(entry)).addId("meta"));

        DivWidget row = new DivWidget();
        row.addId("entry");
        row.addId(entry.type().isIncoming() ? "other" : "self");
        switch (entry.type()) {
            case PAYMENT_IN, PAYMENT_OUT -> row.addId("payment");
            case TPA_IN, TPA_HERE_IN, TPA_OUT, TPA_ANSWER -> row.addId("teleport");
            default -> row.addId("message");
        }
        if (entry.state() == State.FAILED)
            row.addId("failed");
        row.addChild(bubble);
        return row;
    }

    private HorizontalListWidget createRequestButtons() {
        HorizontalListWidget buttons = new HorizontalListWidget();
        buttons.addId("request-buttons");
        buttons.addEntry(ButtonWidget.text(Addon.translate("optimizedChat.accept"), () -> chat.answerRequest(true)));
        buttons.addEntry(ButtonWidget.text(Addon.translate("optimizedChat.deny"), () -> chat.answerRequest(false)));
        return buttons;
    }

    private static Component describe(ChatEntry entry) {
        return switch (entry.type()) {
            case MESSAGE_IN, MESSAGE_OUT -> withLinks(entry.text());
            case PAYMENT_IN -> Component.text(Addon.translate("optimizedChat.paymentIn", entry.text()));
            case PAYMENT_OUT -> Component.text(Addon.translate("optimizedChat.paymentOut", entry.text()));
            case TPA_IN -> Component.text(Addon.translate("optimizedChat.tpaIn"));
            case TPA_HERE_IN -> Component.text(Addon.translate("optimizedChat.tpaHereIn"));
            case TPA_OUT -> Component.text(Addon.translate("optimizedChat.tpaOut"));
            case TPA_ANSWER -> Component.text(Addon.translate("optimizedChat.tpaAnswer", entry.text()));
        };
    }

    private String describeState(ChatEntry entry) {
        String time = timeFormat.format(new Date(entry.time()));
        return switch (entry.state()) {
            case SENT -> time;
            case FAILED -> Addon.translate("optimizedChat.failed");
            case SENDING -> entry.parts() == 1
                ? Addon.translate("optimizedChat.sending")
                : Addon.translate("optimizedChat.sendingParts", entry.confirmedParts(), entry.parts());
        };
    }

    private static Component withLinks(String text) {
        TextComponent output = Component.empty();
        Matcher matcher = URL.matcher(text);
        int end = 0;
        while (matcher.find()) {
            output.append(Component.text(text.substring(end, matcher.start())));
            output.append(Component.text(matcher.group())
                .decorate(TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.openUrl(matcher.group())));
            end = matcher.end();
        }
        return output.append(Component.text(text.substring(end)));
    }
}
