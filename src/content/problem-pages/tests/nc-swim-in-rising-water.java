import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Swim in Rising Water page (run by `npm run problems:verify`).
 * Small grids: the expected answer comes from a table over all pairs of cells (Floyd-Warshall with "highest
 * cell" instead of a sum). Every answer t is also proved by two searches: the goal can be reached at water
 * level t, and it can't be reached at level t - 1.
 * No rung needs smaller cases: at n = 50, Approach 1 searches at most 2,500 times over 2,500 cells.
 */
class Tests {
    static int cases = 0;

    static void validate(int[][] g) {
        int n = g.length;
        if (n < 1 || n > 50) throw new IllegalStateException("bad n");
        boolean[] used = new boolean[n * n];
        for (int[] row : g) {
            if (row.length != n) throw new IllegalStateException("not a square");
            for (int x : row) {
                if (x < 0 || x >= n * n || used[x]) throw new IllegalStateException("bad elevation: " + x);
                used[x] = true;
            }
        }
    }

    /** Can the goal be reached from the start under the given limit? A search with a stack. */
    static boolean open(int[][] g, int limit) {
        int rows = g.length, cols = g[0].length, top = 0;
        if (g[0][0] > limit) return false;
        boolean[][] seen = new boolean[rows][cols];
        int[] stack = new int[rows * cols];
        stack[top++] = 0;
        seen[0][0] = true;
        while (top > 0) {
            int cell = stack[--top], r = cell / cols, c = cell % cols;
            for (int d = 0; d < 4; d++) {
                int nr = r + (d - 1) % 2, nc = c + (d - 2) % 2;
                if (nr < 0 || nc < 0 || nr == rows || nc == cols || seen[nr][nc]) continue;
                if (g[nr][nc] > limit) continue;
                seen[nr][nc] = true;
                stack[top++] = nr * cols + nc;
            }
        }
        return seen[rows - 1][cols - 1];
    }

    static int byTable(int[][] g) {
        int n = g.length, cells = n * n, far = Integer.MAX_VALUE;
        int[][] d = new int[cells][cells];
        for (int a = 0; a < cells; a++) {
            for (int b = 0; b < cells; b++) {
                int apart = Math.abs(a / n - b / n) + Math.abs(a % n - b % n);
                d[a][b] = apart <= 1 ? Math.max(g[a / n][a % n], g[b / n][b % n]) : far;
            }
        }
        for (int k = 0; k < cells; k++) {
            for (int a = 0; a < cells; a++) {
                for (int b = 0; b < cells; b++) d[a][b] = Math.min(d[a][b], Math.max(d[a][k], d[k][b]));
            }
        }
        return d[0][cells - 1];
    }

    static void check(int[][] g) {
        validate(g);
        int hash = Arrays.deepHashCode(g);
        int got = new Solution().swimInWater(g);
        String input = g.length <= 6 ? Arrays.deepToString(g) : "n = " + g.length;
        if (g.length <= 6 && got != byTable(g)) throw new AssertionError(input + ": expected " + byTable(g) + " but got " + got);
        if (got < 0 || !open(g, got) || open(g, got - 1)) throw new AssertionError(input + ": wrong answer " + got);
        if (hash != Arrays.deepHashCode(g)) throw new AssertionError(input + ": the grid was changed");
        cases++;
    }

    static void check(int onPage, int[][] g) {
        validate(g);
        if (!open(g, onPage) || open(g, onPage - 1)) throw new IllegalStateException("wrong expectation: " + onPage);
        check(g);
    }

    static void refuse(int[][] g) {
        try {
            validate(g);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(g));
    }

    static int[][] random(Random rnd, int n) {
        int[] all = new int[n * n];
        for (int i = 0; i < all.length; i++) {
            int j = rnd.nextInt(i + 1);
            all[i] = all[j];
            all[j] = i;
        }
        int[][] g = new int[n][];
        for (int r = 0; r < n; r++) g[r] = Arrays.copyOfRange(all, r * n, r * n + n);
        return g;
    }

    /** The corridor of a snake gets the low numbers in walking order, the walls get the high ones. */
    static int[][] snake(int n) {
        int[][] g = new int[n][n];
        int low = 0, high = n * n - 1;
        for (int r = 0; r < n; r++) {
            for (int i = 0; i < n; i++) {
                int c = r % 4 < 2 ? i : n - 1 - i;
                g[r][c] = r % 2 == 0 || i == n - 1 ? low++ : high--;
            }
        }
        return g;
    }

    public static void main(String[] args) {
        // Examples and the dry run on the page
        check(3, new int[][] {{0, 2}, {1, 3}});
        check(16, new int[][] {{0, 1, 2, 3, 4}, {24, 23, 22, 21, 5}, {12, 13, 14, 15, 16}, {11, 17, 18, 19, 20}, {10, 9, 8, 7, 6}});
        check(6, new int[][] {{2, 7, 5}, {4, 8, 1}, {3, 6, 0}});
        // Edge cases of sections 3 and 7
        check(0, new int[][] {{0}});
        check(3, new int[][] {{3, 2}, {0, 1}});
        check(3, new int[][] {{0, 1}, {2, 3}});
        check(2, new int[][] {{0, 3}, {2, 1}});
        check(5, new int[][] {{0, 1, 8}, {2, 6, 7}, {5, 3, 4}});

        refuse(new int[0][0]);
        refuse(new int[][] {{1}});
        refuse(new int[][] {{0, 1}, {1, 2}});
        refuse(new int[][] {{0, 1}, {2, 4}});
        refuse(new int[][] {{0, 1, 2}, {3, 4, 5}});

        // All 24 grids with 2 x 2 cells
        for (int code = 0; code < 256; code++) {
            int a = code & 3, b = code >> 2 & 3, c = code >> 4 & 3, d = code >> 6;
            if ((1 << a | 1 << b | 1 << c | 1 << d) == 15) check(new int[][] {{a, b}, {c, d}});
        }
        Random rnd = new Random(778);
        for (int t = 0; t < 2000; t++) check(random(rnd, 1 + rnd.nextInt(6)));

        // n = 50: random, a snake, a slope, and grids whose start or goal is the highest cell
        for (int t = 0; t < 10; t++) check(random(rnd, 50));
        check(snake(50));
        check(snake(49));
        int[][] slope = new int[50][50], fall = new int[50][50];
        for (int i = 0; i < 2500; i++) {
            slope[i / 50][i % 50] = i;
            fall[i / 50][i % 50] = 2499 - i;
        }
        check(2499, slope);
        check(2499, fall);
        System.out.println("PASS " + cases + " cases");
    }
}
