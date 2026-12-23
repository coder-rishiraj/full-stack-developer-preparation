import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Max Area of Island page (run by `npm run problems:verify`).
 * Expected values come from a simple group table (quick-find). With at most 2,500 cells, even the
 * rung that measures an island once per cell can do the largest grids (25 million calls), and the
 * recursion (2,500 calls deep) runs on the default stack.
 */
class Tests {
    static int cases = 0;

    static void validate(int[][] g) {
        if (g.length < 1 || g.length > 50 || g[0].length < 1 || g[0].length > 50) throw new IllegalStateException("bad size");
        for (int[] row : g) {
            if (row.length != g[0].length) throw new IllegalStateException("not a rectangle");
            for (int v : row) if (v != 0 && v != 1) throw new IllegalStateException("bad value");
        }
    }

    static int largest(int[][] g) {
        int cols = g[0].length;
        int[] group = new int[g.length * cols];
        for (int i = 0; i < group.length; i++) {
            group[i] = -1;
            if (g[i / cols][i % cols] == 0) continue;
            group[i] = i;
            for (int j : new int[] {i >= cols ? i - cols : -1, i % cols > 0 ? i - 1 : -1}) {
                if (j < 0 || group[j] < 0 || group[j] == group[i]) continue;
                int from = group[j], to = group[i];
                for (int k = 0; k <= i; k++) if (group[k] == from) group[k] = to;
            }
        }
        int[] size = new int[group.length];
        int best = 0;
        for (int id : group) if (id >= 0) best = Math.max(best, ++size[id]);
        return best;
    }

    static void check(int[][] g) {
        validate(g);
        int want = largest(g);
        int[][] copy = new int[g.length][];
        for (int r = 0; r < g.length; r++) copy[r] = g[r].clone();
        int got = new Solution().maxAreaOfIsland(copy);
        if (got != want) throw new AssertionError((g.length < 10 ? Arrays.deepToString(g) : "large grid") + ": expected " + want + " but got " + got);
        if (!Arrays.deepEquals(copy, g)) throw new AssertionError("the grid was changed");
        cases++;
    }

    static void check(int want, int[][] g) {
        if (largest(g) != want) throw new IllegalStateException("bad expected value " + want);
        check(g);
    }

    static void refuse(int[][] g) {
        try {
            check(g);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        refuse(new int[51][1]);
        refuse(new int[1][51]);
        refuse(new int[][] {{2}});
        refuse(new int[][] {{1, 1}, {1}});

        check(6, new int[][] {
            {0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0}, {0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 0, 0, 0},
            {0, 1, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 1, 0, 0, 1, 1, 0, 0, 1, 0, 1, 0, 0},
            {0, 1, 0, 0, 1, 1, 0, 0, 1, 1, 1, 0, 0}, {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 0, 0, 0}, {0, 0, 0, 0, 0, 0, 0, 1, 1, 0, 0, 0, 0}});
        check(0, new int[][] {{0, 0, 0, 0, 0, 0, 0, 0}});
        check(4, new int[][] {{0, 1, 0, 0}, {1, 1, 0, 1}, {0, 1, 0, 1}});
        check(0, new int[][] {{0, 0}});
        check(1, new int[][] {{1}});
        check(2, new int[][] {{1, 1}});
        check(6, new int[][] {{1, 1, 1}, {1, 1, 1}});
        check(1, new int[][] {{1, 0}, {0, 1}});
        check(4, new int[][] {{1, 1}, {1, 1}});

        int[][] full = new int[50][50], corridor = new int[49][50];
        for (int[] row : full) Arrays.fill(row, 1);
        for (int r = 0; r < 49; r++) for (int c = 0; c < 50; c++) corridor[r][c] = r % 2 == 0 || c == (r % 4 == 1 ? 49 : 0) ? 1 : 0;
        check(2500, full);
        check(25 * 50 + 24, corridor);

        Random random = new Random(29);
        for (int t = 0; t < 3000; t++) check(grid(random, 1 + random.nextInt(9), 1 + random.nextInt(9), random.nextDouble()));
        for (int t = 0; t < 12; t++) check(grid(random, 50, 50, 0.4 + 0.04 * t));
        System.out.println("PASS " + cases + " cases");
    }

    static int[][] grid(Random random, int rows, int cols, double share) {
        int[][] g = new int[rows][cols];
        for (int[] row : g) for (int c = 0; c < cols; c++) row[c] = random.nextDouble() < share ? 1 : 0;
        return g;
    }
}
