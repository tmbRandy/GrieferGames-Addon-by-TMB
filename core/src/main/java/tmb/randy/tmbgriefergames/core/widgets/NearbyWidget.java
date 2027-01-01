package tmb.randy.tmbgriefergames.core.widgets;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.TextComponent;
import net.labymod.api.client.component.format.NamedTextColor;
import net.labymod.api.client.component.format.TextColor;
import net.labymod.api.client.component.serializer.plain.PlainTextComponentSerializer;
import net.labymod.api.client.entity.Entity;
import net.labymod.api.client.entity.Mob;
import net.labymod.api.client.entity.player.ClientPlayer;
import net.labymod.api.client.entity.player.Player;
import net.labymod.api.client.gui.hud.binding.category.HudWidgetCategory;
import net.labymod.api.client.gui.hud.hudwidget.text.TextHudWidget;
import net.labymod.api.client.gui.hud.hudwidget.text.TextHudWidgetConfig;
import net.labymod.api.client.gui.hud.hudwidget.text.TextLine;
import net.labymod.api.client.gui.icon.Icon;
import net.labymod.api.client.gui.screen.widget.widgets.input.SwitchWidget.SwitchSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.dropdown.DropdownWidget.DropdownSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.dropdown.DropdownWidget.DropdownEntryTranslationPrefix;
import net.labymod.api.client.network.NetworkPlayerInfo;
import net.labymod.api.client.resources.ResourceLocation;
import net.labymod.api.client.scoreboard.Scoreboard;
import net.labymod.api.client.scoreboard.ScoreboardTeam;
import net.labymod.api.configuration.loader.property.ConfigProperty;
import org.jetbrains.annotations.Nullable;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.enums.MobType;
import tmb.randy.tmbgriefergames.core.enums.NearbyNameColor;
import tmb.randy.tmbgriefergames.core.enums.NearbySorting;
import tmb.randy.tmbgriefergames.core.widgets.NearbyWidget.NearbyWidgetConfig;

public class NearbyWidget extends TextHudWidget<NearbyWidgetConfig> {
    private static final int UPDATE_INTERVAL_TICKS = 5;
    private static final double MAX_DISTANCE = 1000;
    private static final int FACE_SIZE = 8;

    private static final Pattern FORMATTING = Pattern.compile("§.");
    /** Stacked mobs carry their quantity in the name, e.g. "5x Cow". */
    private static final Pattern STACKED_MOB = Pattern.compile("(\\d{1,9})x\\s+(.+)");

    private TextLine line;
    private int ticks;

    public NearbyWidget(HudWidgetCategory category) {
        super("nearby", NearbyWidgetConfig.class);
        setIcon(Icon.texture(ResourceLocation.create(Addon.getNamespace(), "textures/widgets/nearby.png")));
        this.bindCategory(category);
    }

    @Override
    public void load(NearbyWidgetConfig config) {
        super.load(config);
        this.line = super.createLine(Addon.translate("nearby.nearby"), Component.text(Laby.labyAPI().getName()));
    }

    @Override
    public void onTick(boolean isEditorContext) {
        if(ticks++ % UPDATE_INTERVAL_TICKS == 0 && Addon.isGG())
            this.line.updateAndFlush(buildText());
    }

    @Override
    public boolean isVisibleInGame() {
        return Addon.isGG();
    }

    private Component buildText() {
        ClientPlayer self = Laby.labyAPI().minecraft().getClientPlayer();
        boolean showMobs = config.getShowMobs().get();
        List<Player> players = new ArrayList<>();
        Map<MobType, MobGroup> mobs = new EnumMap<>(MobType.class);

        // After teleports the world lists entities more than once, equal entities share their entity id
        for (Entity entity : new LinkedHashSet<>(Laby.labyAPI().minecraft().clientWorld().getEntities())) {
            double distanceSquared = entity.getDistanceSquared(self);
            if(distanceSquared > MAX_DISTANCE * MAX_DISTANCE)
                continue;

            if(entity instanceof Player player) {
                if(isRealPlayer(player) && !player.getUniqueId().equals(self.getUniqueId()))
                    players.add(player);
            } else if(showMobs && entity instanceof Mob mob) {
                countMob(mob, distanceSquared, mobs);
            }
        }

        List<Entry<MobType, MobGroup>> mobGroups = new ArrayList<>(mobs.entrySet());

        switch (config.getSorting().get()) {
            case ALPHABETICAL -> {
                players.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
                mobGroups.sort(Comparator.comparing(group -> group.getKey().displayName(), String.CASE_INSENSITIVE_ORDER));
            }
            case DISTANCE -> {
                players.sort(Comparator.comparingDouble(player -> player.getDistanceSquared(self)));
                mobGroups.sort(Comparator.comparingDouble(group -> group.getValue().nearestSquared));
            }
            case DEFAULT -> {}
        }

        TextComponent output = Component.empty();

        for (Player player : players)
            appendPlayer(output, player, (int) Math.sqrt(player.getDistanceSquared(self)));

        for (Entry<MobType, MobGroup> group : mobGroups) {
            MobType type = group.getKey();
            output.append(Component.newline());
            appendFace(output, type.face());
            output.append(Component.text(group.getValue().count + "x ", NamedTextColor.LIGHT_PURPLE))
                .append(Component.text(type.displayName(), NamedTextColor.GOLD));
        }

        return output;
    }

