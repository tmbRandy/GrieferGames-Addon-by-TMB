package tmb.randy.tmbgriefergames.core.enums;

public enum CompressionLevel {
    NONE, ONE, TWO, THREE, FOUR, FIVE, SIX, SEVEN;

    /** The NBT tag in which GrieferGames stores the compression level of an item. */
    public static final String NBT_KEY = "compressionLevel";

    public int getLevel() {
        return ordinal();
    }

    /** Parses the value of the NBT tag (e.g. "THREE"). Returns null if the level is not known. */
    public static CompressionLevel parse(String value) {
        try {
            return valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
