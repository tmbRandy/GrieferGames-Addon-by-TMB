package tmb.randy.tmbgriefergames.core.functions.chat.optimized;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tmb.randy.tmbgriefergames.core.functions.chat.ChatPartner;

/**
 * A server message that belongs to the conversation with a single player.
 *
 * @param text the private message, the amount of a payment, or the answer to a teleport request
 */
public record ChatLine(Type type, ChatPartner partner, String text) {

    public enum Type {
        MESSAGE_IN(true, "^\\[%s -> mir](?<text>.*)$"),
        MESSAGE_OUT(false, "^\\[mir -> %s](?<text>.*)$"),
        PAYMENT_IN(true, "^%s hat dir \\$(?<text>[\\d.,]+) gegeben\\."),
        PAYMENT_OUT(false, "^Du hast %s \\$(?<text>[\\d.,]+) gegeben\\."),
        TPA_IN(true, "^%s möchte sich zu dir teleportieren\\.(?<text>)"),
        TPA_HERE_IN(true, "^%s möchte, dass du dich zu der Person teleportierst\\.(?<text>)"),
        TPA_OUT(false, "^Anfrage gesendet an %s\\.(?<text>)$"),
        TPA_ANSWER(true, "^%s hat deine Teleportierungsanfrage (?<text>\\p{L}+)\\.");

        private final boolean incoming;
        private final Pattern pattern;

        Type(boolean incoming, String pattern) {
            this.incoming = incoming;
            this.pattern = Pattern.compile(pattern.replace("%s", ChatPartner.PLAYER), Pattern.DOTALL);
        }

        public boolean isIncoming() {
            return incoming;
        }

        public boolean isMessage() {
            return this == MESSAGE_IN || this == MESSAGE_OUT;
        }

        public boolean isTeleportRequest() {
            return this == TPA_IN || this == TPA_HERE_IN;
        }
    }

    /** Returns null if the message does not belong to a conversation. */
    public static ChatLine parse(String message) {
        for (Type type : Type.values()) {
            Matcher matcher = type.pattern.matcher(message);
            if (matcher.find()) {
                ChatPartner partner = new ChatPartner(matcher.group("name"), matcher.group("display"));
                return new ChatLine(type, partner, matcher.group("text").strip());
            }
        }
        return null;
    }
}
