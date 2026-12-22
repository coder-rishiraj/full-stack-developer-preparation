import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Car Pooling page (run by `npm run problems:verify`).
 * No rung is slow: with 1,000 trips and 1,000 kilometres the slowest one needs 10^6 steps.
 * The expected answer comes from an independent brute force that asks, for every half kilometre
 * between two stops, how many passengers are in the car. The input must be unchanged after the call.
 */
class Tests {
    static int cases = 0;

    static void validate(int[][] trips, int capacity) {
        if (trips.length < 1 || trips.length > 1_000) throw new IllegalStateException("bad number of trips: " + trips.length);
        if (capacity < 1 || capacity > 100_000) throw new IllegalStateException("bad capacity: " + capacity);
        for (int[] t : trips) {
            if (t.length != 3 || t[0] < 1 || t[0] > 100 || t[1] < 0 || t[1] >= t[2] || t[2] > 1_000) {
                throw new IllegalStateException("bad trip: " + Arrays.toString(t));
            }
        }
    }

    /** The largest number of passengers at x + 0.5, for any x. */
    static int fullest(int[][] trips) {
        int most = 0;
        for (int x = 0; x < 1_000; x++) {
            int here = 0;
            for (int[] t : trips) if (2 * t[1] < 2 * x + 1 && 2 * x + 1 < 2 * t[2]) here += t[0];
            most = Math.max(most, here);
        }
        return most;
    }

    static void ask(boolean expected, int[][] trips, int capacity) {
        validate(trips, capacity);
        int[][] rows = trips.clone();
        String text = Arrays.deepToString(trips);
        boolean got = new Solution().carPooling(trips, capacity);
        String shown = (text.length() > 300 ? text.substring(0, 300) + "..." : text) + ", capacity " + capacity;
        if (got != expected) throw new AssertionError(shown + ": expected " + expected + " but got " + got);
        for (int i = 0; i < rows.length; i++) {
            if (rows[i] != trips[i]) throw new AssertionError("the input was reordered: " + shown);
        }
        if (!text.equals(Arrays.deepToString(trips))) throw new AssertionError("the input was changed: " + shown);
        cases++;
    }

    /** The largest load is `most`: that capacity is enough, and one seat less is not. */
    static void check(int most, int[]... trips) {
        validate(trips, 1);
        if (fullest(trips) != most) throw new IllegalStateException("bad expected value for " + Arrays.deepToString(trips));
        ask(true, trips, most);
        if (most > 1) ask(false, trips, most - 1);
        ask(true, trips, 100_000);
        ask(most == 1, trips, 1);
    }

    static void refuse(int[][] trips, int capacity) {
        int before = cases;
        try {
            ask(true, trips, capacity);
        } catch (IllegalStateException e) {
            cases = before;
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(trips));
    }

    public static void main(String[] args) {
        refuse(new int[][] {}, 4);
        refuse(new int[][] {{0, 1, 5}}, 4);
        refuse(new int[][] {{101, 1, 5}}, 4);
        refuse(new int[][] {{2, 5, 5}}, 4);
        refuse(new int[][] {{2, 1, 1_001}}, 4);
        refuse(new int[][] {{2, 1, 5}}, 0);
        refuse(new int[][] {{2, 1, 5}}, 100_001);
        refuse(new int[1_001][], 4);

        // Examples, dry runs and edge cases on the page
        ask(false, new int[][] {{2, 1, 5}, {3, 3, 7}}, 4);
        ask(true, new int[][] {{2, 1, 5}, {3, 3, 7}}, 5);
        ask(true, new int[][] {{3, 4, 9}, {2, 1, 6}, {4, 6, 8}}, 7);
        ask(false, new int[][] {{3, 4, 9}, {2, 1, 6}, {4, 6, 8}}, 6);
        ask(true, new int[][] {{4, 2, 6}, {4, 6, 9}}, 4);
        ask(false, new int[][] {{5, 0, 3}}, 4);
        ask(true, new int[][] {{5, 0, 3}}, 5);
        ask(false, new int[][] {{2, 3, 8}, {2, 3, 8}, {2, 3, 8}}, 5);
        ask(true, new int[][] {{2, 3, 8}, {2, 3, 8}, {2, 3, 8}}, 6);
        ask(true, new int[][] {{1, 0, 1_000}}, 1);
        ask(true, new int[][] {{3, 5, 9}, {3, 1, 4}}, 3);
        check(7, new int[] {3, 4, 9}, new int[] {2, 1, 6}, new int[] {4, 6, 8});
        check(9, new int[] {4, 0, 10}, new int[] {5, 9, 10}, new int[] {3, 2, 3});

        // Extremes: all 1,000 trips together (100,000 passengers), and one after the other
        int[][] together = new int[1_000][], chain = new int[1_000][];
        for (int i = 0; i < 1_000; i++) {
            together[i] = new int[] {100, 0, 1_000};
            chain[i] = new int[] {100, 999 - i, 1_000 - i};
        }
        ask(true, together, 100_000);
        ask(false, together, 99_999);
        ask(true, chain, 100);
        ask(false, chain, 99);

        // Random trips against the brute force, at the exact capacity and one below
        Random random = new Random(234);
        for (int t = 0; t < 2_000; t++) {
            int n = 1 + random.nextInt(7), last = 2 + random.nextInt(8);
            check(fullest2(random, n, last, 4), current);
        }
        for (int t = 0; t < 15; t++) check(fullest2(random, 1_000, 1_000, 100), current);
        System.out.println("PASS " + cases + " cases");
    }

    static int[][] current;

    static int fullest2(Random random, int n, int last, int people) {
        current = new int[n][];
        for (int i = 0; i < n; i++) {
            int from = random.nextInt(last), to = from + 1 + random.nextInt(last - from);
            current[i] = new int[] {1 + random.nextInt(people), from, to};
        }
        return fullest(current);
    }
}
