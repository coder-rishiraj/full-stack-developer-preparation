import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the K Closest Points page (run by `npm run problems:verify`).
 * A result is checked, not compared with one answer: k points, each taken from the input no more
 * often than it occurs there, and the same sorted distances as the k smallest. So any order and any
 * choice between equal distances is accepted. "check" also demands the unique answer that the
 * statement promises; "checkTies" is for inputs outside that promise. The rung that searches k times
 * needs about 5 * 10^7 looks at full size, which is fast enough, so no rung has smaller limits.
 */
class Tests {
    static int cases = 0;

    static long distance(int[] p) {
        return (long) p[0] * p[0] + (long) p[1] * p[1];
    }

    static void requireLimits(int[][] points, int k) {
        if (points.length > 10_000 || k < 1 || k > points.length) throw new IllegalStateException("bad test case: n = " + points.length + ", k = " + k);
        for (int[] p : points) {
            if (p.length != 2 || Math.abs(p[0]) > 10_000 || Math.abs(p[1]) > 10_000) throw new IllegalStateException("bad test case: point " + Arrays.toString(p));
        }
    }

    static long[] distances(int[][] points) {
        long[] d = new long[points.length];
        for (int i = 0; i < d.length; i++) d[i] = distance(points[i]);
        Arrays.sort(d);
        return d;
    }

    /** Unique: no tie across the border, or all points at the border's distance are the same point. */
    static boolean unique(int[][] points, int k) {
        long[] d = distances(points);
        if (k == d.length || d[k - 1] != d[k]) return true;
        int[] first = null;
        for (int[] p : points) {
            if (distance(p) != d[k]) continue;
            if (first == null) first = p;
            if (!Arrays.equals(first, p)) return false;
        }
        return true;
    }

    static int[][] sortedCopy(int[][] points) {
        int[][] copy = points.clone();
        Arrays.sort(copy, (a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
        return copy;
    }

    static void checkTies(int[][] points, int k) {
        requireLimits(points, k);
        int[][] given = new int[points.length][];
        for (int i = 0; i < given.length; i++) given[i] = points[i].clone();
        int[][] order = given.clone();
        int[][] got = new Solution().kClosest(given, k);
        String where = points.length > 12 ? "n = " + points.length + ", k = " + k : Arrays.deepToString(points) + ", k = " + k;
        for (int i = 0; i < given.length; i++) {
            if (given[i] != order[i] || !Arrays.equals(given[i], points[i])) throw new AssertionError(where + ": the input was changed");
        }
        if (got == null || got.length != k) throw new AssertionError(where + ": expected " + k + " points");
        long[] want = Arrays.copyOf(distances(points), k);
        if (!Arrays.equals(want, distances(got))) throw new AssertionError(where + ": wrong distances in " + (k > 12 ? "the result" : Arrays.deepToString(got)));
        int[][] all = sortedCopy(points), mine = sortedCopy(got);
        int at = 0;
        for (int[] p : mine) {
            while (at < all.length && !Arrays.equals(all[at], p)) at++;
            if (at++ >= all.length) throw new AssertionError(where + ": " + Arrays.toString(p) + " is not in the input that often");
        }
        cases++;
    }

    static void check(int[][] points, int k) {
        requireLimits(points, k);
        if (!unique(points, k)) throw new IllegalStateException("bad test case: the answer is not unique");
        checkTies(points, k);
    }

    static void refuse(int[][] points, int k) {
        try {
            check(points, k);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: k = " + k);
    }

    static int[][] random(Random random, int n, int range) {
        int[][] points = new int[n][];
        for (int i = 0; i < n; i++) points[i] = new int[] {random.nextInt(2 * range + 1) - range, random.nextInt(2 * range + 1) - range};
        return points;
    }

    public static void main(String[] args) {
        refuse(new int[][] {{1, 2}}, 0);
        refuse(new int[][] {{1, 2}}, 2);
        refuse(new int[][] {{10_001, 0}}, 1);
        refuse(new int[][] {{0, 1}, {1, 0}}, 1);

        // Examples, dry run and edge cases on the page
        check(new int[][] {{1, 3}, {-2, 2}}, 1);
        check(new int[][] {{3, 3}, {5, -1}, {-2, 4}}, 2);
        for (int k = 1; k <= 5; k++) check(new int[][] {{3, 3}, {5, -1}, {-2, 4}, {1, 2}, {0, -6}}, k);
        check(new int[][] {{0, 0}}, 1);
        check(new int[][] {{3, 4}, {0, 0}, {-1, 0}}, 3);
        check(new int[][] {{0, 1}, {1, 0}, {5, 5}}, 2);
        check(new int[][] {{1, 1}, {1, 1}, {1, 1}}, 2);
        check(new int[][] {{10_000, 10_000}, {-10_000, -10_000}, {0, 1}}, 1);
        check(new int[][] {{3, 3}, {0, 4}}, 1);
        check(new int[][] {{0, 4}, {3, 3}}, 1);
        check(new int[][] {{3, 3}, {0, 5}}, 1);
        check(new int[][] {{-5, -5}, {1, 1}}, 1);
        checkTies(new int[][] {{0, 1}, {1, 0}, {-1, 0}}, 1);

        Random random = new Random(208);
        for (int t = 0; t < 20_000; t++) {
            int n = 1 + random.nextInt(12);
            int[][] points = random(random, n, new int[] {1, 4, 10_000}[t % 3]);
            int k = 1 + random.nextInt(n);
            if (unique(points, k)) check(points, k);
            else checkTies(points, k);
        }

        // Full size: random, sorted both ways, all equal, few different points
        int n = 10_000;
        int[][] big = random(random, n, 10_000);
        int[][] near = big.clone();
        Arrays.sort(near, (a, b) -> Long.compare(distance(a), distance(b)));
        int[][] far = new int[n][], same = new int[n][], few = random(random, n, 2);
        for (int i = 0; i < n; i++) {
            far[i] = near[n - 1 - i];
            same[i] = new int[] {-10_000, 10_000};
        }
        for (int k : new int[] {1, 10, n / 2, n - 1, n}) {
            for (int[][] points : new int[][][] {big, near, far, few}) checkTies(points, k);
            check(same, k);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
