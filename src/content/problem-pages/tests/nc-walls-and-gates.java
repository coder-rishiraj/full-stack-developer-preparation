import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Walls And Gates page (run by `npm run problems:verify`).
 * The limits are those of NeetCode's Islands and Treasure. Expected grids come from sweeps over all
 * cells in a second grid, until nothing changes. The grid must be changed in place, and the outer
 * array must keep its rows. Two of the 100 x 100 grids cost the search from every land cell (method
 * "nearest") the most steps, up to about 10^8, so that rung skips them.
 */
class Tests {
    static final int LAND = Integer.MAX_VALUE;
    static int cases = 0;
    static boolean slow = false;

    static void validate(int[][] grid) {
        if (grid.length < 1 || grid.length > 100) throw new IllegalStateException("bad number of rows");
        for (int[] row : grid) {
            if (row.length < 1 || row.length > 100 || row.length != grid[0].length) throw new IllegalStateException("bad row length");
            for (int x : row) {
                if (x != -1 && x != 0 && x != LAND) throw new IllegalStateException("bad cell: " + x);
            }
        }
    }

    static int[][] brute(int[][] grid) {
        int rows = grid.length, cols = grid[0].length;
        int[][] best = new int[rows][];
        for (int r = 0; r < rows; r++) best[r] = grid[r].clone();
        for (boolean changed = true; changed; ) {
            changed = false;
            for (int i = 0; i < 2 * rows * cols; i++) {              // forwards, then backwards
                int cell = i < rows * cols ? i : 2 * rows * cols - 1 - i, r = cell / cols, c = cell % cols;
                if (best[r][c] == -1) continue;
                int near = LAND;
                if (r > 0 && best[r - 1][c] != -1) near = Math.min(near, best[r - 1][c]);
                if (c > 0 && best[r][c - 1] != -1) near = Math.min(near, best[r][c - 1]);
                if (r + 1 < rows && best[r + 1][c] != -1) near = Math.min(near, best[r + 1][c]);
                if (c + 1 < cols && best[r][c + 1] != -1) near = Math.min(near, best[r][c + 1]);
                if (near != LAND && near + 1 < best[r][c]) {
                    best[r][c] = near + 1;
                    changed = true;
                }
            }
        }
        return best;
    }

    static int[][] check(int[][] grid) {
        validate(grid);
        int[][] want = brute(grid), rows = grid.clone();
        String input = Arrays.deepToString(grid);
        new Solution().islandsAndTreasure(grid);
        if (!Arrays.deepEquals(grid, want)) {
            throw new AssertionError(input.substring(0, Math.min(400, input.length())) + " became " + Arrays.deepToString(grid).substring(0, Math.min(400, input.length())));
        }
        for (int r = 0; r < rows.length; r++) {
            if (grid[r] != rows[r]) throw new AssertionError("a row was replaced: " + input);
        }
        cases++;
        return grid;
    }

    /** A case whose result is written on the page. */
    static void check(int[][] onPage, int[][] grid) {
        if (!Arrays.deepEquals(brute(grid), onPage)) throw new IllegalStateException("the page is wrong about " + Arrays.deepToString(grid));
        check(grid);
    }

    static void refuse(int[][] grid) {
        try {
            check(grid);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(grid));
    }

    static int[][] filled(int rows, int cols) {
        int[][] grid = new int[rows][cols];
        for (int[] row : grid) Arrays.fill(row, LAND);
        return grid;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("nearest")) slow = true;
        }
        int M = LAND;
        refuse(new int[0][0]);
        refuse(new int[][] {{0, 1}});
        refuse(new int[][] {{0, M}, {M}});
        refuse(new int[101][1]);

        // Examples, dry runs and edge cases on the page
        check(new int[][] {{3, -1, 0, 1}, {2, 2, 1, -1}, {1, -1, 2, -1}, {0, -1, 3, 4}},
                new int[][] {{M, -1, 0, M}, {M, M, M, -1}, {M, -1, M, -1}, {0, -1, M, M}});
        check(new int[][] {{0, -1}, {1, 2}}, new int[][] {{0, -1}, {M, M}});
        check(new int[][] {{0, 1, 2}, {1, -1, 1}, {2, 1, 0}}, new int[][] {{0, M, M}, {M, -1, M}, {M, M, 0}});
        check(new int[][] {{0}}, new int[][] {{0}});
        check(new int[][] {{-1}}, new int[][] {{-1}});
        check(new int[][] {{M}}, new int[][] {{M}});
        check(new int[][] {{M, M}, {M, M}}, new int[][] {{M, M}, {M, M}});
        check(new int[][] {{0, -1, M}}, new int[][] {{0, -1, M}});
        check(new int[][] {{0, 0}, {0, 0}}, new int[][] {{0, 0}, {0, 0}});
        check(new int[][] {{0, 1, 2, 3, 4}}, new int[][] {{0, M, M, M, M}});
        check(new int[][] {{0, 1, 2, 1, 0}}, new int[][] {{0, M, M, M, 0}});

        // Random grids
        Random random = new Random(286);
        for (int t = 0; t < 3000; t++) {
            int[][] grid = filled(1 + random.nextInt(8), 1 + random.nextInt(8));
            int water = random.nextInt(60), treasure = random.nextInt(25);
            for (int[] row : grid) {
                for (int c = 0; c < row.length; c++) {
                    if (random.nextInt(100) < water) row[c] = -1;
                    else if (random.nextInt(100) < treasure) row[c] = 0;
                }
            }
            check(grid);
        }

        // 100 x 100: one treasure in a corner, in the middle, none, only treasures, a snake
        int[][] corner = filled(100, 100);
        corner[0][0] = 0;
        check(corner);
        if (!slow) {
            int[][] last = filled(100, 100);
            last[99][99] = 0;
            check(last);
            check(filled(100, 100));
        }
        int[][] middle = filled(100, 100);
        middle[50][50] = 0;
        check(middle);
        check(new int[100][100]);
        int[][] snake = filled(100, 100);
        for (int r = 1; r < 100; r += 2) {
            Arrays.fill(snake[r], -1);
            snake[r][r % 4 == 1 ? 99 : 0] = LAND;
        }
        snake[0][0] = 0;
        if (check(snake)[98][99] != 4949) throw new IllegalStateException("snake: " + snake[98][99] + " " + snake[98][0]);
        System.out.println("PASS " + cases + " cases");
    }
}
