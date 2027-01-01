package tmb.randy.tmbgriefergames.core.helper;

import javax.inject.Singleton;
import net.labymod.api.Laby;
import net.labymod.api.event.Phase;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import tmb.randy.tmbgriefergames.api.enums.CBs;
import tmb.randy.tmbgriefergames.api.events.CbChangedEvent;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.enums.SideboardField;

@Singleton
public class CBtracker {
    private static CBs currentCB = CBs.NONE;

    @Subscribe
    public void tickEvent(GameTickEvent event) {
        if(event.phase() != Phase.POST || !Addon.isGG()) return;

        CBs newCB = findCB(Sideboard.get(SideboardField.SERVER));

        if(newCB != currentCB) {
            currentCB = newCB;
            Addon.log().info("Joined " + newCB.getName());
            Laby.fireEvent(new CbChangedEvent(newCB));
        }
    }

    private static CBs findCB(String server) {
        if(server == null) return CBs.NONE;

        try {
            return CBs.valueOf(server.toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return CBs.NONE;
        }
    }

    public static CBs getCurrentCB() {return currentCB;}
    public static boolean isNatureWorldCB() {return currentCB == CBs.NATURE || currentCB == CBs.EXTREME;}
    public static boolean isPlotworldCB() {
        return switch (currentCB) {
            case WASSER, LAVA, PORTAL, LOBBY, NONE -> false;
            default -> true;
        };
    }
    public static boolean isCommandAbleCB() {
        return switch (currentCB) {
            case PORTAL, LOBBY, NONE -> false;
            default -> true;
        };
    }

    public static boolean isPlotworldCB(CBs cb) {
        return switch (cb) {
            case WASSER, LAVA, PORTAL, LOBBY, NONE -> false;
            default -> true;
        };
    }
}
