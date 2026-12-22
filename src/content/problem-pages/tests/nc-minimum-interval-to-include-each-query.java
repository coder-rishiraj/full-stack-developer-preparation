import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;
import java.util.TreeMap;

/**
 * Tests for every "class Solution" on the Minimum Interval to Include Each Query page (run by
 * `npm run problems:verify`). Small inputs are compared with a table of the best size at every point, large ones
 * with a sweep that keeps the open sizes in a counted TreeMap. The two rungs that look at every interval for every
 * query (methods "smallestAround" and "firstAround") get at most 3000 of each; the others get the full 100,000.
 */
class Tests {
    static final int N = 100_000, MAX = 10_000_000;
    static int cases = 0;
    static boolean slow = false;

    static void requireValid(int[][] intervals, int[] queries) {
        boolean ok = intervals.length >= 1 && intervals.length <= N && queries.length >= 1 && queries.length <= N;
        for (int[] i : intervals) ok &= i.length == 2 && 1 <= i[0] && i[0] <= i[1] && i[1] <= MAX;
        for (int x : queries) ok &= 1 <= x && x <= MAX;
        if (!ok) throw new IllegalStateException("bad test case");
    }

    static void refuse(int[][] intervals, int[] queries) {
        try {
            requireValid(intervals, queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(intervals));
    }

    /** Paints every interval point by point. Only for small numbers. */
    static int[] byTable(int[][] intervals, int[] queries, int max) {
        int[] best = new int[max + 1];
        Arrays.fill(best, -1);
        for (int[] i : intervals) {
            int points = 0;
            for (int x = i[0]; x <= i[1]; x++) points++;
            for (int x = i[0]; x <= i[1]; x++) best[x] = best[x] == -1 ? points : Math.min(best[x], points);
        }
        int[] want = new int[queries.length];
        for (int j = 0; j < want.length; j++) want[j] = best[queries[j]];
        return want;
    }

    /** Events in order of position: open, ask, close. */
    static int[] bySweep(int[][] intervals, int[] queries) {
        int[][] events = new int[2 * intervals.length + queries.length][];
        int at = 0;
        for (int[] i : intervals) {
            events[at++] = new int[] {i[0], 0, i[1] - i[0] + 1};
            events[at++] = new int[] {i[1], 2, i[1] - i[0] + 1};
        }
        for (int j = 0; j < queries.length; j++) events[at++] = new int[] {queries[j], 1, j};
        Arrays.sort(events, (a, b) -> a[0] != b[0] ? a[0] - b[0] : a[1] - b[1]);
        TreeMap<Integer, Integer> open = new TreeMap<>();
        int[] want = new int[queries.length];
        for (int[] e : events) {
            if (e[1] == 0) open.merge(e[2], 1, Integer::sum);
            else if (e[1] == 1) want[e[2]] = open.isEmpty() ? -1 : open.firstKey();
            else if (open.merge(e[2], -1, Integer::sum) == 0) open.remove(e[2]);
        }
        return want;
    }

    static void check(int[][] intervals, int[] queries, int... want) {
        requireValid(intervals, queries);
        if (slow && Math.max(intervals.length, queries.length) > 3000) return;
        if (!Arrays.equals(want, bySweep(intervals, queries))) throw new IllegalStateException("the references differ");
        int[][] given = new int[intervals.length][];
        for (int i = 0; i < given.length; i++) given[i] = intervals[i].clone();
        int[] asked = queries.clone();
        int[] got = new Solution().minInterval(given, asked);
        String name = intervals.length + queries.length > 24 ? intervals.length + " intervals, " + queries.length + " queries"
                : Arrays.deepToString(intervals) + ", " + Arrays.toString(queries);
        if (!Arrays.equals(got, want)) {
            throw new AssertionError(name + ": " + (want.length > 24 ? "wrong answer" : "expected " + Arrays.toString(want)
                    + " but got " + Arrays.toString(got)));
        }
        if (!Arrays.deepEquals(given, intervals) || !Arrays.equals(asked, queries)) {
            throw new AssertionError(name + ": the input was changed");
        }
        cases++;
    }

    static int[] list(int... values) {
        return values;
    }

    static int[][] intervals(Random random, int n, int max, int longest) {
        int[][] all = new int[n][];
        for (int i = 0; i < n; i++) {
            int left = 1 + random.nextInt(max);
            all[i] = new int[] {left, Math.min(max, left + random.nextInt(longest))};
        }
        return all;
    }

    static int[] points(Random random, int q, int max) {
        int[] all = new int[q];
        for (int j = 0; j < q; j++) all[j] = 1 + random.nextInt(max);
        return all;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("smallestAround") || m.getName().equals("firstAround")) slow = true;
        }
        refuse(new int[][] {}, list(1));
        refuse(new int[][] {{1, 2}}, list());
        refuse(new int[][] {{3, 2}}, list(1));
        refuse(new int[][] {{0, 2}}, list(1));
        refuse(new int[][] {{1, MAX + 1}}, list(1));
        refuse(new int[][] {{1, 2}}, list(0));
        refuse(new int[][] {{1, 2}}, list(MAX + 1));

