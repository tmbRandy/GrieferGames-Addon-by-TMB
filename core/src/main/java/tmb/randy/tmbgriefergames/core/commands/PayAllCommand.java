package tmb.randy.tmbgriefergames.core.commands;

import net.labymod.api.Laby;
import net.labymod.api.client.network.ClientPacketListener;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.helper.Commander;

public class PayAllCommand extends DescribedCommand {
    public PayAllCommand() {
        super("pay");
    }

    @Override
    public boolean execute(String prefix, String[] arguments) {
        if(!Addon.isGG())
            return false;

        if(Commander.canSend()) {
            if(arguments.length == 2) {
                if((arguments[0].equals("**") || arguments[0].equals("/")) && Float.parseFloat(arguments[1]) >= 1F) {
                    int players = getPlayerCount();
                    if(players > 1) {
                        float totalAmount = Float.parseFloat(arguments[1]);
                        int perPlayer = (int) (totalAmount / (float) players);
                        int realTotalAmount = players * perPlayer;

                        if(perPlayer < 1) {
                            Addon.displayNotification(Addon.translate("payAll.amountTooLow"));
                            return false;
                        }

                        Laby.labyAPI().minecraft().chatExecutor().chat("/pay * " + perPlayer);
                        Addon.displayNotification(Addon.translate("payAll.response", players, perPlayer, realTotalAmount));
                    }
                    return true;
                }
            }
        }

        return false;
    }

    /** The tab list holds the same players as the online value of the sideboard, but is always up to date. */
    private static int getPlayerCount() {
        ClientPacketListener listener = Laby.labyAPI().minecraft().getClientPacketListener();
        return listener == null ? 0 : listener.getNetworkPlayerInfos().size();
    }
}
