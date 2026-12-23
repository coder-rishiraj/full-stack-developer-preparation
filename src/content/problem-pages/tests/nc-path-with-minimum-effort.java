import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Path with Minimum Effort page (run by `npm run problems:verify`).
 * Small grids: the expected answer comes from a table over all pairs of cells (Floyd-Warshall with "largest
 * step" instead of a sum). Every answer e is also proved by two searches: the goal can be reached with steps
 * of at most e, and it can't be reached with steps of at most e - 1.
 * Slow rung: the solution with the helper "walk" tries every route. It gets only grids with at most 16 cells
 * and two grids with 25 cells. The others also run on 100 x 100 cells.
 */
class Tests {
    static int cases = 0;
    static final boolean SLOW = slow();

    static boolean slow() {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("walk")) return true;
        }
        return false;
    }

    static void validate(int[][] h) {
        if (h.length < 1 || h.length > 100) throw new IllegalStateException("bad number of rows");
        for (int[] row : h) {
            if (row.length < 1 || row.length > 100 || row.length != h[0].length) throw new IllegalStateException("bad row length");
            for (int x : row) if (x < 1 || x > 1_000_000) throw new IllegalStateException("bad height: " + x);
        }
    }

    /** Can the goal be reached from the start under the given limit? A search with a stack. */
    static boolean open(int[][] g, int limit) {
        int rows = g.length, cols = g[0].length, top = 0;
        boolean[][] seen = new boolean[rows][cols];
        int[] stack = new int[rows * cols];
        stack[top++] = 0;
        seen[0][0] = true;
        while (top > 0) {
            int cell = stack[--top], r = cell / cols, c = cell % cols;
            for (int d = 0; d < 4; d++) {
                int nr = r + (d - 1) % 2, nc = c + (d - 2) % 2;
                if (nr < 0 || nc < 0 || nr == rows || nc == cols || seen[nr][nc]) continue;
                if (Math.abs(g[nr][nc] - g[r][c]) > limit) continue;
                seen[nr][nc] = true;
                stack[top++] = nr * cols + nc;
            }
        }
        return seen[rows - 1][cols - 1];
    }

    static int byTable(int[][] h) {
        int cols = h[0].length, cells = h.length * cols, far = Integer.MAX_VALUE;
        int[][] d = new int[cells][cells];
        for (int a = 0; a < cells; a++) {
            for (int b = 0; b < cells; b++) {
                int apart = Math.abs(a / cols - b / cols) + Math.abs(a % cols - b % cols);
                d[a][b] = apart <= 1 ? Math.abs(h[a / cols][a % cols] - h[b / cols][b % cols]) : far;
            }
        }
        for (int k = 0; k < cells; k++) {
            for (int a = 0; a < cells; a++) {
                for (int b = 0; b < cells; b++) d[a][b] = Math.min(d[a][b], Math.max(d[a][k], d[k][b]));
            }
        }
        return d[0][cells - 1];
    }

    static void check(int[][] h) {
        validate(h);
        int cells = h.length * h[0].length;
        if (SLOW && cells > 25) return;
        int hash = Arrays.deepHashCode(h);
        int got = new Solution().minimumEffortPath(h);
        String input = cells <= 36 ? Arrays.deepToString(h) : h.length + " x " + h[0].length;
        if (cells <= 36 && got != byTable(h)) throw new AssertionError(input + ": expected " + byTable(h) + " but got " + got);
        if (got < 0 || !open(h, got) || (got > 0 && open(h, got - 1))) throw new AssertionError(input + ": wrong answer " + got);
        if (hash != Arrays.deepHashCode(h)) throw new AssertionError(input + ": the grid was changed");
        cases++;
    }

    static void check(int onPage, int[][] h) {
        if (h.length * h[0].length <= 36 && byTable(h) != onPage) throw new IllegalStateException("the page is wrong about " + Arrays.deepToString(h));
        if (!open(h, onPage) || (onPage > 0 && open(h, onPage - 1))) throw new IllegalStateException("wrong expectation: " + onPage);
        check(h);
    }

    static void refuse(int[][] h) {
        try {
            validate(h);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(h));
    }

    static int[][] random(Random rnd, int rows, int cols, int highest) {
        int[][] h = new int[rows][cols];
        for (int[] row : h) for (int c = 0; c < cols; c++) row[c] = 1 + rnd.nextInt(highest);
        return h;
    }

    public static void main(String[] args) {
        // Examples and the dry run on the page
        check(2, new int[][] {{1, 2, 2}, {3, 8, 2}, {5, 3, 5}});
        check(1, new int[][] {{1, 2, 3}, {3, 8, 4}, {5, 3, 5}});
        check(0, new int[][] {{1, 2, 1, 1, 1}, {1, 2, 1, 2, 1}, {1, 2, 1, 2, 1}, {1, 2, 1, 2, 1}, {1, 1, 1, 2, 1}});
        check(7, new int[][] {{5, 10, 1}, {2, 12, 1}, {8, 8, 1}});
        // Edge cases of sections 3 and 7
        check(0, new int[][] {{7}});
        check(999_999, new int[][] {{1, 1_000_000}});
        check(5, new int[][] {{4, 9, 6, 6}});
        check(3, new int[][] {{4}, {1}, {3}});
        check(0, new int[][] {{5, 5}, {5, 5}});

        refuse(new int[0][0]);
        refuse(new int[][] {{0}});
        refuse(new int[][] {{1_000_001}});
        refuse(new int[][] {{1, 2}, {1}});
        refuse(new int[101][1]);

        Random rnd = new Random(1631);
        for (int t = 0; t < 3000; t++) {
            int rows = 1 + rnd.nextInt(4), cols = 1 + rnd.nextInt(4);
            check(random(rnd, rows, cols, t % 3 == 0 ? 4 : t % 3 == 1 ? 30 : 1_000_000));
        }
        for (int t = 0; t < 2; t++) check(random(rnd, 5, 5, 40));
        for (int t = 0; t < 300; t++) check(random(rnd, 5 + rnd.nextInt(2), 6, 40));

        // 100 x 100: random, a slope, one long corridor, a chessboard, and one row
        for (int highest : new int[] {1, 10, 1_000_000}) for (int t = 0; t < 4; t++) check(random(rnd, 100, 100, highest));
        int[][] slope = new int[100][100], corridor = new int[100][100], board = new int[100][100];
        for (int r = 0; r < 100; r++) {
            for (int c = 0; c < 100; c++) {
                slope[r][c] = 1 + 100 * r + c;
                board[r][c] = (r + c) % 2 == 0 ? 1 : 1_000_000;
                boolean free = r % 2 == 0 || c == (r % 4 == 1 ? 99 : 0);
                corridor[r][c] = free ? 1 : 1_000_000;
            }
        }
        corridor[99][99] = 1;
        check(100, slope);
        check(999_999, board);
        check(0, corridor);
        check(random(rnd, 1, 100, 1_000_000));
        check(random(rnd, 100, 1, 1_000_000));
        System.out.println("PASS " + cases + " cases");
    }
}
