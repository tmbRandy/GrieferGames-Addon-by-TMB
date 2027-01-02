package tmb.randy.tmbgriefergames.core.helper;

import java.util.ArrayDeque;
import java.util.Deque;

public final class CompressionPlanner {

    /** Number of items of one level that are merged into one item of the next level. */
    private static final int ITEMS_PER_STEP = 9;

    private CompressionPlanner() {}

    /**
     * Finds the compression steps that have an effect, in the order in which they must be executed.
     * Items that only come into existence during an earlier step are taken into account.
     *
     * @param itemsPerLevel number of items for each compression level, index 0 are the uncompressed items
     * @param maxStep       highest step that may be executed
     */
    public static Deque<Integer> getNeededSteps(int[] itemsPerLevel, int maxStep) {
        Deque<Integer> steps = new ArrayDeque<>();
        int created = 0;

        for (int step = 1; step <= maxStep && step <= itemsPerLevel.length; step++) {
            created = (itemsPerLevel[step - 1] + created) / ITEMS_PER_STEP;
            if (created > 0)
                steps.add(step);
        }

        return steps;
    }
}
