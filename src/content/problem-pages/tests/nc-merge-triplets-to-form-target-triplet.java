import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Merge Triplets page (run by `npm run problems:verify`).
 * Up to 3 triplets are compared with a search over all lists that real operations can produce, so
 * the translation from operations to groups is tested too. Larger inputs are compared with a walk
 * over the 8 possible sets of matched places. Slow rungs are capped: the search over groups
 * (method "search") makes up to 2^(n+1) calls and gets at most 16 triplets; the three loops
 * (method "maxIsTarget") get at most 300 (about 4.5 * 10^6 combinations). The last one gets 10^5.
 */
class Tests {
    static int cases = 0;
    static int maxSize = 100_000;

    static void validate(int[][] triplets, int[] target) {
        if (triplets.length < 1 || triplets.length > 100_000) throw new IllegalStateException("bad n: " + triplets.length);
        validateRow(target);
        for (int[] t : triplets) validateRow(t);
    }

    static void validateRow(int[] t) {
        if (t.length != 3) throw new IllegalStateException("not a triplet");
        for (int v : t) if (v < 1 || v > 1_000) throw new IllegalStateException("bad value: " + v);
    }

    /** Does real operations, breadth first, until the target appears or no new list appears. */
    static boolean byOperations(int[][] triplets, int[] target) {
        Set<String> seen = new HashSet<>();
        Deque<int[][]> queue = new ArrayDeque<>();
        queue.add(triplets);
        seen.add(Arrays.deepToString(triplets));
        while (!queue.isEmpty()) {
            int[][] list = queue.remove();
            for (int[] t : list) if (Arrays.equals(t, target)) return true;
            for (int i = 0; i < list.length; i++) {
                for (int j = 0; j < list.length; j++) {
                    if (i == j) continue;
                    int[][] next = list.clone();
                    next[j] = new int[3];
                    for (int p = 0; p < 3; p++) next[j][p] = Math.max(list[i][p], list[j][p]);
                    if (seen.add(Arrays.deepToString(next))) queue.add(next);
                }
            }
        }
        return false;
    }

    /** Which sets of matched places can a group have that never exceeds the target? */
    static boolean byPlaces(int[][] triplets, int[] target) {
        boolean[] possible = new boolean[8];
        possible[0] = true;
        for (int[] t : triplets) {
            int match = 0, over = 0;
            for (int p = 0; p < 3; p++) {
                if (t[p] == target[p]) match |= 1 << p;
                if (t[p] > target[p]) over++;
            }
            if (over > 0) continue;
            for (int set = 0; set < 8; set++) if (possible[set]) possible[set | match] = true;
        }
        return possible[7];
    }

    static boolean check(int[][] triplets, int[] target) {
        validate(triplets, target);
        boolean want = byPlaces(triplets, target);
        if (triplets.length <= 3 && byOperations(triplets, target) != want) throw new IllegalStateException("the brute forces disagree");
        if (triplets.length > maxSize) return want;
        String text = Arrays.deepToString(triplets), targetText = Arrays.toString(target);
        boolean got = new Solution().mergeTriplets(triplets, target);
        String shown = (text.length() > 300 ? text.substring(0, 300) + "..." : text) + " with target " + targetText;
        if (got != want) throw new AssertionError(shown + ": expected " + want + " but got " + got);
        if (!text.equals(Arrays.deepToString(triplets)) || !targetText.equals(Arrays.toString(target))) {
            throw new AssertionError("the input was changed: " + shown);
        }
        cases++;
        return want;
    }

    static void check(boolean expected, int[] target, int[]... triplets) {
        if (check(triplets, target) != expected) throw new IllegalStateException("bad expected value " + expected);
    }

    static void refuse(int[] target, int[]... triplets) {
        try {
            check(triplets, target);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(triplets));
    }

