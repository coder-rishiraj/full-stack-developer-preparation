import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Minimum Path Sum page (run by `npm run problems:verify`).
 * Small grids are compared with a walk along every path, larger ones with repeated relaxation of all
 * cells until nothing changes. The input must stay as it was, except for the version that writes into
 * the grid on purpose (method "sumInPlace").
 * Slow rung: the plain recursion (method "cheapest") only gets grids with m + n up to 20.
 */
class Tests {
    static int cases = 0;
    static int limit = 400;
    static boolean mayChange = false;

    /** The smallest sum over every word of down and right moves. */
    static int brute(int[][] g) {
        int m = g.length, n = g[0].length, moves = m + n - 2, best = Integer.MAX_VALUE;
        for (int word = 0; word < 1 << moves; word++) {
            if (Integer.bitCount(word) != m - 1) continue;
            int r = 0, c = 0, sum = g[0][0];
            for (int i = 0; i < moves; i++) {
                if ((word >> i & 1) == 1) r++;
                else c++;
                sum += g[r][c];
            }
            best = Math.min(best, sum);
        }
        return best;
    }

    /** Offers each cell's sum to its right and lower neighbour, until no sum gets smaller. */
    static int relax(int[][] g) {
        int m = g.length, n = g[0].length;
        long[][] sum = new long[m][n];
        for (long[] row : sum) Arrays.fill(row, 1L << 40);
        sum[0][0] = g[0][0];
        for (boolean changed = true; changed; ) {
            changed = false;
            for (int r = 0; r < m; r++) {
                for (int c = 0; c < n; c++) {
                    if (r + 1 < m && sum[r][c] + g[r + 1][c] < sum[r + 1][c]) {
                        sum[r + 1][c] = sum[r][c] + g[r + 1][c];
                        changed = true;
                    }
                    if (c + 1 < n && sum[r][c] + g[r][c + 1] < sum[r][c + 1]) {
                        sum[r][c + 1] = sum[r][c] + g[r][c + 1];
                        changed = true;
                    }
                }
            }
        }
        return (int) sum[m - 1][n - 1];
    }

    static void check(int[][] g) {
        int m = g.length;
        if (m < 1 || m > 200 || g[0].length < 1 || g[0].length > 200) throw new IllegalStateException("bad size");
        int n = g[0].length;
        for (int[] row : g) {
            if (row.length != n) throw new IllegalStateException("rows of different length");
            for (int v : row) if (v < 0 || v > 200) throw new IllegalStateException("bad value " + v);
        }
        int want = relax(g);
        if (m + n <= 12 && brute(g) != want) throw new AssertionError("the two references differ");
        if (m + n > limit) return;
        int[][] copy = new int[m][];
        for (int r = 0; r < m; r++) copy[r] = g[r].clone();
        int got = new Solution().minPathSum(copy);
        if (got != want) throw new AssertionError(m + " x " + n + ": expected " + want + " but got " + got);
        for (int r = 0; r < m && !mayChange; r++) {
            if (!Arrays.equals(copy[r], g[r])) throw new AssertionError("the input was changed");
        }
        cases++;
    }

    static void expect(int want, int[]... g) {
        if (relax(g) != want) throw new IllegalStateException("bad expected value " + want);
        check(g);
    }

    static void refuse(int[]... g) {
        try {
            check(g);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] random(Random random, int m, int n, int most) {
        int[][] g = new int[m][n];
        for (int[] row : g) for (int c = 0; c < n; c++) row[c] = random.nextInt(most + 1);
        return g;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("cheapest")) limit = 20;
            if (m.getName().equals("sumInPlace")) mayChange = true;
        }
        refuse();
        refuse(new int[] {});
        refuse(new int[] {1, 2}, new int[] {3});
        refuse(new int[] {-1});
        refuse(new int[] {201});
        refuse(new int[201][1]);

        expect(7, new int[][] {{1, 3, 1}, {1, 5, 1}, {4, 2, 1}});
        expect(12, new int[][] {{1, 2, 3}, {4, 5, 6}});
        expect(5, new int[] {5});
        expect(0, new int[] {0});
        expect(7, new int[] {2, 0, 5});
        expect(7, new int[] {2}, new int[] {0}, new int[] {5});
        expect(0, new int[2][3]);
        expect(0, new int[10][10]);
        expect(15, new int[][] {{1, 9, 1, 1, 1}, {1, 9, 1, 9, 1}, {1, 1, 1, 9, 1}});

        Random random = new Random(36);
        for (int t = 0; t < 400; t++) {
            check(random(random, 1 + random.nextInt(6), 1 + random.nextInt(6), t % 2 == 0 ? 3 : 200));
        }
        for (int t = 0; t < 40; t++) check(random(random, 1 + random.nextInt(60), 1 + random.nextInt(60), 200));
        check(random(random, 1, 200, 200));
        check(random(random, 200, 1, 200));
        check(random(random, 200, 200, 200));
        check(random(random, 200, 200, 1));
        expect(0, new int[200][200]);
        int[][] most = new int[200][200];
        for (int[] row : most) Arrays.fill(row, 200);
        expect(79_800, most);
        System.out.println("PASS " + cases + " cases");
    }
}
