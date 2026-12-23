import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.IntBinaryOperator;

/**
 * Tests for every "class Solution" on the Pacific Atlantic Water Flow page (run by
 * `npm run problems:verify`). Expected values for small grids come from a table "water from a can
 * reach b" (Warshall). The cells may come in any order, but none twice. The rung with one search
 * per cell (method "reachesBoth") gets grids with at most 1,600 cells. The recursive rung (method
 * "climb") overflows the default stack on large flat grids, so above 5,000 cells it runs in a
 * thread with a 512 MB stack. The recommended rung runs the largest grids on the default stack.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false, recursive = false;

    static void validate(int[][] h) {
        if (h.length < 1 || h.length > 200 || h[0].length < 1 || h[0].length > 200) throw new IllegalStateException("bad size");
        for (int[] row : h) {
            if (row.length != h[0].length) throw new IllegalStateException("not a rectangle");
            for (int v : row) if (v < 0 || v > 100_000) throw new IllegalStateException("bad height");
        }
    }

    static boolean[][] expected(int[][] h) {
        int rows = h.length, cols = h[0].length, n = rows * cols;
        boolean[][] reach = new boolean[n][n];
        for (int a = 0; a < n; a++) {
            for (int b = 0; b < n; b++) {
                int distance = Math.abs(a / cols - b / cols) + Math.abs(a % cols - b % cols);
                reach[a][b] = distance == 0 || (distance == 1 && h[b / cols][b % cols] <= h[a / cols][a % cols]);
            }
        }
        for (int k = 0; k < n; k++) for (int a = 0; a < n; a++) if (reach[a][k]) for (int b = 0; b < n; b++) reach[a][b] |= reach[k][b];
        boolean[][] both = new boolean[rows][cols];
        for (int a = 0; a < n; a++) {
            boolean pacific = false, atlantic = false;
            for (int b = 0; b < n; b++) {
                pacific |= reach[a][b] && (b / cols == 0 || b % cols == 0);
                atlantic |= reach[a][b] && (b / cols == rows - 1 || b % cols == cols - 1);
            }
            both[a / cols][a % cols] = pacific && atlantic;
        }
        return both;
    }

    static void check(int[][] h, boolean[][] want) throws Exception {
        validate(h);
        int cells = h.length * h[0].length;
        if (slow && cells > 1_600) return;
        int[][] copy = new int[h.length][];
        for (int r = 0; r < h.length; r++) copy[r] = h[r].clone();
        List<List<Integer>> got;
        if (recursive && cells > 5_000) {
            java.util.concurrent.FutureTask<List<List<Integer>>> task = new java.util.concurrent.FutureTask<>(() -> new Solution().pacificAtlantic(copy));
            new Thread(null, task, "deep", 1L << 29).start();
            got = task.get();
        } else {
            got = new Solution().pacificAtlantic(copy);
        }
        String name = cells < 60 ? Arrays.deepToString(h) : h.length + " x " + h[0].length;
        boolean[][] seen = new boolean[h.length][h[0].length];
        for (List<Integer> cell : got) {
            if (cell.size() != 2) throw new AssertionError(name + ": not a cell: " + cell);
            if (seen[cell.get(0)][cell.get(1)]) throw new AssertionError(name + ": twice: " + cell);
            seen[cell.get(0)][cell.get(1)] = true;
        }
        if (!Arrays.deepEquals(seen, want)) throw new AssertionError(name + ": wrong cells " + (cells < 60 ? got : ""));
        if (!Arrays.deepEquals(copy, h)) throw new AssertionError("the heights were changed");
        cases++;
    }

    static void check(int[][] h) throws Exception {
        validate(h);
        check(h, expected(h));
    }

    static void check(int[][] h, int[]... cells) throws Exception {
        boolean[][] want = new boolean[h.length][h[0].length];
        for (int[] cell : cells) want[cell[0]][cell[1]] = true;
        if (!Arrays.deepEquals(want, expected(h))) throw new IllegalStateException("bad expected cells for " + Arrays.deepToString(h));
        check(h, want);
    }

    static void refuse(int[][] h) throws Exception {
        try {
            check(h);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] c(int r, int c) {
        return new int[] {r, c};
    }

    static int[][] build(int rows, int cols, IntBinaryOperator height) {
        int[][] h = new int[rows][cols];
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) h[r][c] = height.applyAsInt(r, c);
        return h;
    }

    static boolean[][] cells(int rows, int cols, java.util.function.BiPredicate<Integer, Integer> in) {
        boolean[][] want = new boolean[rows][cols];
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) want[r][c] = in.test(r, c);
        return want;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("reachesBoth")) slow = true;
            if (m.getName().equals("climb")) recursive = true;
        }
        refuse(new int[201][1]);
        refuse(new int[][] {{-1}});
        refuse(new int[][] {{100_001}});
        refuse(new int[][] {{1, 2}, {3}});

        // Examples, dry runs and edge cases on the page
        check(new int[][] {{1, 2, 2, 3, 5}, {3, 2, 3, 4, 4}, {2, 4, 5, 3, 1}, {6, 7, 1, 4, 5}, {5, 1, 1, 2, 4}},
                c(0, 4), c(1, 3), c(1, 4), c(2, 2), c(3, 0), c(3, 1), c(4, 0));
        check(new int[][] {{1}}, c(0, 0));
        check(new int[][] {{1, 3, 2, 4}, {2, 5, 1, 3}, {4, 2, 2, 1}}, c(0, 3), c(1, 1), c(2, 0));
        check(new int[][] {{5, 1, 3}}, c(0, 0), c(0, 1), c(0, 2));
        check(new int[][] {{5}, {1}, {3}}, c(0, 0), c(1, 0), c(2, 0));
        check(new int[][] {{7, 7}, {7, 7}}, c(0, 0), c(0, 1), c(1, 0), c(1, 1));
        check(new int[][] {{9, 9, 9}, {9, 1, 9}, {9, 9, 9}}, c(0, 0), c(0, 1), c(0, 2), c(1, 0), c(1, 2), c(2, 0), c(2, 1), c(2, 2));
        check(new int[][] {{1, 1, 1}, {1, 2, 1}}, c(0, 0), c(0, 1), c(0, 2), c(1, 0), c(1, 1), c(1, 2));
        check(new int[][] {{1, 1}, {3, 1}}, c(0, 0), c(0, 1), c(1, 0), c(1, 1));

        // Random grids: few different heights give many flat areas
        Random random = new Random(29);
        for (int t = 0; t < 3000; t++) {
            int top = t % 3 == 0 ? 100_001 : 2 + random.nextInt(4);
            check(build(1 + random.nextInt(6), 1 + random.nextInt(6), (r, c) -> random.nextInt(top)));
        }

        // Large grids with a known answer
        for (int n : new int[] {40, 200}) {
            check(build(n, n, (r, c) -> 0), cells(n, n, (r, c) -> true));
            check(build(n, n, (r, c) -> 100_000), cells(n, n, (r, c) -> true));
            check(build(n, n, (r, c) -> r == 0 || c == 0 || r == n - 1 || c == n - 1 ? 2 : 1),       // a valley with a rim
                    cells(n, n, (r, c) -> r == 0 || c == 0 || r == n - 1 || c == n - 1));
            check(build(n, n, (r, c) -> r + c), cells(n, n, (r, c) -> r == n - 1 || c == n - 1));    // a slope to the Pacific
        }
        System.out.println("PASS " + cases + " cases");
    }
}
