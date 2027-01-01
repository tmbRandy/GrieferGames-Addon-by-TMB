package tmb.randy.tmbgriefergames.core.functions.chat;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The other player of a private message, payment or teleport request.
 *
 * @param name    the plain player name, as used in commands
 * @param display the player as written in the chat: "rank ┃ name", followed by the suffix if the player has one
 */
public record ChatPartner(String name, String display) {

    // The suffix is optional and can be any text or symbol, e.g. "$$$" or "✪"
    // A leading "⚐" marks the status text of a player, which anyone can choose freely
    public static final String PLAYER = "(?<display>[^┃⚐\\[\\]]+ ┃ (?<name>[^\\s\\]]+)(?: [^┃»\\]]+?)??)";

    private static final List<Pattern> MESSAGES = List.of(
        Pattern.compile("^\\[" + PLAYER + " -> mir]"),
        Pattern.compile("^\\[mir -> " + PLAYER + "]")
    );

    private static final List<Pattern> TRANSACTIONS = List.of(
        Pattern.compile("^" + PLAYER + " hat dir \\$[\\d.,]+ gegeben\\."),
        Pattern.compile("^Du hast " + PLAYER + " \\$[\\d.,]+ gegeben\\."),
        Pattern.compile("^" + PLAYER + " möchte sich zu dir teleportieren\\."),
        Pattern.compile("^Anfrage gesendet an " + PLAYER + "\\.$")
    );

    /** Returns the partner of a private message or null if it is another kind of message. */
    public static ChatPartner fromPrivateMessage(String message) {
        return find(MESSAGES, message);
    }

    /** Returns the partner of a payment or teleport request or null if it is another kind of message. */
    public static ChatPartner fromTransaction(String message) {
        return find(TRANSACTIONS, message);
    }

    private static ChatPartner find(List<Pattern> patterns, String message) {
        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(message);
            if (matcher.find())
                return new ChatPartner(matcher.group("name"), matcher.group("display"));
        }
        return null;
    }
}
