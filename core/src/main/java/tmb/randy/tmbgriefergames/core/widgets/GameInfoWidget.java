package tmb.randy.tmbgriefergames.core.widgets;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.gui.hud.binding.category.HudWidgetCategory;
import net.labymod.api.client.gui.hud.hudwidget.text.Formatting;
import net.labymod.api.client.gui.hud.hudwidget.text.TextHudWidget;
import net.labymod.api.client.gui.hud.hudwidget.text.TextHudWidgetConfig;
import net.labymod.api.client.gui.hud.hudwidget.text.TextLine;
import net.labymod.api.client.gui.hud.hudwidget.text.TextLine.State;
import net.labymod.api.client.gui.icon.Icon;
import net.labymod.api.client.gui.screen.widget.widgets.input.SwitchWidget.SwitchSetting;
import net.labymod.api.client.resources.ResourceLocation;
import net.labymod.api.configuration.loader.property.ConfigProperty;
import net.labymod.api.event.Phase;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.chat.ChatReceiveEvent;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.labymod.api.event.client.network.server.NetworkPayloadEvent;
import net.labymod.api.event.client.network.server.NetworkPayloadEvent.Side;
import net.labymod.api.event.client.network.server.ServerDisconnectEvent;
import net.labymod.api.event.client.network.server.SubServerSwitchEvent;
import net.labymod.api.event.client.render.overlay.IngameOverlayElementRenderEvent;
import net.labymod.api.event.client.render.overlay.IngameOverlayElementRenderEvent.OverlayElementType;
import net.labymod.api.util.Color;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.Const;
import tmb.randy.tmbgriefergames.core.enums.SideboardField;
import tmb.randy.tmbgriefergames.core.helper.Sideboard;
import tmb.randy.tmbgriefergames.api.events.CbChangedEvent;
import tmb.randy.tmbgriefergames.api.events.MoneyBalanceChangedEvent;
import tmb.randy.tmbgriefergames.core.widgets.GameInfoWidget.GameInfoWidgetConfig;

public class GameInfoWidget extends TextHudWidget<GameInfoWidgetConfig> {

    private final Icon widgetIcon = Icon.texture(ResourceLocation.create(Addon.getNamespace(), "textures/widgets/gameinfo.png"));
    private final Icon itemRemoverIcon = Icon.texture(ResourceLocation.create(Addon.getNamespace(), "textures/widgets/scoreboard/itemremover.png"));
    private final Icon mobRemoverIcon = Icon.texture(ResourceLocation.create(Addon.getNamespace(), "textures/widgets/scoreboard/mobremover.png"));

    private static final Pattern TIME_PATTERN = Pattern.compile("\\[MobRemover\\] Achtung! In (\\d+) Minute(n)? werden alle Tiere gel\\u00f6scht.");
    private static final Pattern REMOVED_PATTERN = Pattern.compile("\\[MobRemover\\] Es wurden .* Tiere entfernt.");

    private final Map<SideboardField, TextLine> sideboardLines = new EnumMap<>(SideboardField.class);
    private TextLine itemRemoverLine;
    private TextLine mobRemoverLine;
    private static String lastMoney = null;

    private static Instant itemRemover = null;
    private static Instant mobRemover = null;

    private boolean waitingForCrystalMessage = false;

    private static int crystals = -1;

    public GameInfoWidget(HudWidgetCategory category) {
        super("gameinfo", GameInfoWidgetConfig.class);
        setIcon(widgetIcon);
        this.bindCategory(category);
    }

    public void load(GameInfoWidgetConfig config) {
        super.load(config);

        sideboardLines.clear();
        for (SideboardField field : SideboardField.values()) {
            Icon icon = Icon.texture(ResourceLocation.create(Addon.getNamespace(), "textures/widgets/scoreboard/" + field.getIcon() + ".png"));
            sideboardLines.put(field, createLine(Component.icon(icon), "-", TextLine::new));
            config.isShown(field).addChangeListener(this::update);
        }
        itemRemoverLine = createLine(Component.icon(itemRemoverIcon), 0, TextLine::new);
        mobRemoverLine = createLine(Component.icon(mobRemoverIcon), 0, TextLine::new);
        update();

        //Avoid tinting the icons and rendering brackets around them
        this.config.useGlobal().set(false);
        this.config.labelColor().set(Color.WHITE);
        this.config.formatting().set(Formatting.NONE);
    }

    private void update() {
        for (Map.Entry<SideboardField, TextLine> entry : sideboardLines.entrySet()) {
            SideboardField field = entry.getKey();
            TextLine line = entry.getValue();
            String value = Sideboard.get(field);

            showIfPresent(line, value);
            if (!config.isShown(field).get()) line.setState(State.DISABLED);
        }

        showIfPresent(itemRemoverLine, getTimeString(itemRemover));
        showIfPresent(mobRemoverLine, getTimeString(mobRemover));
    }

    /** Lines without a value are only visible in the widget editor. */
    private static void showIfPresent(TextLine line, String value) {
        line.setState(value == null ? State.HIDDEN : State.VISIBLE);
        line.updateAndFlush(value == null ? "-" : value);
    }


    @Subscribe
    public void tickEvent(GameTickEvent event) {
        if(event.phase() == Phase.POST && Addon.isGG()) {
            checkMoneyBalance();
            update();
        }
    }

