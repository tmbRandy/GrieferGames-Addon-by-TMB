package tmb.randy.tmbgriefergames.core.enums;

/** Infos that can be selected with /sideboard. The title is the heading GrieferGames shows above the value. */
public enum SideboardField {
    MONEY("Kontostand", "money", true),
    BANK("Bankguthaben", "bank", true),
    SERVER("Server", "server", true),
    ONLINE("Online", "players", true),
    PLAYTIME("Spielzeit", "hours", false),
    CRYSTALS("Kristalle", "crystal", false),
    ORBS("Orbs", "orbs", false),
    PRESTIGE_TOKENS("Prestige Tokens", "prestige", false),
    SWAP_TOKENS("Swap Tokens", "swap", false),
    ADVENTURER_COINS("Adventurer Coins", "adventurer", false),
    BLOCK_OF_THE_DAY("Block des Tages", "block", false),
    PLOT("Grundstück", "plot", true),
    NEAREST_PLAYER("Nächster Spieler", "nearest", true),
    NAME("Name", "name", false),
    REPLY("Reply", "reply", false);

    private final String title;
    private final String icon;
    private final boolean serverBound;

    SideboardField(String title, String icon, boolean serverBound) {
        this.title = title;
        this.icon = icon;
        this.serverBound = serverBound;
    }

    public String getIcon() {return icon;}

    /** Whether the value becomes invalid when switching to another server of the network. */
    public boolean isServerBound() {return serverBound;}

    public static SideboardField byTitle(String title) {
        for (SideboardField field : values()) {
            if (field.title.equalsIgnoreCase(title)) return field;
        }
        return null;
    }
}
