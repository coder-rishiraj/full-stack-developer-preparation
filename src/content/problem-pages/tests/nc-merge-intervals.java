import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Merge Intervals page (run by `npm run problems:verify`).
 * The brute force marks every point and every gap between neighbouring points that is covered
 * (doubled coordinates) and reads the blocks off. The page returns the blocks from left to right,
 * so the order is checked too. The rung that restarts after every merge (method "mergeOnePair") is
 * cubic in the worst case and gets at most 300 intervals; the others get 10^4. The input must be
 * unchanged, and no returned row may be a row of the input.
 */
class Tests {
    static int cases = 0;
    static int maxSize = 10_000;

    static void validate(int[][] intervals) {
        if (intervals.length < 1 || intervals.length > 10_000) throw new IllegalStateException("bad n: " + intervals.length);
        for (int[] x : intervals) {
            if (x.length != 2 || x[0] < 0 || x[0] > x[1] || x[1] > 10_000) {
                throw new IllegalStateException("bad interval: " + Arrays.toString(x));
            }
        }
    }

    static int[][] brute(int[][] intervals) {
        boolean[] covered = new boolean[20_002];
        for (int[] x : intervals) Arrays.fill(covered, 2 * x[0], 2 * x[1] + 1, true);
        List<int[]> blocks = new ArrayList<>();
        for (int p = 0; p < covered.length; p++) {
            if (!covered[p]) continue;
            int q = p;
            while (covered[q + 1]) q++;
            blocks.add(new int[] {p / 2, q / 2});
            p = q;
        }
        return blocks.toArray(new int[0][]);
    }

    static int[][] check(int[][] intervals) {
        validate(intervals);
        if (intervals.length > maxSize) return null;
        int[][] want = brute(intervals);
        int[][] before = intervals.clone();
        String text = Arrays.deepToString(intervals);
        int[][] got = new Solution().merge(intervals);
        String shown = text.length() > 300 ? text.substring(0, 300) + "..." : text;
        if (!Arrays.deepEquals(got, want)) {
            String a = Arrays.deepToString(want), b = Arrays.deepToString(got);
            throw new AssertionError(shown + ": expected " + a.substring(0, Math.min(300, a.length()))
                    + " but got " + b.substring(0, Math.min(300, b.length())));
        }
        for (int[] row : got) row[1]++;          // writing to the answer must not reach the input
        for (int i = 0; i < before.length; i++) {
            if (before[i] != intervals[i]) throw new AssertionError("the input was reordered: " + shown);
        }
        if (!text.equals(Arrays.deepToString(intervals))) throw new AssertionError("the input was changed: " + shown);
        cases++;
        return want;
    }

    static void check(String expected, int[][] intervals) {
        if (!Arrays.deepToString(check(intervals)).equals(expected)) {
            throw new IllegalStateException("bad expected value for " + Arrays.deepToString(intervals));
        }
    }

    static void refuse(int[][] intervals) {
        try {
            check(intervals);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(intervals));
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("mergeOnePair")) maxSize = 300;
        }
        refuse(new int[][] {});
        refuse(new int[][] {{3, 2}});
        refuse(new int[][] {{-1, 2}});
        refuse(new int[][] {{0, 10_001}});
        refuse(new int[][] {{1, 2, 3}});

        // Examples, dry runs, edge cases and mistakes on the page
        check("[[1, 6], [8, 10], [15, 18]]", new int[][] {{1, 3}, {2, 6}, {8, 10}, {15, 18}});
        check("[[1, 5]]", new int[][] {{1, 4}, {4, 5}});
        check("[[1, 7]]", new int[][] {{4, 7}, {1, 4}});
        check("[[1, 8], [10, 12]]", new int[][] {{6, 8}, {1, 4}, {10, 12}, {2, 3}, {4, 7}});
        check("[[5, 9]]", new int[][] {{5, 9}});
        check("[[5, 5]]", new int[][] {{5, 5}});
        check("[[1, 10]]", new int[][] {{1, 10}, {2, 3}});
        check("[[1, 10]]", new int[][] {{1, 10}, {2, 3}, {4, 5}});
        check("[[1, 2], [3, 4]]", new int[][] {{3, 4}, {1, 2}});
        check("[[2, 6]]", new int[][] {{2, 6}, {2, 6}, {2, 6}});
        check("[[2, 6]]", new int[][] {{2, 3}, {2, 6}});
        check("[[0, 0], [1, 1]]", new int[][] {{0, 0}, {1, 1}});
        check("[[1, 5]]", new int[][] {{1, 5}, {5, 5}});
        check("[[0, 10000]]", new int[][] {{0, 0}, {0, 10_000}, {10_000, 10_000}});
        check("[[1, 6]]", new int[][] {{1, 2}, {5, 6}, {2, 5}});

        // Largest inputs, and smaller versions of the same shapes for the slow rung
        for (int n : new int[] {300, 10_000}) {
            int[][] points = new int[n][], chain = new int[n][], nested = new int[n][], same = new int[n][];
            for (int i = 0; i < n; i++) {
                points[i] = new int[] {i, i};
                chain[i] = new int[] {n - 1 - i, n - i};
                nested[i] = new int[] {i / 2, 10_000 - i / 2};
                same[i] = new int[] {0, 10_000};
            }
            check(points);
            check(chain);
            check(nested);
            check(same);
            int[][] half = new int[n][];
            for (int i = 0; i < n; i++) half[i] = i < n / 2 ? new int[] {i, i} : new int[] {n - 1 - i + n / 2, n - i + n / 2};
            check(half);
        }

        // Every set of up to 3 intervals with ends 0..4
        List<int[]> all = new ArrayList<>();
        for (int s = 0; s < 5; s++) for (int e = s; e < 5; e++) all.add(new int[] {s, e});
        for (int[] a : all) for (int[] b : all) {
            check(new int[][] {a.clone(), b.clone()});
            for (int[] c : all) check(new int[][] {a.clone(), b.clone(), c.clone()});
        }

        Random random = new Random(231);
        for (int t = 0; t < 2_000; t++) {
            int n = 1 + random.nextInt(12), limit = 5 + random.nextInt(40);
            int[][] x = new int[n][];
            for (int i = 0; i < n; i++) {
                int start = random.nextInt(limit);
                x[i] = new int[] {start, Math.min(10_000, start + random.nextInt(1 + random.nextInt(8)))};
            }
            check(x);
        }
        for (int t = 0; t < 6; t++) {
            int[][] x = new int[10_000 - t][];
            for (int i = 0; i < x.length; i++) {
                int start = random.nextInt(10_001);
                x[i] = new int[] {start, Math.min(10_000, start + random.nextInt(1 + t))};
            }
            Collections.shuffle(Arrays.asList(x), random);
            check(x);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
