import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Non Overlapping Intervals page (run by
 * `npm run problems:verify`). Small answers are compared with a brute force over all subsets as bit
 * masks. Large answers are known from how the input was built, or compared with a DP over the
 * times (most[t] = most intervals that end by time t). Slow rungs are capped: the recursion (method "keepMost")
 * needs up to 2^n calls and gets at most 18 intervals, the quadratic DP (method "longestChain")
 * gets at most 6,000 (about 1.8 * 10^7 pairs). The others get 10^5. The input must be unchanged.
 */
class Tests {
    static final int LIMIT = 50_000;
    static int cases = 0;
    static int maxSize = 100_000;

    static void validate(int[][] intervals) {
        if (intervals.length < 1 || intervals.length > 100_000) throw new IllegalStateException("bad n: " + intervals.length);
        for (int[] x : intervals) {
            if (x.length != 2 || x[0] < -LIMIT || x[0] >= x[1] || x[1] > LIMIT) {
                throw new IllegalStateException("bad interval: " + Arrays.toString(x));
            }
        }
    }

    static int brute(int[][] x) {
        int n = x.length, best = 0;
        int[] clash = new int[n];                // clash[i]: bit mask of the intervals that overlap i
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (i != j && Math.max(x[i][0], x[j][0]) < Math.min(x[i][1], x[j][1])) clash[i] |= 1 << j;
            }
        }
        for (int mask = 0; mask < 1 << n; mask++) {
            boolean ok = true;
            for (int i = 0; i < n && ok; i++) ok = (mask >> i & 1) == 0 || (mask & clash[i]) == 0;
            if (ok) best = Math.max(best, Integer.bitCount(mask));
        }
        return n - best;
    }

    static int byTime(int[][] x) {
        int[] latest = new int[2 * LIMIT + 1];   // latest start among the intervals ending at each time
        Arrays.fill(latest, -1);
        for (int[] y : x) latest[y[1] + LIMIT] = Math.max(latest[y[1] + LIMIT], y[0] + LIMIT);
        int[] most = new int[2 * LIMIT + 1];
        for (int t = 1; t <= 2 * LIMIT; t++) {
            most[t] = most[t - 1];
            if (latest[t] >= 0) most[t] = Math.max(most[t], most[latest[t]] + 1);
        }
        return x.length - most[2 * LIMIT];
    }

    static int check(int[][] intervals) {
        validate(intervals);
        int want = byTime(intervals);
        if (intervals.length <= 10 && brute(intervals) != want) throw new IllegalStateException("the brute forces disagree");
        if (intervals.length > maxSize) return want;
        int[][] before = intervals.clone();
        String text = Arrays.deepToString(intervals);
        int got = new Solution().eraseOverlapIntervals(intervals);
        String shown = text.length() > 300 ? text.substring(0, 300) + "..." : text;
        if (got != want) throw new AssertionError(shown + ": expected " + want + " but got " + got);
        for (int i = 0; i < before.length; i++) {
            if (before[i] != intervals[i]) throw new AssertionError("the input was reordered: " + shown);
        }
        if (!text.equals(Arrays.deepToString(intervals))) throw new AssertionError("the input was changed: " + shown);
        cases++;
        return want;
    }

    static void check(int expected, int[][] intervals) {
        if (check(intervals) != expected) throw new IllegalStateException("bad expected value " + expected);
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
            if (m.getName().equals("keepMost")) maxSize = 18;
            if (m.getName().equals("longestChain")) maxSize = 6_000;
        }
        refuse(new int[][] {});
        refuse(new int[][] {{2, 2}});
        refuse(new int[][] {{3, 2}});
        refuse(new int[][] {{-50_001, 2}});
        refuse(new int[][] {{0, 50_001}});

        // Examples, dry runs, edge cases and mistakes on the page
        check(1, new int[][] {{1, 2}, {2, 3}, {3, 4}, {1, 3}});
        check(2, new int[][] {{1, 2}, {1, 2}, {1, 2}});
        check(0, new int[][] {{1, 2}, {2, 3}});
        check(2, new int[][] {{5, 9}, {1, 8}, {7, 10}, {2, 4}, {4, 6}});
        check(1, new int[][] {{1, 5}, {2, 3}, {4, 6}});
        check(1, new int[][] {{1, 100}, {2, 3}, {4, 5}});
        check(1, new int[][] {{1, 5}, {4, 7}, {6, 10}});
        check(0, new int[][] {{3, 8}});
        check(0, new int[][] {{-5, -1}});
        check(0, new int[][] {{-3, -1}, {-1, 2}});
        check(1, new int[][] {{1, 10}, {3, 4}});
        check(1, new int[][] {{1, 4}, {1, 2}, {2, 4}});
        check(0, new int[][] {{-50_000, 50_000}});
        check(1, new int[][] {{-50_000, 50_000}, {-50_000, -49_999}, {49_999, 50_000}});

        // The largest sizes each rung can finish: a chain, copies, nested and random ones
        for (int n : new int[] {18, 6_000, 100_000}) {
            int[][] chain = new int[n][], same = new int[n][], nested = new int[n][];
            for (int i = 0; i < n; i++) {
                chain[i] = new int[] {i - n / 2, i - n / 2 + 1};
                same[i] = new int[] {-LIMIT, LIMIT};
                nested[i] = new int[] {-1 - i % LIMIT, 1 + i % LIMIT};
            }
            check(0, chain);
            Collections.reverse(Arrays.asList(chain));
            check(0, chain);
            check(n - 1, same);
            check(n - 1, nested);
            Random random = new Random(n);
            for (int width : new int[] {3, 300, 60_000}) {
                int[][] x = new int[n][];
                for (int i = 0; i < n; i++) {
                    int start = random.nextInt(2 * LIMIT) - LIMIT;
                    x[i] = new int[] {start, Math.min(LIMIT, start + 1 + random.nextInt(width))};
                }
                check(x);
            }
        }

        // Every set of up to 3 intervals with ends 0..4
        List<int[]> all = new ArrayList<>();
        for (int s = 0; s < 5; s++) for (int e = s + 1; e < 5; e++) all.add(new int[] {s, e});
        for (int[] a : all) for (int[] b : all) {
            check(new int[][] {a.clone(), b.clone()});
            for (int[] c : all) check(new int[][] {a.clone(), b.clone(), c.clone()});
        }

        Random random = new Random(230);
        for (int t = 0; t < 2_000; t++) {
            int n = 1 + random.nextInt(10), limit = 4 + random.nextInt(16);
            int[][] x = new int[n][];
            for (int i = 0; i < n; i++) {
                int start = random.nextInt(limit) - limit / 2;
                x[i] = new int[] {start, start + 1 + random.nextInt(1 + random.nextInt(limit))};
            }
            check(x);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
