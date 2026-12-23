import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Unique Paths II page (run by `npm run problems:verify`).
 * Small grids are compared with a walk along every path, larger ones with an exact BigInteger count that
 * goes backwards from the end. A grid whose answer is above 2 * 10^9 is not legal and is rejected; the
 * counts of other cells may be as large as they like. The input must stay as it was.
 * Slow rung: the plain recursion (method "paths") only gets grids with m + n up to 20.
 */
class Tests {
    static final BigInteger MOST = BigInteger.valueOf(2_000_000_000L);
    static int cases = 0;
    static int limit = 200;

    /** Tries every word of down and right moves. */
    static int brute(int[][] g) {
        int m = g.length, n = g[0].length, moves = m + n - 2, found = 0;
        for (int word = 0; word < 1 << moves; word++) {
            if (Integer.bitCount(word) != m - 1) continue;
            int r = 0, c = 0;
            boolean free = g[0][0] == 0;
            for (int i = 0; i < moves && free; i++) {
                if ((word >> i & 1) == 1) r++;
                else c++;
                free = g[r][c] == 0;
            }
            if (free) found++;
        }
        return found;
    }

    /** The exact number of paths, counted from each cell to the end. */
    static BigInteger exact(int[][] g) {
        int m = g.length, n = g[0].length;
        BigInteger[] below = new BigInteger[n + 1];
        Arrays.fill(below, BigInteger.ZERO);
        for (int r = m - 1; r >= 0; r--) {
            for (int c = n - 1; c >= 0; c--) {
                if (g[r][c] == 1) below[c] = BigInteger.ZERO;
                else if (r == m - 1 && c == n - 1) below[c] = BigInteger.ONE;
                else below[c] = below[c].add(below[c + 1]);
            }
        }
        return below[0];
    }

    static void check(int[][] g) {
        int m = g.length;
        if (m < 1 || m > 100 || g[0].length < 1 || g[0].length > 100) throw new IllegalStateException("bad size");
        int n = g[0].length;
        for (int[] row : g) {
            if (row.length != n) throw new IllegalStateException("rows of different length");
            for (int v : row) if (v != 0 && v != 1) throw new IllegalStateException("bad entry " + v);
        }
        BigInteger exact = exact(g);
        if (exact.compareTo(MOST) > 0) throw new IllegalStateException("the answer is too large");
        int want = exact.intValueExact();
        if (m + n <= 12 && brute(g) != want) throw new AssertionError("the two references differ");
        if (m + n > limit) return;
        int[][] copy = new int[m][];
        for (int r = 0; r < m; r++) copy[r] = g[r].clone();
        int got = new Solution().uniquePathsWithObstacles(copy);
        if (got != want) throw new AssertionError(m + " x " + n + ": expected " + want + " but got " + got);
        for (int r = 0; r < m; r++) {
            if (!Arrays.equals(copy[r], g[r])) throw new AssertionError("the input was changed");
        }
        cases++;
    }

    static void expect(int want, int[]... g) {
        if (exact(g).intValueExact() != want) throw new IllegalStateException("bad expected value " + want);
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

    static int[][] random(Random random, int m, int n, double blocked) {
        int[][] g = new int[m][n];
        for (int[] row : g) for (int c = 0; c < n; c++) row[c] = random.nextDouble() < blocked ? 1 : 0;
        return g;
    }

    /** One path to the end: along row 0 and down the last column. The rest is a large dead end. */
    static int[][] wall(int m, int n) {
        int[][] g = new int[m][n];
        for (int r = 1; r < m; r++) g[r][n - 2] = 1;
        return g;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("paths")) limit = 20;
        }
        refuse();
        refuse(new int[] {});
        refuse(new int[] {0, 0}, new int[] {0});
        refuse(new int[] {2});
        refuse(new int[101][1]);
        refuse(new int[18][18]);                            // 2,333,606,220 paths
        refuse(new int[100][100]);

        expect(2, new int[][] {{0, 0, 0}, {0, 1, 0}, {0, 0, 0}});
        expect(1, new int[][] {{0, 1}, {0, 0}});
        expect(4, new int[][] {{0, 0, 1, 0}, {0, 0, 0, 0}, {0, 1, 0, 0}});
        expect(1, new int[] {0});
        expect(0, new int[] {1});
        expect(0, new int[][] {{1, 0}, {0, 0}});
        expect(0, new int[][] {{0, 0}, {0, 1}});
        expect(0, new int[][] {{0, 0}, {1, 1}, {0, 0}});
        expect(0, new int[][] {{0, 1}, {1, 0}});
        expect(0, new int[] {0, 0, 1, 0});
        expect(1, new int[] {0, 0, 0});
        expect(1, new int[] {0}, new int[] {0});
        expect(0, new int[] {0}, new int[] {1}, new int[] {0});
        expect(1, wall(4, 6));
        expect(1, wall(19, 20));
        expect(1, wall(100, 100));
        expect(601_080_390, new int[17][17]);
        expect(1_984_829_850, new int[8][69]);
        int[][] endBlocked = new int[100][100];             // overflow everywhere, and the end is an obstacle
        endBlocked[99][99] = 1;
        expect(0, endBlocked);

        // Every grid of size 3 x 3 and 2 x 4
        for (int mask = 0; mask < 512; mask++) {
            int[][] g = new int[3][3];
            for (int i = 0; i < 9; i++) g[i / 3][i % 3] = mask >> i & 1;
            check(g);
            if (mask >= 256) continue;
            g = new int[2][4];
            for (int i = 0; i < 8; i++) g[i / 4][i % 4] = mask >> i & 1;
            check(g);
        }
        Random random = new Random(36);
        for (int t = 0; t < 300; t++) {
            check(random(random, 1 + random.nextInt(6), 1 + random.nextInt(6), random.nextDouble() * 0.5));
        }
        int large = 0;
        for (int t = 0; t < 400; t++) {
            int[][] g = random(random, 40 + random.nextInt(61), 40 + random.nextInt(61), 0.1 + random.nextDouble() * 0.3);
            if (exact(g).compareTo(MOST) > 0) continue;     // not a legal test
            check(g);
            large++;
        }
        if (large < 50) throw new IllegalStateException("too few large random cases: " + large);
        System.out.println("PASS " + cases + " cases");
    }
}
