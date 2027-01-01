package tmb.randy.tmbgriefergames.core.functions.chat;

import java.util.ArrayList;
import java.util.List;
import net.labymod.api.Laby;
import net.labymod.api.client.chat.filter.ChatFilter;
import net.labymod.api.configuration.labymod.chat.ChatTab;
import net.labymod.api.configuration.labymod.chat.ChatWindow;
import net.labymod.api.configuration.labymod.chat.config.RootChatTabConfig;
import net.labymod.api.configuration.labymod.chat.config.RootChatTabConfig.Type;
import net.labymod.api.event.client.chat.ChatMessageSendEvent;
import net.labymod.api.event.client.chat.ChatReceiveEvent;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.api.enums.CBs;
import tmb.randy.tmbgriefergames.core.enums.Functions;
import tmb.randy.tmbgriefergames.api.events.CbChangedEvent;
import tmb.randy.tmbgriefergames.core.functions.Function;

public class MsgTabs extends Function {

    private static final String TAB_PREFIX = "➥ ";

    private enum TabFilter {
        OUTGOING_MSG("outgoing /msg", false, "[mir -> %s]"),
        INCOMING_MSG("incoming /msg", true, "[%s -> mir]"),
        INCOMING_PAYMENT("incoming payment", true, "%s hat dir $"),
        OUTGOING_PAYMENT("outgoing payment", false, "Du hast %s $"),
        INCOMING_TPA("incoming TPA", true, "%s möchte sich zu dir teleportieren."),
        OUTGOING_TPA("outgoing TPA", false, "Anfrage gesendet an %s");

        private final String filterName;
        private final boolean playSound;
        private final String tag;

        TabFilter(String filterName, boolean playSound, String tag) {
            this.filterName = filterName;
            this.playSound = playSound;
            this.tag = tag;
        }

        private String tagFor(ChatPartner partner) {
            return tag.replace("%s", partner.display());
        }
    }

    private static String currentChatPartner = null;
    private static boolean clearedMsgTabs = false;

    public MsgTabs() {
        super(Functions.MSGTABS.name());
    }

    @Override
    public void chatReceiveEvent(ChatReceiveEvent event) {
        if(!Addon.settings().getChatConfig().getMsgTabMode().get()) return;

        String message = event.chatMessage().getPlainText();
        ChatPartner partner = ChatPartner.fromPrivateMessage(message);
        currentChatPartner = partner != null ? partner.name() : null;

        if(partner == null) {
            // Payments and teleport requests only show up in tabs that already exist
            ChatPartner transactionPartner = ChatPartner.fromTransaction(message);
            ChatTab tab = transactionPartner != null ? getTabForPartner(transactionPartner) : null;
            if(tab != null)
                updateFilters(tab, transactionPartner);
            return;
        }

        ChatTab tab = getTabForPartner(partner);
        if(tab != null)
            updateFilters(tab, partner);
        else
            createTabForPartner(partner);

        if(Addon.isChatGuiClosed() && message.startsWith("[mir -> ")) {
            reloadChat();
            Addon.openChat();
        }
    }