    static int[] t(int... values) {
        return values;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("search")) maxSize = 16;
            if (m.getName().equals("maxIsTarget")) maxSize = 300;
        }
        refuse(t(1, 1, 1));
        refuse(t(0, 1, 1), t(1, 1, 1));
        refuse(t(1, 1, 1), t(1, 1, 1_001));
        refuse(t(1, 1), t(1, 1, 1));
        refuse(t(1, 1, 1), t(1, 1, 1, 1));

        // Examples, dry runs, edge cases and mistakes on the page
        check(true, t(2, 7, 5), t(2, 5, 3), t(1, 8, 4), t(1, 7, 5));
        check(false, t(3, 2, 5), t(3, 4, 5), t(4, 5, 6));
        check(true, t(5, 5, 5), t(2, 5, 3), t(2, 3, 4), t(1, 2, 5), t(5, 2, 3));
        check(true, t(5, 6, 7), t(5, 2, 3), t(1, 6, 4), t(5, 9, 7), t(4, 1, 7));
        check(false, t(5, 6, 7), t(5, 2, 3), t(1, 6, 4), t(5, 9, 7));
        check(false, t(5, 6, 7), t(5, 9, 7), t(1, 6, 4));
        check(true, t(5, 6, 7), t(5, 2, 3), t(1, 6, 4), t(4, 1, 7), t(2, 2, 2));
        check(true, t(3, 4, 5), t(3, 4, 5));
        check(false, t(3, 4, 5), t(3, 4, 4));
        check(false, t(3, 4, 5), t(3, 4, 6));
        check(false, t(3, 4, 5), t(3, 1, 1), t(3, 1, 1), t(3, 1, 1));
        check(true, t(1_000, 1, 1_000), t(1_000, 1, 1), t(1, 1, 1_000));
        check(true, t(1, 1, 1), t(1, 1, 1), t(2, 2, 2));

        // The largest sizes each rung can finish: the needed numbers come last, or one is missing
        Random random = new Random(255);
        for (int n : new int[] {16, 300, 100_000}) {
            int[][] many = new int[n][];
            for (int i = 0; i < n; i++) many[i] = t(1 + random.nextInt(499), 1 + random.nextInt(599), 1 + random.nextInt(699));
            check(false, t(500, 600, 700), many);
            many[n - 1] = t(500, 1, 1);
            many[n - 2] = t(1, 600, 1);
            many[n - 3] = t(500, 601, 700);
            check(false, t(500, 600, 700), many);
            many[n - 4] = t(1, 1, 700);
            check(true, t(500, 600, 700), many);
            Arrays.fill(many, t(1_000, 1_000, 1_000));
            check(true, t(1_000, 1_000, 1_000), many);
            check(false, t(1_000, 999, 1_000), many);
        }

        // Every list of 1 or 2 triplets with values 1..2, every target with values 1..2
        int[][] all = new int[8][];
        for (int i = 0; i < 8; i++) all[i] = t(1 + (i & 1), 1 + (i >> 1 & 1), 1 + (i >> 2 & 1));
        for (int[] target : all) for (int[] a : all) {
            check(new int[][] {a.clone()}, target.clone());
            for (int[] b : all) check(new int[][] {a.clone(), b.clone()}, target.clone());
        }
        int yes = 0, total = 6_000;
        for (int k = 0; k < total; k++) {
            int n = 1 + random.nextInt(k % 2 == 0 ? 3 : 10), limit = 2 + random.nextInt(4);
            int[][] list = new int[n][3];
            for (int[] row : list) for (int p = 0; p < 3; p++) row[p] = 1 + random.nextInt(limit);
            int[] target = new int[3];
            for (int p = 0; p < 3; p++) target[p] = 1 + (random.nextInt(limit) + random.nextInt(limit) + 1) / 2;
            if (check(list, target)) yes++;
        }
        if (yes < total / 20) throw new IllegalStateException("too few cases with the answer true");
        System.out.println("PASS " + cases + " cases");
    }
}
