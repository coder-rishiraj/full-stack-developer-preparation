import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Rotting Oranges page (run by `npm run problems:verify`).
 * The expected answer comes from distances: for every pair of cells the fewest steps over oranges
 * (Floyd-Warshall on at most 100 cells), then the largest distance from a fresh orange to its nearest
 * rotten one. No rung needs smaller cases, since the grid has at most 100 cells.
 */
class Tests {
    static int cases = 0;

    static void validate(int[][] grid) {
        if (grid.length < 1 || grid.length > 10) throw new IllegalStateException("bad number of rows");
        for (int[] row : grid) {
            if (row.length < 1 || row.length > 10 || row.length != grid[0].length) throw new IllegalStateException("bad row length");
            for (int x : row) {
                if (x < 0 || x > 2) throw new IllegalStateException("bad cell: " + x);
            }
        }
    }

    static int brute(int[][] grid) {
        int cols = grid[0].length, cells = grid.length * cols, far = 1000;
        int[][] d = new int[cells][cells];
        for (int a = 0; a < cells; a++) {
            for (int b = 0; b < cells; b++) {
                int apart = Math.abs(a / cols - b / cols) + Math.abs(a % cols - b % cols);
                boolean oranges = grid[a / cols][a % cols] != 0 && grid[b / cols][b % cols] != 0;
                d[a][b] = oranges && apart <= 1 ? apart : far;
            }
        }
        for (int k = 0; k < cells; k++) {
            for (int a = 0; a < cells; a++) {
                for (int b = 0; b < cells; b++) d[a][b] = Math.min(d[a][b], d[a][k] + d[k][b]);
            }
        }
        int last = 0;
        for (int a = 0; a < cells; a++) {
            if (grid[a / cols][a % cols] != 1) continue;
            int first = far;
            for (int b = 0; b < cells; b++) if (grid[b / cols][b % cols] == 2) first = Math.min(first, d[a][b]);
            last = Math.max(last, first);
        }
        return last >= far ? -1 : last;
    }

    static void check(int[][] grid) {
        validate(grid);
        int want = brute(grid);
        String input = Arrays.deepToString(grid);
        int got = new Solution().orangesRotting(grid);
        if (got != want) throw new AssertionError(input + ": expected " + want + " but got " + got);
        cases++;
    }

    static void check(int onPage, int[][] grid) {
        if (brute(grid) != onPage) throw new IllegalStateException("the page is wrong about " + Arrays.deepToString(grid));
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

    public static void main(String[] args) {
        refuse(new int[0][0]);
        refuse(new int[][] {{3}});
        refuse(new int[][] {{1, 2}, {1}});
        refuse(new int[11][1]);

        // Examples, dry runs and edge cases on the page
        check(4, new int[][] {{2, 1, 1}, {1, 1, 0}, {0, 1, 1}});
        check(-1, new int[][] {{2, 1, 1}, {0, 1, 1}, {1, 0, 1}});
        check(0, new int[][] {{0, 2}});
        check(3, new int[][] {{2, 1, 1, 1}, {1, 0, 0, 1}, {1, 1, 2, 1}});
        check(0, new int[][] {{0}});
        check(-1, new int[][] {{1}});
        check(0, new int[][] {{2}});
        check(-1, new int[][] {{1, 1}, {1, 1}});
        check(0, new int[][] {{2, 2}, {2, 0}});
        check(2, new int[][] {{2, 1, 1, 1, 2}});
        check(4, new int[][] {{2, 1, 1, 1, 1}});

        // Every grid with 2 x 3 cells
        for (int code = 0; code < 729; code++) {
            int[][] grid = new int[2][3];
            for (int i = 0, rest = code; i < 6; i++, rest /= 3) grid[i / 3][i % 3] = rest % 3;
            check(grid);
        }
        // Random grids up to 10 x 10
        Random random = new Random(994);
        for (int t = 0; t < 600; t++) {
            int[][] grid = new int[1 + random.nextInt(10)][1 + random.nextInt(10)];
            int empty = random.nextInt(50), rotten = 1 + random.nextInt(15);
            for (int[] row : grid) {
                for (int c = 0; c < row.length; c++) row[c] = random.nextInt(100) < empty ? 0 : random.nextInt(100) < rotten ? 2 : 1;
            }
            check(grid);
        }
        // 10 x 10: open with one rotten corner, and one long corridor
        int[][] open = new int[10][10], snake = new int[10][10];
        for (int r = 0; r < 10; r++) {
            Arrays.fill(open[r], 1);
            Arrays.fill(snake[r], r % 2 == 0 ? 1 : 0);
            if (r % 4 == 1) snake[r][9] = 1;
            if (r % 4 == 3) snake[r][0] = 1;
        }
        open[0][0] = snake[0][0] = 2;
        check(18, open);
        check(54, snake);
        System.out.println("PASS " + cases + " cases");
    }
}
