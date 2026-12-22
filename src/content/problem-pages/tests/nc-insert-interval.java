import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Insert Interval page (run by `npm run problems:verify`).
 * The brute force marks every covered point and every covered gap between neighbouring points
 * (doubled coordinates) and reads the intervals off. No rung is slow: the slowest one sorts
 * 10^4 + 1 rows. The input and the new interval must be unchanged after the call. The answer may
 * contain rows of the input, as the page says.
 */
class Tests {
    static int cases = 0;

    static void validate(int[][] intervals, int[] added) {
        if (intervals.length > 10_000) throw new IllegalStateException("too many intervals");
        range(added);
        for (int i = 0; i < intervals.length; i++) {
            range(intervals[i]);
            if (i > 0 && intervals[i][0] <= intervals[i - 1][1]) {
                throw new IllegalStateException("not sorted, or two intervals share a point: " + Arrays.deepToString(intervals));
            }
        }
    }

    static void range(int[] x) {
        if (x.length != 2 || x[0] < 0 || x[0] > x[1] || x[1] > 100_000) {
            throw new IllegalStateException("bad interval: " + Arrays.toString(x));
        }
    }

    static int[][] brute(int[][] intervals, int[] added) {
        int last = added[1];
        for (int[] x : intervals) last = Math.max(last, x[1]);
        boolean[] covered = new boolean[2 * last + 2];
        for (int[] x : intervals) Arrays.fill(covered, 2 * x[0], 2 * x[1] + 1, true);
        Arrays.fill(covered, 2 * added[0], 2 * added[1] + 1, true);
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

    static int[][] check(int[][] intervals, int[] added) {
        validate(intervals, added);
        int[][] want = brute(intervals, added);
        int[][] before = intervals.clone();
        String text = Arrays.deepToString(intervals), extra = Arrays.toString(added);
        int[][] got = new Solution().insert(intervals, added);
        String shown = (text.length() > 300 ? text.substring(0, 300) + "..." : text) + " + " + extra;
        if (!Arrays.deepEquals(got, want)) {
            String a = Arrays.deepToString(want), b = Arrays.deepToString(got);
            throw new AssertionError(shown + ": expected " + a.substring(0, Math.min(300, a.length()))
                    + " but got " + b.substring(0, Math.min(300, b.length())));
        }
        for (int i = 0; i < before.length; i++) {
            if (before[i] != intervals[i]) throw new AssertionError("the input was reordered: " + shown);
        }
        if (!text.equals(Arrays.deepToString(intervals)) || !extra.equals(Arrays.toString(added))) {
            throw new AssertionError("the input was changed: " + shown);
        }
        cases++;
        return want;
    }

    static void check(String expected, int[][] intervals, int... added) {
        if (!Arrays.deepToString(check(intervals, added)).equals(expected)) {
            throw new IllegalStateException("bad expected value for " + Arrays.deepToString(intervals) + " + " + Arrays.toString(added));
        }
    }

    static void refuse(int[][] intervals, int... added) {
        try {
            check(intervals, added);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(intervals));
    }

    public static void main(String[] args) {
        refuse(new int[][] {{1, 2}, {2, 3}}, 5, 6);
        refuse(new int[][] {{4, 5}, {1, 2}}, 5, 6);
        refuse(new int[][] {{1, 2}}, 6, 5);
        refuse(new int[][] {{1, 100_001}}, 5, 6);
        refuse(new int[][] {{-1, 1}}, 5, 6);

        // Examples, dry runs, edge cases and mistakes on the page
        check("[[1, 5], [6, 9]]", new int[][] {{1, 3}, {6, 9}}, 2, 5);
        check("[[1, 2], [3, 10], [12, 16]]", new int[][] {{1, 2}, {3, 5}, {6, 7}, {8, 10}, {12, 16}}, 4, 8);
        check("[[5, 7]]", new int[][] {}, 5, 7);
        check("[[1, 2], [4, 5], [7, 9]]", new int[][] {{4, 5}, {7, 9}}, 1, 2);
        check("[[1, 3], [6, 9], [11, 12]]", new int[][] {{1, 3}, {6, 9}}, 11, 12);
        check("[[1, 3], [4, 5], [6, 9]]", new int[][] {{1, 3}, {6, 9}}, 4, 5);
        check("[[1, 9]]", new int[][] {{1, 3}, {6, 9}}, 3, 6);
        check("[[1, 5], [6, 9]]", new int[][] {{1, 3}, {6, 9}}, 3, 5);
        check("[[1, 10]]", new int[][] {{1, 10}}, 2, 3);
        check("[[0, 20]]", new int[][] {{1, 3}, {6, 9}}, 0, 20);
        check("[[1, 3], [5, 5], [6, 9]]", new int[][] {{1, 3}, {6, 9}}, 5, 5);
        check("[[1, 3], [6, 9]]", new int[][] {{1, 3}, {6, 9}}, 3, 3);
        check("[[0, 0], [1, 1], [2, 2]]", new int[][] {{0, 0}, {2, 2}}, 1, 1);
        check("[[1, 2], [5, 6]]", new int[][] {{1, 2}}, 5, 6);
        check("[[0, 100000]]", new int[][] {{0, 0}, {100_000, 100_000}}, 0, 100_000);

        // Largest inputs
        int n = 10_000;
        int[][] big = new int[n][];
        for (int i = 0; i < n; i++) big[i] = new int[] {10 * i + 2, 10 * i + 7};
        check(big, new int[] {0, 0});
        check(big, new int[] {0, 100_000});
        check(big, new int[] {99_999, 100_000});
        check(big, new int[] {50_000, 50_001});
        check(big, new int[] {49_997, 70_002});

        // Every valid list with ends 0..6 and every new interval in that range
        everyList(new ArrayList<>(), 0, 6);

        Random random = new Random(232);
        for (int t = 0; t < 5_000; t++) {
            int time = random.nextInt(4), size = random.nextInt(10);
            List<int[]> list = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                int end = time + random.nextInt(4);
                list.add(new int[] {time, end});
                time = end + 1 + random.nextInt(3);
            }
            int a = random.nextInt(time + 5), b = a + random.nextInt(1 + random.nextInt(time + 5));
            check(list.toArray(new int[0][]), new int[] {a, b});
        }
        for (int t = 0; t < 50; t++) {
            int a = random.nextInt(100_001), b = random.nextInt(100_001);
            check(big, new int[] {Math.min(a, b), Math.max(a, b)});
        }
        System.out.println("PASS " + cases + " cases");
    }

    static void everyList(List<int[]> list, int from, int limit) {
        for (int a = 0; a <= limit; a++) {
            for (int b = a; b <= limit; b++) check(list.toArray(new int[0][]), new int[] {a, b});
        }
        for (int s = from; s <= limit; s++) {
            for (int e = s; e <= limit; e++) {
                list.add(new int[] {s, e});
                everyList(list, e + 1, limit);
                list.remove(list.size() - 1);
            }
        }
    }
}
