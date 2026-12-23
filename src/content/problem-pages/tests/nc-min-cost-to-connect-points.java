import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Min Cost to Connect Points page (run by `npm run problems:verify`).
 * The expected answer comes from Boruvka's algorithm, which no solution on the page uses. For at most 6 points it
 * is compared with a search over all trees (every Pruefer code).
 * Slow rung: Approach 1 compares about n^3 / 6 pairs, 167 million for 1,000 points. That is a fraction of a second
 * per case, so all solutions run on all cases, and there are only six cases with 1,000 points.
 */
class Tests {
    static int cases = 0;

    static void validate(int[][] points) {
        if (points.length < 1 || points.length > 1000) throw new IllegalStateException("bad number of points");
        Set<String> used = new HashSet<>();
        for (int[] p : points) {
            if (p.length != 2 || Math.abs(p[0]) > 1_000_000 || Math.abs(p[1]) > 1_000_000) throw new IllegalStateException("bad point");
            if (!used.add(p[0] + "," + p[1])) throw new IllegalStateException("the same point twice");
        }
    }

    static long dist(int[][] pts, int i, int j) {
        return Math.abs((long) pts[i][0] - pts[j][0]) + Math.abs((long) pts[i][1] - pts[j][1]);
    }

    /** Every group picks its shortest way out, until one group is left. Ties are decided by the pair's number. */
    static long boruvka(int[][] pts) {
        int n = pts.length, groups = n;
        int[] group = new int[n];
        for (int i = 0; i < n; i++) group[i] = i;
        long total = 0;
        while (groups > 1) {
            long[] key = new long[n];
            Arrays.fill(key, Long.MAX_VALUE);
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    if (group[i] == group[j]) continue;
                    long k = dist(pts, i, j) * 1_000_000 + i * 1000L + j;
                    key[group[i]] = Math.min(key[group[i]], k);
                    key[group[j]] = Math.min(key[group[j]], k);
                }
            }
            for (int g = 0; g < n; g++) {
                if (key[g] == Long.MAX_VALUE) continue;
                int x = group[(int) (key[g] / 1000 % 1000)], y = group[(int) (key[g] % 1000)];
                if (x == y) continue;
                total += key[g] / 1_000_000;
                for (int i = 0; i < n; i++) if (group[i] == y) group[i] = x;
                groups--;
            }
        }
        return total;
    }

    /** Every tree on n points belongs to one code of n - 2 numbers. */
    static long allTrees(int[][] pts) {
        int n = pts.length;
        if (n == 1) return 0;
        long best = Long.MAX_VALUE;
        int codes = 1;
        for (int i = 0; i < n - 2; i++) codes *= n;
        for (int c = 0; c < codes; c++) {
            int[] code = new int[n - 2], degree = new int[n];
            Arrays.fill(degree, 1);
            for (int i = 0, x = c; i < n - 2; i++, x /= n) degree[code[i] = x % n]++;
            long sum = 0;
            for (int v : code) {
                int leaf = 0;
                while (degree[leaf] != 1) leaf++;
                sum += dist(pts, leaf, v);
                degree[leaf]--;
                degree[v]--;
            }
            int a = 0;
            while (degree[a] != 1) a++;
            int b = a + 1;
            while (degree[b] != 1) b++;
            best = Math.min(best, sum + dist(pts, a, b));
        }
        return best;
    }

    static void check(long onPage, int[][] points) {
        validate(points);
        long want = boruvka(points);
        if (onPage >= 0 && onPage != want) throw new IllegalStateException("wrong expectation: " + onPage + ", not " + want);
        if (points.length <= 6 && allTrees(points) != want) throw new IllegalStateException("the two test methods disagree");
        if (want > Integer.MAX_VALUE) throw new IllegalStateException("does not fit into int");
        String before = Arrays.deepToString(points);
        int got = new Solution().minCostConnectPoints(points);
        if (got != want) throw new AssertionError((points.length < 12 ? before : points.length + " points") + ": expected " + want + ", got " + got);
        if (!before.equals(Arrays.deepToString(points))) throw new AssertionError("the input was changed");
        cases++;
    }

    static void refuse(int[][] points) {
        try {
            validate(points);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] random(Random rnd, int n, int reach) {
        Set<Long> used = new HashSet<>();
        int[][] pts = new int[n][];
        for (int i = 0; i < n; ) {
            int x = rnd.nextInt(2 * reach + 1) - reach, y = rnd.nextInt(2 * reach + 1) - reach;
            if (used.add(x * 10_000_000L + y)) pts[i++] = new int[] {x, y};
        }
        return pts;
    }

    public static void main(String[] args) {
        // Examples and the dry run on the page
        check(20, new int[][] {{0, 0}, {2, 2}, {3, 10}, {5, 2}, {7, 0}});
        check(18, new int[][] {{3, 12}, {-2, 5}, {-4, 1}});
        check(3, new int[][] {{0, 0}, {0, 1}, {1, 0}, {1, 1}});
        // Edge cases of sections 3 and 7
        check(0, new int[][] {{5, -5}});
        check(4_000_000, new int[][] {{-1_000_000, -1_000_000}, {1_000_000, 1_000_000}});
        check(10, new int[][] {{0, 0}, {10, 0}, {4, 0}, {7, 0}});
        check(12, new int[][] {{0, 0}, {1, 0}, {10, 0}, {11, 0}, {10, 1}});
        check(8, new int[][] {{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}});

        refuse(new int[0][]);
        refuse(new int[][] {{1, 1}, {1, 1}});
        refuse(new int[][] {{1_000_001, 0}});
        refuse(new int[1001][2]);

        Random rnd = new Random(1584);
        for (int t = 0; t < 1500; t++) check(-1, random(rnd, 1 + rnd.nextInt(6), t % 2 == 0 ? 2 : 1_000_000));
        for (int t = 0; t < 200; t++) check(-1, random(rnd, 7 + rnd.nextInt(40), t % 2 == 0 ? 5 : 1000));

        // 1,000 points
        int[][] line = new int[1000][], grid = new int[1000][];
        for (int i = 0; i < 1000; i++) {
            line[i] = new int[] {(i * 7 % 1000) * 2000 - 1_000_000, 0};
            grid[i] = new int[] {i % 32 * 64_516 - 1_000_000, i / 32 * 64_516 - 1_000_000};
        }
        check(999 * 2000, line);
        check(999 * 64_516, grid);
        for (int reach : new int[] {1_000_000, 1_000_000, 20, 1000}) check(-1, random(rnd, 1000, reach));
        System.out.println("PASS " + cases + " cases");
    }
}
