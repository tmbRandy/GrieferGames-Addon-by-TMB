package tmb.randy.tmbgriefergames.core.functions.chat.optimized;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tmb.randy.tmbgriefergames.core.Const;

/** Completes commands that are typed into the window of a player. */
final class PlayerCommand {

    private static final Pattern TELEPORT = Pattern.compile("(?i)/(tpa|tpahere)");
    private static final Pattern PAY = Pattern.compile("(?i)/pay (?:(\\S+) )?(\\$?[\\d.,]+\\p{L}{0,3}\\$?)");
    /** With three decimals, it would be unclear if the separator marks thousands, so the server has to reject that. */
    private static final Pattern SHORT_AMOUNT = Pattern.compile("(?i)\\$?(\\d+(?:[.,]\\d{1,2})?)([km])\\$?");

    private PlayerCommand() {}

    /** Adds the name of the player if it is missing and writes out amounts like 10K, which the server does not know. */
    static String complete(String command, String player) {
        if (TELEPORT.matcher(command).matches())
            return command + " " + player;

        Matcher pay = PAY.matcher(command);
        if (!pay.matches()) return command;
        String recipient = pay.group(1) == null ? player : pay.group(1);
        return Const.Cmd.PAY + recipient + " " + writeOut(pay.group(2));
    }

    private static String writeOut(String amount) {
        Matcher matcher = SHORT_AMOUNT.matcher(amount);
        if (!matcher.matches()) return amount;

        int zeros = matcher.group(2).equalsIgnoreCase("k") ? 3 : 6;
        return new BigDecimal(matcher.group(1).replace(',', '.')).movePointRight(zeros).toBigInteger().toString();
    }
}