    private void checkMoneyBalance() {
        String money = Sideboard.get(SideboardField.MONEY);
        if(money == null || money.equals(lastMoney)) return;

        try {
            double newBalance = moneyStringToDouble(money);
            if(lastMoney != null)
                Laby.fireEvent(new MoneyBalanceChangedEvent(moneyStringToDouble(lastMoney), newBalance));
        } catch (NumberFormatException e) {
            return;
        }

        lastMoney = money;
    }

    @Subscribe
    public void onScoreboardRender(IngameOverlayElementRenderEvent event) {
        if (Addon.isGG() && isEnabled() && event.elementType() == OverlayElementType.SCOREBOARD && isVisibleInGame() && event.phase() == Phase.PRE) {
            event.setCancelled(true);
        }
    }

    @Subscribe
    public void chatReceiveEvent(ChatReceiveEvent event) {
        String message = event.chatMessage().getPlainText();
        if(waitingForCrystalMessage) {
            if(message.equals(Const.Chat.CASEOPENING_KRISTALLE)) {
                event.setCancelled(true);
            } else {
                Pattern pattern = java.util.regex.Pattern.compile("Du hast (\\d+) Kristalle");
                Matcher matcher = pattern.matcher(message);

                if (matcher.find()) {
                    crystals = Integer.parseInt(matcher.group(1));
                    waitingForCrystalMessage = false;
                    event.setCancelled(true);
                }
            }
        }
    }

    @Subscribe
    public void serverSwitchEvent(SubServerSwitchEvent event) {
        // The balance differs between servers, so do not compare it across a switch
        lastMoney = null;
    }

    @Subscribe
    public void serverDisconnectEvent(ServerDisconnectEvent event) {
        crystals = -1;
        lastMoney = null;
        waitingForCrystalMessage = false;
    }

    @Subscribe
    public void cbChangedEvent(CbChangedEvent event) {

    }

    @Subscribe
    public void networkPayloadEvent(NetworkPayloadEvent event) {
        if (!Addon.isGG())
            return;

        if (event.side() == Side.RECEIVE) {
            byte[] packetBuffer = event.getPayload().clone();
            String payloadString = new String(packetBuffer, StandardCharsets.UTF_8);

            if (payloadString.contains("countdown_create")) {
                int itemRemoverSec = extractItemRemoverValue(payloadString);
                // Servers without an item remover, e.g. the lobby, send 0
                itemRemover = itemRemoverSec > 0 ? Instant.now().plus(Duration.ofSeconds(itemRemoverSec)) : null;
            }
        }
    }

    @Override
    public boolean isVisibleInGame() {
        return Addon.isGG();
    }

    private int extractItemRemoverValue(String input) {
        String pattern = "until\":(\\d+)";

        Pattern regex = Pattern.compile(pattern);
        Matcher matcher = regex.matcher(input);

        if (matcher.find()) {
            String untilValueStr = matcher.group(1);
            return Integer.parseInt(untilValueStr);
        }

        return -1;
    }


    @Subscribe
    public void onMessageReceiveEvent(ChatReceiveEvent event) {
        if (!Addon.isGG())
            return;

        String message = event.chatMessage().getPlainText();
        Instant now = Instant.now();

        Matcher timeMatcher = TIME_PATTERN.matcher(message);
        if (timeMatcher.matches()) {
            int minutes = Integer.parseInt(timeMatcher.group(1));
            mobRemover = now.plus(Duration.ofMinutes(minutes));
        } else if (REMOVED_PATTERN.matcher(message).matches()) {
            mobRemover = now.plus(Duration.ofMinutes(15));
        }
    }

    /** The remaining time or null if it is unknown. */
    private static String getTimeString(Instant remover) {
        if (remover == null) return null;

        long remainingMs = Duration.between(Instant.now(), remover).toMillis();
        if (remainingMs <= 0) {
            return "0:00";
        }

        long totalSeconds = remainingMs / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;

        return String.format("%d:%02d", minutes, seconds);
    }

    @Subscribe
    void cbChanged(CbChangedEvent event) {
        if(Addon.isGG())
            mobRemover = null;
    }

    public static class GameInfoWidgetConfig extends TextHudWidgetConfig {

        @SwitchSetting
        private final ConfigProperty<Boolean> showMoney = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showBank = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showServer = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showOnline = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showPlaytime = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showCrystals = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showOrbs = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showPrestigeTokens = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showSwapTokens = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showAdventurerCoins = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showBlockOfTheDay = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showPlot = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showNearestPlayer = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showName = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showReply = new ConfigProperty<>(true);

        public ConfigProperty<Boolean> isShown(SideboardField field) {
            return switch (field) {
                case MONEY -> showMoney;
                case BANK -> showBank;
                case SERVER -> showServer;
                case ONLINE -> showOnline;
                case PLAYTIME -> showPlaytime;
                case CRYSTALS -> showCrystals;
                case ORBS -> showOrbs;
                case PRESTIGE_TOKENS -> showPrestigeTokens;
                case SWAP_TOKENS -> showSwapTokens;
                case ADVENTURER_COINS -> showAdventurerCoins;
                case BLOCK_OF_THE_DAY -> showBlockOfTheDay;
                case PLOT -> showPlot;
                case NEAREST_PLAYER -> showNearestPlayer;
                case NAME -> showName;
                case REPLY -> showReply;
            };
        }
    }

    public double moneyStringToDouble(String input) {
        input = input.replace("$", "");
        input = input.replace(".", "");
        input = input.replace(",", ".");

        return Double.parseDouble(input);
    }

}