    private void appendPlayer(TextComponent output, Player player, int distance) {
        output.append(Component.newline());
        appendFace(output, Icon.head(player.skinTexture()));

        NearbyNameColor nameColor = config.getNameColor().get();
        TextColor color = nameColor == NearbyNameColor.DISTANCE ? distanceColor(distance) : null;

        if(nameColor == NearbyNameColor.PREFIX)
            output.append(nameInPrefixColors(player));
        else
            output.append(text(player.getName(), color));

        if(config.getShowDistance().get())
            output.append(text(" (" + distance + "m)", color));
    }

    private void appendFace(TextComponent output, Icon face) {
        if(config.getShowFaces().get())
            output.append(Component.icon(face, FACE_SIZE)).append(Component.text(" "));
    }

    /** Without a color the text gets the value color of the widget. */
    private static TextComponent text(String text, @Nullable TextColor color) {
        return color == null ? Component.text(text) : Component.text(text, color);
    }

    private static TextColor distanceColor(int distance) {
        if(distance <= 10) return NamedTextColor.RED;
        if(distance <= 25) return NamedTextColor.GOLD;
        if(distance <= 50) return NamedTextColor.YELLOW;
        return NamedTextColor.GREEN;
    }

    /**
     * The tab list shows "prefix ┃ name" with the name in the colors of the prefix, which can differ for every
     * character. If the name is missing there, e.g. for nicked players, the color of the rank is used.
     */
    private static Component nameInPrefixColors(Player player) {
        String name = player.getName();
        NetworkPlayerInfo info = player.getNetworkPlayerInfo();

        if(info != null && info.displayName() != null) {
            StringBuilder tabName = new StringBuilder();
            List<TextColor> colors = new ArrayList<>();
            collectColors(info.displayName(), null, tabName, colors);

            int start = tabName.lastIndexOf(name);
            if(start >= 0) {
                TextComponent output = Component.empty();
                int end = start + name.length();
                for (int from = start, to; from < end; from = to) {
                    to = from + 1;
                    while (to < end && Objects.equals(colors.get(to), colors.get(from)))
                        to++;
                    output.append(text(tabName.substring(from, to), colors.get(from)));
                }
                return output;
            }
        }

        Scoreboard scoreboard = Laby.labyAPI().minecraft().getScoreboard();
        ScoreboardTeam team = scoreboard == null ? null : scoreboard.teamByEntry(name);
        List<TextColor> colors = new ArrayList<>();
        if(team != null)
            collectColors(team.getPrefix(), null, new StringBuilder(), colors);

        return text(name, colors.isEmpty() ? null : colors.getFirst());
    }

    /** Appends the text of the component and, for each character of it, the color it is shown in. */
    private static void collectColors(Component component, @Nullable TextColor inherited, StringBuilder text, List<TextColor> colors) {
        TextColor color = component.color() == null ? inherited : component.color();

        if(component instanceof TextComponent textComponent) {
            text.append(textComponent.getText());
            while (colors.size() < text.length())
                colors.add(color);
        }

        for (Component child : component.getChildren())
            collectColors(child, color, text, colors);
    }

    private static boolean isRealPlayer(Player player) {
        String name = player.getName();
        if((name.startsWith("§") && !name.contains("Zauberer")) || name.contains(" "))
            return false;

        return !isNpc(player);
    }

    /** GrieferGames names its NPCs after the first 16 hex digits of their own UUID. */
    private static boolean isNpc(Player player) {
        return player.getUniqueId().toString().replace("-", "").substring(0, 16).equals(player.getName());
    }

    private static void countMob(Mob mob, double distanceSquared, Map<MobType, MobGroup> mobs) {
        String name = PlainTextComponentSerializer.plainText().serialize(mob.nameComponent());
        name = FORMATTING.matcher(name).replaceAll("").trim();
        int quantity = 1;

        Matcher stacked = STACKED_MOB.matcher(name);
        if(stacked.matches()) {
            quantity = Integer.parseInt(stacked.group(1));
            name = stacked.group(2);
        }

        MobType type = MobType.of(mob, name);
        if(type == null)
            return;

        MobGroup group = mobs.computeIfAbsent(type, key -> new MobGroup());
        group.count += quantity;
        group.nearestSquared = Math.min(group.nearestSquared, distanceSquared);
    }

    private static class MobGroup {
        private int count;
        private double nearestSquared = Double.MAX_VALUE;
    }

    public static class NearbyWidgetConfig extends TextHudWidgetConfig {

        @SwitchSetting
        private final ConfigProperty<Boolean> showMobs = new ConfigProperty<>(true);

        @DropdownEntryTranslationPrefix("tmbgriefergames.hudWidget.nearby.sorting.entries")
        @DropdownSetting
        private final ConfigProperty<NearbySorting> sorting = ConfigProperty.createEnum(NearbySorting.DEFAULT);

        @SwitchSetting
        private final ConfigProperty<Boolean> showDistance = new ConfigProperty<>(true);

        @SwitchSetting
        private final ConfigProperty<Boolean> showFaces = new ConfigProperty<>(false);

        @DropdownEntryTranslationPrefix("tmbgriefergames.hudWidget.nearby.nameColor.entries")
        @DropdownSetting
        private final ConfigProperty<NearbyNameColor> nameColor = ConfigProperty.createEnum(NearbyNameColor.DEFAULT);

        public ConfigProperty<Boolean> getShowMobs() {return showMobs;}
        public ConfigProperty<NearbySorting> getSorting() {return sorting;}
        public ConfigProperty<Boolean> getShowDistance() {return showDistance;}
        public ConfigProperty<Boolean> getShowFaces() {return showFaces;}
        public ConfigProperty<NearbyNameColor> getNameColor() {return nameColor;}

    }
}
