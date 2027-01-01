package tmb.randy.tmbgriefergames.core.widgets;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.TextComponent;
import net.labymod.api.client.component.format.NamedTextColor;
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
import net.labymod.api.client.resources.ResourceLocation;
import net.labymod.api.configuration.loader.property.ConfigProperty;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.enums.MobType;
import tmb.randy.tmbgriefergames.core.widgets.NearbyWidget.NearbyWidgetConfig;

public class NearbyWidget extends TextHudWidget<NearbyWidgetConfig> {
    private static final int UPDATE_INTERVAL_TICKS = 5;
    private static final double MAX_DISTANCE = 1000;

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
        Map<MobType, Integer> mobs = new EnumMap<>(MobType.class);

        // After teleports the world lists entities more than once, equal entities share their entity id
        for (Entity entity : new LinkedHashSet<>(Laby.labyAPI().minecraft().clientWorld().getEntities())) {
            if(entity.getDistanceSquared(self) > MAX_DISTANCE * MAX_DISTANCE)
                continue;

            if(entity instanceof Player player) {
                if(isRealPlayer(player) && !player.getUniqueId().equals(self.getUniqueId()))
                    players.add(player);
            } else if(showMobs && entity instanceof Mob mob) {
                countMob(mob, mobs);
            }
        }

        TextComponent output = Component.empty();

        for (Player player : players) {
            int distance = (int) Math.sqrt(player.getDistanceSquared(self));
            output.append(Component.newline())
                .append(Component.text(player.getName() + " (" + distance + "m)"));
        }

        mobs.forEach((type, count) -> output
            .append(Component.newline())
            .append(Component.text(count + "x ", NamedTextColor.LIGHT_PURPLE))
            .append(Component.text(type.displayName(), NamedTextColor.GOLD)));

        return output;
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

    private static void countMob(Mob mob, Map<MobType, Integer> mobs) {
        String name = PlainTextComponentSerializer.plainText().serialize(mob.nameComponent());
        name = FORMATTING.matcher(name).replaceAll("").trim();
        int quantity = 1;

        Matcher stacked = STACKED_MOB.matcher(name);
        if(stacked.matches()) {
            quantity = Integer.parseInt(stacked.group(1));
            name = stacked.group(2);
        }

        MobType type = MobType.of(mob, name);
        if(type != null)
            mobs.merge(type, quantity, Integer::sum);
    }

    public static class NearbyWidgetConfig extends TextHudWidgetConfig {

        @SwitchSetting
        private final ConfigProperty<Boolean> showMobs = new ConfigProperty<>(true);

        public ConfigProperty<Boolean> getShowMobs() {return showMobs;}

    }
}
