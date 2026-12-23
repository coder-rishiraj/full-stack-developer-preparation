import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Network Delay Time page (run by `npm run problems:verify`).
 * The expected answer comes from Floyd-Warshall. No rung needs smaller cases: the limits are 100 nodes and
 * 6,000 links, and Approach 1 is bounded there too (a node can improve at most 9,900 times). The input that
 * made it work hardest among those I tried is part of the tests.
 */
class Tests {
    static int cases = 0;

    static void validate(int[][] times, int n, int k) {
        if (n < 1 || n > 100 || k < 1 || k > n) throw new IllegalStateException("bad n or k");
        if (times.length < 1 || times.length > 6000) throw new IllegalStateException("bad number of links");
        boolean[][] used = new boolean[n + 1][n + 1];
        for (int[] t : times) {
            if (t.length != 3 || t[0] < 1 || t[1] < 1 || t[0] > n || t[1] > n || t[0] == t[1]) throw new IllegalStateException("bad link");
            if (t[2] < 0 || t[2] > 100) throw new IllegalStateException("bad time");
            if (used[t[0]][t[1]]) throw new IllegalStateException("two links between the same nodes");
            used[t[0]][t[1]] = true;
        }
    }

    static int brute(int[][] times, int n, int k) {
        int far = 1_000_000_000;
        int[][] d = new int[n + 1][n + 1];
        for (int i = 1; i <= n; i++) {
            Arrays.fill(d[i], far);
            d[i][i] = 0;
        }
        for (int[] t : times) d[t[0]][t[1]] = t[2];
        for (int via = 1; via <= n; via++) {
            for (int i = 1; i <= n; i++) {
                for (int j = 1; j <= n; j++) d[i][j] = Math.min(d[i][j], d[i][via] + d[via][j]);
            }
        }
        int last = 0;
        for (int j = 1; j <= n; j++) last = Math.max(last, d[k][j]);
        return last >= far / 2 ? -1 : last;
    }

    static void check(int[][] times, int n, int k) {
        validate(times, n, k);
        int want = brute(times, n, k);
        String input = Arrays.deepToString(times) + ", n = " + n + ", k = " + k;
        int got = new Solution().networkDelayTime(times, n, k);
        if (got != want) throw new AssertionError(input + ": expected " + want + " but got " + got);
        if (!input.startsWith(Arrays.deepToString(times))) throw new AssertionError("the input was changed");
        cases++;
    }

    static void check(int onPage, int[][] times, int n, int k) {
        validate(times, n, k);
        if (brute(times, n, k) != onPage) throw new IllegalStateException("the page is wrong about " + Arrays.deepToString(times));
        check(times, n, k);
    }

    static void refuse(int[][] times, int n, int k) {
        try {
            validate(times, n, k);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(times));
    }

    /** All pairs in random order, cut to m links. */
    static int[][] random(Random rnd, int n, int m, int slowest) {
        List<int[]> all = new ArrayList<>();
        for (int u = 1; u <= n; u++) {
            for (int v = 1; v <= n; v++) if (u != v) all.add(new int[] {u, v, rnd.nextInt(slowest + 1)});
        }
        Collections.shuffle(all, rnd);
        return all.subList(0, Math.min(m, all.size())).toArray(new int[0][]);
    }

    /** Links only go to higher numbers. A long hop takes longer than its short hops together, and long hops come first. */
    static int[][] nasty(int n) {
        List<int[]> links = new ArrayList<>();
        for (int u = 1; u <= n; u++) {
            for (int v = n; v > u; v--) links.add(new int[] {u, v, Math.min(100, 2 * (v - u) - 1)});
        }
        return links.toArray(new int[0][]);
    }

    public static void main(String[] args) {
        // Examples and the dry run on the page
        check(2, new int[][] {{2, 1, 1}, {2, 3, 1}, {3, 4, 1}}, 4, 2);
        check(1, new int[][] {{1, 2, 1}}, 2, 1);
        check(-1, new int[][] {{1, 2, 1}}, 2, 2);
        check(4, new int[][] {{3, 1, 6}, {3, 4, 1}, {4, 1, 2}, {1, 2, 1}, {4, 2, 7}, {2, 5, 0}}, 5, 3);
        // Edge cases of sections 3 and 7
        check(0, new int[][] {{1, 2, 0}, {2, 3, 0}}, 3, 1);
        check(-1, new int[][] {{1, 2, 5}, {2, 1, 5}, {3, 1, 1}}, 3, 1);
        check(3, new int[][] {{1, 2, 1}, {2, 3, 2}, {3, 1, 4}}, 3, 1);
        check(2, new int[][] {{1, 2, 2}, {1, 3, 2}}, 3, 1);

        refuse(new int[][] {{1, 1, 3}}, 1, 1);
        refuse(new int[][] {{1, 2, 3}, {1, 2, 4}}, 2, 1);
        refuse(new int[][] {{1, 2, 101}}, 2, 1);
        refuse(new int[][] {{1, 2, 1}}, 2, 3);
        refuse(new int[0][], 1, 1);

        Random rnd = new Random(743);
        for (int t = 0; t < 3000; t++) {
            int n = 2 + rnd.nextInt(t < 2500 ? 6 : 20);
            check(random(rnd, n, 1 + rnd.nextInt(n * (n - 1)), t % 2 == 0 ? 3 : 100), n, 1 + rnd.nextInt(n));
        }
        // The largest inputs
        int[][] chain = new int[99][];
        for (int i = 0; i < 99; i++) chain[98 - i] = new int[] {i + 1, i + 2, 100};
        check(9900, chain, 100, 1);
        check(-1, chain, 100, 2);
        for (int t = 0; t < 10; t++) {
            check(random(rnd, 78, 6000, 100), 78, 1 + rnd.nextInt(78));
            check(random(rnd, 100, 6000, 100), 100, 1 + rnd.nextInt(100));
            check(random(rnd, 100, 300, 100), 100, 1 + rnd.nextInt(100));
        }
        check(nasty(100), 100, 1);
        System.out.println("PASS " + cases + " cases");
    }
}
