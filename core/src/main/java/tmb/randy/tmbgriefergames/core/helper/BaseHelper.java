package tmb.randy.tmbgriefergames.core.helper;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import tmb.randy.tmbgriefergames.core.Addon;
import tmb.randy.tmbgriefergames.core.click.ClickManager;
import tmb.randy.tmbgriefergames.core.enums.QueueType;

/**
 * Version independent helper functions. The {@code Helper} of each Minecraft version extends this class,
 * so everything in here is also available as {@code Helper.xyz()}.
 */
public abstract class BaseHelper {
    public static final int INVENTORY_SIZE = 36;
    public static final int HOTBAR_SIZE = 9;

    private static final String[] ROMAN_NUMERALS = {"", "I", "II", "III", "IV", "V", "VI", "VII"};

    private static final Set<String> PLANKS = Set.of("minecraft:planks");
    /** Crafted items and their materials of which every variant (e.g. every kind of wood) can be used. */
    private static final Map<String, Set<String>> META_FREE_MATERIALS = Map.ofEntries(
        Map.entry("minecraft:piston", PLANKS),
        Map.entry("minecraft:boat", PLANKS),
        Map.entry("minecraft:bed", Set.of("minecraft:wool", "minecraft:planks")),
        Map.entry("minecraft:bookshelf", PLANKS),
        Map.entry("minecraft:tripwire_hook", PLANKS),
        Map.entry("minecraft:wooden_axe", PLANKS),
        Map.entry("minecraft:wooden_pickaxe", PLANKS),
        Map.entry("minecraft:wooden_sword", PLANKS),
        Map.entry("minecraft:wooden_shovel", PLANKS),
        Map.entry("minecraft:wooden_hoe", PLANKS),
        Map.entry("minecraft:wooden_pressure_plate", PLANKS),
        Map.entry("minecraft:trapdoor", PLANKS),
        Map.entry("minecraft:wooden_button", PLANKS),
        Map.entry("minecraft:noteblock", PLANKS),
        Map.entry("minecraft:jukebox", PLANKS),
        Map.entry("minecraft:sign", PLANKS),
        Map.entry("minecraft:bowl", PLANKS),
        Map.entry("minecraft:stick", PLANKS),
        Map.entry("minecraft:daylight_detector", Set.of("minecraft:wooden_slab")),
        Map.entry("minecraft:chest", PLANKS),
        Map.entry("minecraft:crafting_table", PLANKS)
    );

    private static final ScheduledExecutorService SCHEDULER = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "TMB GG Addon Scheduler");
        thread.setDaemon(true);
        return thread;
    });

    protected BaseHelper() {}

    // ---------------------------------------------------------------- Scheduling

    /** Runs a short task once after the delay, outside of the game thread. */
    public static void runLater(long delayMs, Runnable task) {
        SCHEDULER.schedule(() -> {
            try {
                task.run();
            } catch (Exception e) {
                Addon.log().error("A delayed task failed", e);
            }
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    // ---------------------------------------------------------------- Clicks

    public static ClickManager clicks() {
        return ClickManager.getSharedInstance();
    }

    public static void click(int slot) {
        clicks().click(QueueType.MEDIUM, slot);
    }

    public static void shiftClick(int slot) {
        clicks().shiftClick(QueueType.MEDIUM, slot);
    }

    public static void dropClick(int slot) {
        clicks().dropClick(slot);
    }

    public static boolean isClickQueueEmpty() {
        return clicks().isClickQueueEmpty(QueueType.MEDIUM);
    }

    // ---------------------------------------------------------------- Slots

    /**
     * Translates an index of the player's main inventory (0-8 hotbar, 9-35 storage) into the slot id of an
     * open container whose player inventory part starts at {@code firstPlayerSlot}.
     */
    public static int toContainerSlot(int inventoryIndex, int firstPlayerSlot) {
        return firstPlayerSlot + (inventoryIndex < HOTBAR_SIZE ? inventoryIndex + 27 : inventoryIndex - HOTBAR_SIZE);
    }

    // ---------------------------------------------------------------- Parsing

    /** Returns the number that follows {@code prefix} in {@code text}, or -1 if there is none. */
    public static int parseNumberAfter(String text, String prefix) {
        if (text == null || !text.startsWith(prefix))
            return -1;

        try {
            return Integer.parseInt(text.substring(prefix.length()));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Parses GrieferGames coordinates like {@code "12.0;64.0;-3.0"} into {x, y, z}, or null if invalid. */
    public static int[] parseCoordinates(String text) {
        String[] parts = text.replace("\"", "").replace(".0", "").trim().split(";");
        if (parts.length != 3)
            return null;

        try {
            return new int[] {Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Returns the compression step encoded as roman numeral at the end of a display name ("Stein III" -> 3). */
    public static int getRomanSuffixLevel(String displayName) {
        for (int level = ROMAN_NUMERALS.length - 1; level >= 1; level--) {
            if (displayName.endsWith(" " + ROMAN_NUMERALS[level]))
                return level;
        }
        return 0;
    }

    // ---------------------------------------------------------------- Crafting

    /** Whether every variant of the material can be used to craft the item. Both are registry names. */
    public static boolean isMetaFreeMaterial(String craftedItem, String material) {
        return META_FREE_MATERIALS.getOrDefault(craftedItem, Set.of()).contains(material);
    }

    /** Number of stacks that are needed to craft a recipe {@code crafts} times. */
    public static int getNeededStacks(int crafts, int itemsPerCraft, int maxStackSize) {
        return (int) Math.ceil((double) crafts * itemsPerCraft / maxStackSize);
    }

    /**
     * How often a recipe can be crafted with the materials that fit into the given number of slots.
     *
     * @param recipe        number of items per craft for each material
     * @param maxStackSizes stack size of each material, 64 if it is missing
     */
    public static int getMaxCrafts(Map<String, Integer> recipe, Map<String, Integer> maxStackSizes, int slots) {
        int low = 1, high = slots * 64, result = 1;
        while (low <= high) {
            int crafts = (low + high) / 2;
            int neededSlots = recipe.entrySet().stream()
                .mapToInt(material -> getNeededStacks(crafts, material.getValue(), maxStackSizes.getOrDefault(material.getKey(), 64)))
                .sum();

            if (neededSlots <= slots) {
                result = crafts;
                low = crafts + 1;
            } else {
                high = crafts - 1;
            }
        }
        return result;
    }

    // ---------------------------------------------------------------- Math

    /** Yaw and pitch in degrees of somebody who looks into the given direction. */
    public static float[] getYawAndPitch(double x, double y, double z) {
        return new float[] {
            (float) (Math.atan2(z, x) * (180 / Math.PI)) - 90.0F,
            (float) -(Math.atan2(y, Math.sqrt(x * x + z * z)) * (180 / Math.PI))
        };
    }

    // ---------------------------------------------------------------- Formatting

    /** Formats a money difference for the action bar, e.g. "§a§l+1.234,50$". */
    public static String formatMoneyDifference(double difference) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.GERMANY);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return (difference < 0 ? "§c§l" : "§a§l+") + format.format(difference) + "$";
    }
}