    @Override
    public void chatMessageSendEvent(ChatMessageSendEvent event) {
        if(!Addon.settings().getChatConfig().getMsgTabMode().get() || event.getMessage() == null || event.getMessage().startsWith("/msg") || event.getMessage().startsWith("7msg") || event.getMessage().startsWith("(msg"))
            return;

        ChatWindow mainWindow = getChatWindow();
        if(mainWindow != null) {
            if(mainWindow.getActiveTab().getName().startsWith(TAB_PREFIX)) {
                String currentReciever = mainWindow.getActiveTab().getName().replace(TAB_PREFIX, "");
                if(currentReciever.length() >= 3) {
                    String[] messageSplit = event.getMessage().split(" ");
                    if(messageSplit[0].startsWith("/") && !messageSplit[0].equalsIgnoreCase("/msg") && !messageSplit[0].equalsIgnoreCase("7msg") && !messageSplit[0].equalsIgnoreCase("(msg")
                        && !messageSplit[0].equalsIgnoreCase("/r") && !messageSplit[0].equalsIgnoreCase("7r") && !messageSplit[0].equalsIgnoreCase("(r")) {
                        return;
                    }
                    if(messageSplit[0].equalsIgnoreCase("/r") || messageSplit[0].equalsIgnoreCase("7r") || messageSplit[0].equalsIgnoreCase("(r")) {
                        int firstSpaceIndex = event.getMessage().indexOf(" ");
                        if (firstSpaceIndex != -1) {
                            if(currentReciever.equals(currentChatPartner)) {
                                event.changeMessage("/r " + event.getMessage().substring(firstSpaceIndex + 1));
                            } else {
                                event.changeMessage(mainWindow.getActiveTab().getName().replace("➥", "/msg") + " " + event.getMessage().substring(firstSpaceIndex + 1));
                            }
                        }
                    } else if(!(messageSplit[0].equalsIgnoreCase("/msg") || messageSplit[0].equalsIgnoreCase("7msg") || messageSplit[0].equalsIgnoreCase("(msg"))) {
                        if(currentReciever.equals(currentChatPartner)) {
                            event.changeMessage("/r " + event.getMessage());
                        } else {
                            event.changeMessage(mainWindow.getActiveTab().getName().replace("➥", "/msg") + " " + event.getMessage());
                        }
                    }
                }
            }
        }
    }

    @Override
    public void cbChangedEvent(CbChangedEvent event) {
        //Clear all /msg tabs on first start as they are empty
        if(Addon.isGG() && !clearedMsgTabs && event.CB() == CBs.PORTAL && Addon.settings().getChatConfig().getMsgTabMode().get()) {
            clearedMsgTabs = true;
            clearAllMsgTabs();
        }
    }

    private ChatTab createTabForPartner(ChatPartner partner) {
        ChatWindow mainWindow = getChatWindow();
        if(mainWindow == null) return null;

        RootChatTabConfig tabConfig = new RootChatTabConfig(Type.CUSTOM, TAB_PREFIX + partner.name());
        ChatTab tab = mainWindow.initializeTab(tabConfig);

        for (TabFilter tabFilter : TabFilter.values()) {
            ChatFilter filter = new ChatFilter();
            filter.name().set(tabFilter.filterName);
            filter.shouldPlaySound().set(tabFilter.playSound);
            filter.caseSensitive().set(true);
            filter.getIncludedTags().add(tabFilter.tagFor(partner));
            tab.config().filters().get().add(filter);
        }

        return tab;
    }

    // Rank and suffix can change while the tab is open, so add the current spelling to its filters
    private void updateFilters(ChatTab tab, ChatPartner partner) {
        for (ChatFilter filter : tab.config().filters().get()) {
            for (TabFilter tabFilter : TabFilter.values()) {
                if(!tabFilter.filterName.equals(filter.name().get())) continue;

                String tag = tabFilter.tagFor(partner);
                if(filter.getIncludedTags().getTags().stream().noneMatch(t -> tag.equals(t.getContent())))
                    filter.getIncludedTags().add(tag);
            }
        }
    }

    private ChatTab getTabForPartner(ChatPartner partner) {
        ChatWindow mainWindow = getChatWindow();
        if(mainWindow != null) {
            for (ChatTab tab : mainWindow.getTabs()) {
                if(tab.getName().equals(TAB_PREFIX + partner.name()))
                    return tab;
            }
        }

        return null;
    }

    private void clearAllMsgTabs() {
        ChatWindow mainWindow = getChatWindow();
        if(mainWindow != null) {
            List<ChatTab> tabsToRemove = new ArrayList<>();
            for (ChatTab tab : mainWindow.getTabs()) {
                if(tab.getName().startsWith(TAB_PREFIX)) {
                    tabsToRemove.add(tab);
                }
            }

            for (ChatTab tab : tabsToRemove) {
                mainWindow.deleteTab(tab);
            }
        }
    }



    private ChatWindow getChatWindow() {
        if(Addon.settings().getChatConfig().getMsgTabMode().get()) {
            for (ChatWindow window : Laby.references().advancedChatController().getWindows()) {
                if (window.isMainWindow()) {
                    return window;
                }
            }
        }
        return null;
    }

    private void reloadChat() {
        Laby.references().chatAccessor().reload();
    }
}
