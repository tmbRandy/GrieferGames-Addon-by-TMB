package tmb.randy.tmbgriefergames.core.helper;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.labymod.api.Laby;
import net.labymod.api.client.component.serializer.plain.PlainTextComponentSerializer;
import net.labymod.api.client.scoreboard.Scoreboard;
import net.labymod.api.client.scoreboard.ScoreboardTeam;
import net.labymod.api.event.Phase;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.chat.ChatReceiveEvent;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.labymod.api.event.client.network.server.NetworkPayloadEvent;
import net.labymod.api.event.client.network.server.NetworkPayloadEvent.Side;
import net.labymod.api.event.client.network.server.ServerDisconnectEvent;
import net.labymod.api.event.client.network.server.SubServerSwitchEvent;
import net.labymod.api.event.client.scoreboard.ScoreboardTeamEntryAddEvent;
import net.labymod.api.event.client.scoreboard.ScoreboardTeamUpdateEvent;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.enums.SideboardField;

/**
 * Remembers the infos of the GrieferGames sideboard. Each row rotates through several infos (see /sideboard),
 * so a value is kept until the sideboard shows a newer one. Money, bank and orbs also change in between:
 * the server sends the new balances directly, orbs are only announced in the chat.
 */
public class Sideboard {
    private static final String TITLE_SUFFIX = "_title";
    private static final String VALUE_SUFFIX = "_value";
    // Heading and value arrive in separate packets, so only read them once they stopped changing.
    private static final int SETTLE_TICKS = 2;
    private static final Pattern CITYBUILD_PATTERN = Pattern.compile("GrieferGames Citybuild (\\d+)");
    private static final Pattern ORBS_EARNED_PATTERN = Pattern.compile("^\\[Orbs] Du hast erfolgreich .+ für ([\\d.,]+) Orbs verkauft\\.$");
    private static final Pattern ORBS_SPENT_PATTERN = Pattern.compile("^\\[GrieferGames] Du hast erfolgreich das Produkt .+ für ([\\d.,]+) Orbs gekauft\\.$");

    private static final Map<SideboardField, String> values = new EnumMap<>(SideboardField.class);
    private static final Set<String> changedRows = new HashSet<>();
    private static final Queue<Runnable> liveUpdates = new ConcurrentLinkedQueue<>();
    // Only set by the server itself, so unlike the sideboard value it is never outdated
    private static double balance;
    private static int ticksUntilRead;

    /** The last known value or null. */
    public static synchronized String get(SideboardField field) {return values.get(field);}

    /** The exact balance on the current server or 0 as long as the server has not announced it. */
    public static synchronized double getBalance() {return balance;}

    private static synchronized void setBalance(double newBalance) {balance = newBalance;}

    private static synchronized void put(SideboardField field, String value) {
        // Placeholders of the sideboard if there is nothing to display, e.g. outside of plots or in the lobby
        if (value.isEmpty() || value.equals("-") || value.equals("Nicht verfügbar"))
            values.remove(field);
        else
            values.put(field, value);
    }

    @Subscribe
    public void teamEntryAdd(ScoreboardTeamEntryAddEvent event) {scheduleRead(event.team());}

    @Subscribe
    public void teamUpdate(ScoreboardTeamUpdateEvent event) {scheduleRead(event.team());}

    private void scheduleRead(ScoreboardTeam team) {
        if (team == null || !Addon.isGG()) return;
        String name = team.getTeamName();
        if (!name.endsWith(TITLE_SUFFIX) && !name.endsWith(VALUE_SUFFIX)) return;

        changedRows.add(name.substring(0, name.length() - TITLE_SUFFIX.length()));
        ticksUntilRead = SETTLE_TICKS;
    }

    @Subscribe
    public void tick(GameTickEvent event) {
        if (event.phase() != Phase.POST || !Addon.isGG()) return;

        // Read pending rows first, otherwise their older value would replace the live one afterwards
        if (ticksUntilRead > 0 && (--ticksUntilRead == 0 || !liveUpdates.isEmpty())) {
            ticksUntilRead = 0;
            readChangedRows();
        }

        Runnable update;
        while ((update = liveUpdates.poll()) != null) update.run();
    }

    @Subscribe
    public void serverSwitch(SubServerSwitchEvent event) {
        discardPending();
        synchronized (Sideboard.class) {
            values.keySet().removeIf(SideboardField::isServerBound);
            balance = 0;
        }
    }