        // Examples, dry run, edge cases, traces and mistakes on the page
        check(new int[][] {{1, 4}, {2, 4}, {3, 6}, {4, 4}}, list(2, 3, 4, 5), 3, 3, 1, 4);
        check(new int[][] {{2, 3}, {2, 5}, {1, 8}, {20, 25}}, list(2, 19, 5, 22), 2, -1, 4, 6);
        check(new int[][] {{5, 8}, {1, 9}, {2, 6}, {4, 5}, {12, 14}}, list(7, 5, 10, 2, 5), 4, 2, -1, 5, 2);
        check(new int[][] {{7, 7}}, list(7), 1);
        check(new int[][] {{3, 6}}, list(2, 3, 6, 7), -1, 4, 4, -1);
        check(new int[][] {{1, 5}, {3, 9}}, list(4, 4, 4), 5, 5, 5);
        check(new int[][] {{1, 5}, {3, 7}}, list(6, 4, 2), 5, 5, 5);
        check(new int[][] {{1, 10}, {2, 3}}, list(5), 10);
        check(new int[][] {{8, 9}, {8, 9}}, list(1, 20), -1, -1);
        check(new int[][] {{1, MAX}, {MAX, MAX}}, list(1, MAX), MAX, 1);

        Random random = new Random(1851);
        for (int t = 0; t < 6000; t++) {
            int max = 1 + random.nextInt(25);
            int[][] some = intervals(random, 1 + random.nextInt(9), max, 1 + random.nextInt(max));
            int[] asked = points(random, 1 + random.nextInt(9), max);
            check(some, asked, byTable(some, asked, max));
        }
        for (int n : new int[] {3000, N}) {
            int[][] onion = new int[n][], wide = new int[n][], stairs = new int[n][];
            int[] middle = new int[n], late = new int[n], each = new int[n];
            for (int i = 0; i < n; i++) {
                onion[i] = new int[] {i + 1, MAX - i};           // all contain the middle
                wide[i] = new int[] {1 + i % 7, MAX - 100 + i % 50};
                stairs[i] = new int[] {i + 1, i + n};
                middle[i] = MAX / 2;
                late[i] = MAX - i % 60;
                each[i] = n - i;
            }
            int[] want = new int[n];
            Arrays.fill(want, MAX - 2 * (n - 1));
            check(onion, middle, want);
            Arrays.fill(want, n);
            check(stairs, each, want);
            check(onion, each, bySweep(onion, each));
            check(wide, late, bySweep(wide, late));
            for (int longest : new int[] {5, 1000, MAX}) {
                int[][] some = intervals(random, n, MAX, longest);
                int[] asked = points(random, n, MAX);
                check(some, asked, bySweep(some, asked));
            }
            int[][] dense = intervals(random, n, 2000, 300);
            int[] asked = points(random, n, 2000);
            check(dense, asked, byTable(dense, asked, 2000));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
