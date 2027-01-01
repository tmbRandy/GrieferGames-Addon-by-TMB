package tmb.randy.tmbgriefergames.core.activities.chat;

import java.util.List;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.gui.screen.widget.context.ContextMenu;
import net.labymod.api.client.gui.screen.widget.context.ContextMenuEntry;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.Const;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.Conversation;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.OptimizedChat;

/** The menu that opens with a right click on a head in the chat bar or on the title bar of the window. */
final class ConversationMenu {

    /** Part of the command, so they are not translated. */
    private static final List<String> REASONS = List.of(
        "Scammen",
        "Griefen",
        "Spam",
        "Beleidigung",
        "Rufschädigung",
        "Spieler Faken",
        "Clan Faken",
        "Fremdwerbung",
        "EGH",
        "Rassismus",
        "Sexismus"
    );

    private ConversationMenu() {}

    static void fill(ContextMenu menu, OptimizedChat chat, Conversation conversation) {
        menu.addEntry(ContextMenuEntry.builder()
            .text(translate("menu.delete"))
            .simpleClickHandler(entry -> chat.close(conversation))
            .build());
        menu.addEntry(command(chat, conversation, "menu.ignore", Const.Cmd.IGNORE));
        menu.addEntry(ContextMenuEntry.divider());
        menu.addEntry(command(chat, conversation, "menu.tpa", Const.Cmd.TPA));
        menu.addEntry(command(chat, conversation, "menu.tpaHere", Const.Cmd.TPAHERE));
        menu.addEntry(ContextMenuEntry.divider());
        menu.addEntry(reasons(chat, conversation, "menu.startKick", Const.Cmd.STARTKICK));
        menu.addEntry(reasons(chat, conversation, "menu.startJail", Const.Cmd.STARTJAIL));
    }

    private static ContextMenuEntry command(OptimizedChat chat, Conversation conversation, String key, String command) {
        return ContextMenuEntry.builder()
            .text(translate(key))
            .simpleClickHandler(entry -> chat.execute(conversation, command, null))
            .build();
    }

    private static ContextMenuEntry reasons(OptimizedChat chat, Conversation conversation, String key, String command) {
        return ContextMenuEntry.builder()
            .text(translate(key))
            .subMenu(() -> {
                ContextMenu menu = new ContextMenu();
                for (String reason : REASONS) {
                    menu.addEntry(ContextMenuEntry.builder()
                        .text(Component.text(reason))
                        .simpleClickHandler(entry -> chat.execute(conversation, command, reason))
                        .build());
                }
                return menu;
            })
            .build();
    }

    private static Component translate(String key) {
        return Component.text(Addon.translate("optimizedChat." + key));
    }
}
