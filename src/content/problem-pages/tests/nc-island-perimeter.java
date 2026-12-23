import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Island Perimeter page (run by `npm run problems:verify`).
 * The expected value counts the changes between land and water along every row and column. All
 * rungs are linear, so all of them get the largest grids (100 x 100).
 */
class Tests {
    static int cases = 0;

    /** Refuses grids that the statement does not allow: wrong sizes or values, not one island, lakes. */
    static void validate(int[][] g) {
        if (g.length < 1 || g.length > 100 || g[0].length < 1 || g[0].length > 100) throw new IllegalStateException("bad size");
        int rows = g.length + 2, cols = g[0].length + 2;
        int[][] framed = new int[rows][cols];
        for (int r = 0; r < g.length; r++) {
            if (g[r].length != g[0].length) throw new IllegalStateException("not a rectangle");
            for (int c = 0; c < g[0].length; c++) {
                if (g[r][c] != 0 && g[r][c] != 1) throw new IllegalStateException("bad value");
                framed[r + 1][c + 1] = g[r][c];
            }
        }
        if (groups(framed, 1) != 1) throw new IllegalStateException("not exactly one island");
        if (groups(framed, 0) != 1) throw new IllegalStateException("there is a lake");
    }

    static int groups(int[][] g, int value) {
        int cols = g[0].length, count = 0;
        boolean[] seen = new boolean[g.length * cols];
        int[] stack = new int[g.length * cols];
        for (int s = 0; s < seen.length; s++) {
            if (seen[s] || g[s / cols][s % cols] != value) continue;
            count++;
            int top = 0;
            seen[s] = true;
            stack[top++] = s;
            while (top > 0) {
                int x = stack[--top];
                for (int d = 0; d < 4; d++) {
                    int r = x / cols + (d == 0 ? 1 : d == 1 ? -1 : 0), c = x % cols + (d == 2 ? 1 : d == 3 ? -1 : 0);
                    if (r < 0 || c < 0 || r == g.length || c == cols || g[r][c] != value || seen[r * cols + c]) continue;
                    seen[r * cols + c] = true;
                    stack[top++] = r * cols + c;
                }
            }
        }
        return count;
    }

    static int changes(int[][] g) {
        int total = 0;
        for (int[] row : g) {
            int before = 0;
            for (int v : row) { total += v ^ before; before = v; }
            total += before;
        }
        for (int c = 0; c < g[0].length; c++) {
            int before = 0;
            for (int[] row : g) { total += row[c] ^ before; before = row[c]; }
            total += before;
        }
        return total;
    }

    static void check(int[][] g) {
        validate(g);
        int want = changes(g);
        int[][] copy = new int[g.length][];
        for (int r = 0; r < g.length; r++) copy[r] = g[r].clone();
        int got = new Solution().islandPerimeter(copy);
        if (got != want) throw new AssertionError((g.length < 12 ? Arrays.deepToString(g) : "large grid") + ": expected " + want + " but got " + got);
        if (!Arrays.deepEquals(copy, g)) throw new AssertionError("the grid was changed");
        cases++;
    }

    static void check(int want, int[][] g) {
        if (changes(g) != want) throw new IllegalStateException("bad expected value " + want);
        check(g);
    }

    static void refuse(int[][] g) {
        try {
            check(g);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(g));
    }

    public static void main(String[] args) {
        refuse(new int[][] {{0}});
        refuse(new int[][] {{1, 0, 1}});
        refuse(new int[][] {{1, 0}, {0, 1}});
        refuse(new int[][] {{1, 1, 1}, {1, 0, 1}, {1, 1, 1}});
        refuse(new int[][] {{2}});
        refuse(new int[101][1]);

        check(16, new int[][] {{0, 1, 0, 0}, {1, 1, 1, 0}, {0, 1, 0, 0}, {1, 1, 0, 0}});
        check(4, new int[][] {{1}});
        check(4, new int[][] {{1, 0}});
        check(10, new int[][] {{1, 1, 0}, {0, 1, 1}});
        check(8, new int[][] {{1, 1, 1}});
        check(8, new int[][] {{1}, {1}, {1}});
        check(8, new int[][] {{1, 1}, {1, 1}});
        check(12, new int[][] {{1, 0, 1}, {1, 1, 1}});

        int[][] full = new int[100][100];
        for (int[] row : full) Arrays.fill(row, 1);
        check(400, full);
        int[][] line = new int[1][100];
        Arrays.fill(line[0], 1);
        check(202, line);
        int[][] comb = new int[100][99];                 // a comb: 2k + 2 for k squares
        int squares = 0;
        for (int r = 0; r < 100; r++) for (int c = 0; c < 99; c++) if (r == 0 || c % 2 == 0) { comb[r][c] = 1; squares++; }
        check(2 * squares + 2, comb);

        Random random = new Random(29);
        for (int t = 0; t < 4000; t++) check(island(random, 1 + random.nextInt(8), 1 + random.nextInt(8), random.nextInt(40)));
        for (int t = 0; t < 20; t++) check(island(random, 100, 100, 30_000));
        System.out.println("PASS " + cases + " cases");
    }

    /** Grows one island from a random square; lakes are filled at the end. */
    static int[][] island(Random random, int rows, int cols, int tries) {
        int[][] g = new int[rows][cols];
        g[random.nextInt(rows)][random.nextInt(cols)] = 1;
        for (int t = 0; t < tries; t++) {
            int r = random.nextInt(rows), c = random.nextInt(cols);
            if ((r > 0 && g[r - 1][c] == 1) || (c > 0 && g[r][c - 1] == 1)
                    || (r < rows - 1 && g[r + 1][c] == 1) || (c < cols - 1 && g[r][c + 1] == 1)) g[r][c] = 1;
        }
        boolean[][] outside = new boolean[rows][cols];
        for (boolean changed = true; changed;) {
            changed = false;
            for (int i = 0; i < 2 * rows * cols; i++) {
                int x = i < rows * cols ? i : 2 * rows * cols - 1 - i, r = x / cols, c = x % cols;
                if (g[r][c] == 1 || outside[r][c]) continue;
                if (r == 0 || c == 0 || r == rows - 1 || c == cols - 1 || outside[r - 1][c] || outside[r + 1][c]
                        || outside[r][c - 1] || outside[r][c + 1]) {
                    outside[r][c] = true;
                    changed = true;
                }
            }
        }
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) if (!outside[r][c]) g[r][c] = 1;
        return g;
    }
}