    @Subscribe
    public void disconnect(ServerDisconnectEvent event) {
        discardPending();
        synchronized (Sideboard.class) {
            values.clear();
            balance = 0;
        }
    }

    private static void discardPending() {
        ticksUntilRead = 0;
        changedRows.clear();
        liveUpdates.clear();
    }

    @Subscribe
    public void payload(NetworkPayloadEvent event) {
        if (event.side() != Side.RECEIVE || !Addon.isGG()) return;

        switch (event.identifier().getNamespace()) {
            // The server announces the citybuild right after joining, long before the sideboard may rotate to it
            case "labymod" -> {
                Matcher matcher = CITYBUILD_PATTERN.matcher(new String(event.getPayload(), StandardCharsets.UTF_8));
                if (matcher.find()) {
                    String server = "CB" + matcher.group(1);
                    liveUpdates.add(() -> put(SideboardField.SERVER, server));
                }
            }
            case "griefergames" -> readBalance(event.getPayload());
        }
    }

    /** Balances are sent on every change as name (length as short + text) followed by the amount as double. */
    private static void readBalance(byte[] payload) {
        ByteBuffer buffer = ByteBuffer.wrap(payload);
        if (buffer.remaining() < Short.BYTES) return;
        int length = buffer.getShort();
        if (length < 0 || buffer.remaining() != length + Double.BYTES) return;

        byte[] name = new byte[length];
        buffer.get(name);
        SideboardField field = switch (new String(name, StandardCharsets.UTF_8)) {
            case "accountbalance" -> SideboardField.MONEY;
            case "bankbalance" -> SideboardField.BANK;
            default -> null;
        };
        if (field == null) return;

        double amount = buffer.getDouble();
        liveUpdates.add(() -> {
            if (field == SideboardField.MONEY) setBalance(amount);
            // While joining, 0 is sent before the real balance is loaded
            if (field == SideboardField.MONEY && amount == 0 && get(field) == null) return;
            put(field, format(amount, "#,##0.##") + "$");
        });
    }

    @Subscribe
    public void chat(ChatReceiveEvent event) {
        if (!Addon.isGG()) return;
        String message = event.chatMessage().getPlainText();

        Matcher earned = ORBS_EARNED_PATTERN.matcher(message);
        Matcher spent = ORBS_SPENT_PATTERN.matcher(message);
        if (earned.matches())
            liveUpdates.add(() -> addOrbs(parse(earned.group(1))));
        else if (spent.matches())
            liveUpdates.add(() -> addOrbs(-parse(spent.group(1))));
    }

    private static void addOrbs(double amount) {
        String orbs = get(SideboardField.ORBS);
        // Without a known balance there is nothing to add to, the sideboard will show it soon
        if (orbs != null) put(SideboardField.ORBS, format(Math.floor(parse(orbs) + amount), "#,##0"));
    }

    private static double parse(String number) {
        try {
            return Double.parseDouble(number.replace(".", "").replace(",", "."));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String format(double number, String pattern) {
        return new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(Locale.GERMAN)).format(number);
    }

    private static void readChangedRows() {
        Set<String> rows = new HashSet<>(changedRows);
        changedRows.clear();

        Scoreboard scoreboard = Laby.labyAPI().minecraft().getScoreboard();
        if (scoreboard == null) return;

        Map<String, ScoreboardTeam> teams = new HashMap<>();
        for (ScoreboardTeam team : scoreboard.getTeams()) teams.put(team.getTeamName(), team);

        for (String row : rows) {
            ScoreboardTeam title = teams.get(row + TITLE_SUFFIX);
            ScoreboardTeam value = teams.get(row + VALUE_SUFFIX);
            if (title == null || value == null) continue;

            // Drop the arrow in front of the heading, which counts as a letter itself
            SideboardField field = SideboardField.byTitle(text(title).replaceFirst("^[^\\p{IsLatin}]+", ""));
            if (field != null) put(field, text(value));
        }
    }

    private static String text(ScoreboardTeam team) {
        PlainTextComponentSerializer serializer = PlainTextComponentSerializer.plainText();
        return (serializer.serialize(team.getPrefix()) + serializer.serialize(team.getSuffix()))
            .replaceAll("§.", "").trim();
    }
}
