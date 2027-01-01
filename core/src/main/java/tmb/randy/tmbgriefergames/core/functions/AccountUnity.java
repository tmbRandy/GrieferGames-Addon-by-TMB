package tmb.randy.tmbgriefergames.core.functions;

import java.math.BigDecimal;
import java.math.RoundingMode;
import net.labymod.accountmanager.storage.account.Account;
import net.labymod.api.Laby;
import net.labymod.api.client.entity.player.ClientPlayer;
import net.labymod.api.client.network.ClientPacketListener;
import net.labymod.api.event.client.chat.ChatReceiveEvent;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.labymod.api.event.client.scoreboard.ScoreboardTeamEntryAddEvent;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.Const;
import tmb.randy.tmbgriefergames.core.enums.Functions;
import tmb.randy.tmbgriefergames.core.helper.CBtracker;
import tmb.randy.tmbgriefergames.core.helper.Commander;
import tmb.randy.tmbgriefergames.core.helper.Sideboard;

public class AccountUnity extends Function {

    private static final long PAYMENT_COOLDOWN_MILLIS = 10_000;

    private int counter = 0;
    private long lastPayment;

    public AccountUnity() {
        super(Functions.ACCOUNTUNITY.name());
    }

    @Override
    public void tickEvent(GameTickEvent event) {
        counter++;

        if (counter == 50)
            payToMainAccount();

        if (counter > 300)
            counter = 0;
    }

    @Override
    public void scoreboardTeamEntryAddEvent(ScoreboardTeamEntryAddEvent event) {
        payToMainAccount();
    }

    @Override
    public void chatReceiveEvent(ChatReceiveEvent event) {
        String message = event.chatMessage().getPlainText();

        if (Addon.settings().getAccountUnitySubConfig().getTpAccept().get()
            && (message.endsWith(" möchte sich zu dir teleportieren.") || message.endsWith(
            " möchte, dass du dich zu der Person teleportierst."))) {
            for (Account account : Laby.labyAPI().getAccountManager().getAccounts()) {
                String name = account.getUsername();

                if (message.endsWith(name + " möchte sich zu dir teleportieren.")
                    || message.endsWith(
                    name + " möchte, dass du dich zu der Person teleportierst.")) {
                    Laby.references().chatExecutor().chat(Const.Cmd.TPACCEPT);
                }
            }
        } else if (
            Addon.settings().getAccountUnitySubConfig().getVoteBooster()
                .get() && message.startsWith(Const.Chat.STARTKICK_PREFIX) || message.startsWith(
                Const.Chat.STARTJAIL_PREFIX)) {
            String[] split = message.split(" ");
            String name = split[split.length - 1];

            for (Account account : Laby.labyAPI().getAccountManager().getAccounts()) {
                String accName = account.getUsername();
                if (name.equals(accName)) {
                    Laby.labyAPI().minecraft().chatExecutor().chat(Const.Cmd.JA);
                }
            }
        }
    }

    private void payToMainAccount() {
        ClientPlayer player = Laby.labyAPI().minecraft().getClientPlayer();
        String mainAccount = Addon.settings().getAccountUnitySubConfig().getMainAccount().get();

        if (player == null || mainAccount == null || mainAccount.isEmpty()
            || mainAccount.equalsIgnoreCase(player.getName())
            || Laby.labyAPI().getAccountManager().getAccounts().length <= 1
            || !CBtracker.isCommandAbleCB()) return;

        // Give the last payment time to arrive, otherwise the same balance would be paid again
        long now = System.currentTimeMillis();
        if (now - lastPayment < PAYMENT_COOLDOWN_MILLIS) return;

        // 0 if the balance of this server is not known yet
        BigDecimal balance = BigDecimal.valueOf(Sideboard.getBalance()).setScale(2, RoundingMode.DOWN);
        if (balance.signum() <= 0 || !isPlayerOnCB(mainAccount)) return;

        lastPayment = now;
        Commander.queue("/pay " + mainAccount + " " + balance.stripTrailingZeros().toPlainString());
    }

    private static boolean isPlayerOnCB(String name) {
        ClientPacketListener listener = Laby.labyAPI().minecraft().getClientPacketListener();
        return listener != null && listener.getNetworkPlayerInfos().stream()
            .anyMatch(info -> name.equalsIgnoreCase(info.profile().getUsername()));
    }
}
