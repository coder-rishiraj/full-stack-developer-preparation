import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Tests for every "public class Main" on the Filling Trominos page (run by `npm run problems:verify`).
 * Many fillings are right, so the test collects each group of equal neighbouring letters and checks that it is one L.
 * Whether a filling exists is confirmed by a separate search for all grids with at most 36 squares; above that size,
 * the rule is used (and the 3 x odd grids are covered by the proof on the page).
 * Slow rung: the program without a method "possible" searches the whole grid and gets small grids only.
 */
class Tests {
    static int cases = 0;

    static String run(String input) throws Exception {
        InputStream oldIn = System.in;
        PrintStream oldOut = System.out;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.US_ASCII)));
            System.setOut(new PrintStream(buf, true, "US-ASCII"));
            Main.main(new String[0]);
        } finally {
            System.setIn(oldIn);
            System.setOut(oldOut);
        }
        return buf.toString("US-ASCII");
    }

    interface Action {
        void run() throws Exception;
    }

    static void mustReject(Action guarded) throws Exception {
        try {
            guarded.run();
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted an invalid test case");
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    static boolean rule(int n, int m) {
        return n * m % 3 == 0 && Math.min(n, m) > 1 && !(n == 3 && m % 2 == 1) && !(m == 3 && n % 2 == 1);
    }

    /** Search over masks: the free squares of the current and the next row; width at most 6. */
    static boolean exists(int rows, int width, long[][] memo, int r, int now, int next) {
        int full = (1 << width) - 1;
        if (r == rows) return now == 0 && next == 0;
        if (now == full) return exists(rows, width, memo, r + 1, next, 0);
        long bit = 1L << (next & 63);
        int slot = now * ((1 << width) / 64 + 1) + (next >> 6);
        if ((memo[r][slot] & bit) != 0) return false;
        memo[r][slot] |= bit;
        if (r + 1 == rows) return false;
        int c = Integer.numberOfTrailingZeros(~now);
        int[][] shapes = {{3, 1}, {3, 2}, {1, 3}, {2, 6}};  // squares in the row and below it; the last one leans left
        for (int k = 0; k < 4; k++) {
            int a, b;
            if (k < 3) {
                if (c + 1 >= width) continue;
                a = shapes[k][0] << c;
                b = shapes[k][1] << c;
            } else {
                if (c == 0) continue;
                a = 1 << c;
                b = 3 << (c - 1);
            }
            if ((now & a) == 0 && (next & b) == 0 && exists(rows, width, memo, r, now | a, next | b)) return true;
        }
        return false;
    }

    static boolean searched(int n, int m) {
        int width = Math.min(n, m), rows = Math.max(n, m);
        return exists(rows, width, new long[rows][(1 << width) * ((1 << width) / 64 + 1)], 0, 0, 0);
    }

    static void checkGrid(String[] g, int n, int m) {
        boolean[][] seen = new boolean[n][m];
        for (int r = 0; r < n; r++) {
            if (!g[r].matches("[A-Z]{" + m + "}")) throw new AssertionError(n + " " + m + ": bad row " + g[r]);
        }
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) {
                if (seen[r][c]) continue;
                List<int[]> group = new ArrayList<>();
                group.add(new int[] {r, c});
                seen[r][c] = true;
                int top = r, bottom = r, left = c, right = c;
                for (int i = 0; i < group.size() && i < 4; i++) {
                    int y = group.get(i)[0], x = group.get(i)[1];
                    int[][] near = {{y - 1, x}, {y + 1, x}, {y, x - 1}, {y, x + 1}};
                    for (int[] p : near) {
                        if (p[0] < 0 || p[1] < 0 || p[0] >= n || p[1] >= m || seen[p[0]][p[1]]) continue;
                        if (g[p[0]].charAt(p[1]) != g[r].charAt(c)) continue;
                        seen[p[0]][p[1]] = true;
                        group.add(p);
                        bottom = Math.max(bottom, p[0]);
                        left = Math.min(left, p[1]);
                        right = Math.max(right, p[1]);
                    }
                }
                // three squares inside a 2 x 2 box are an L
                if (group.size() != 3 || bottom - top != 1 || right - left != 1) {
                    throw new AssertionError(n + " " + m + ": the group at " + r + "," + c + " is no L-tromino");
                }
            }
        }
    }

    static void check(int[]... tests) throws Exception {
        if (tests.length < 1 || tests.length > 100) throw new IllegalStateException("bad t");
        StringBuilder in = new StringBuilder().append(tests.length).append('\n');
        for (int[] q : tests) {
            if (q[0] < 1 || q[1] < 1 || q[0] > 100 || q[1] > 100) throw new IllegalStateException("bad size");
            in.append(q[0]).append(' ').append(q[1]).append('\n');
        }
        String[] lines = run(in.toString()).split("\n");
        int at = 0;
        for (int[] q : tests) {
            int n = q[0], m = q[1];
            String word = lines[at++];
            if (!word.equals(rule(n, m) ? "YES" : "NO")) throw new AssertionError(n + " " + m + ": " + word);
            if (word.equals("NO")) continue;
            String[] g = new String[n];
            for (int r = 0; r < n; r++) g[r] = lines[at++];
            checkGrid(g, n, m);
        }
        if (at != lines.length) throw new AssertionError("too many lines");
        cases += tests.length;
    }

    static void mustFail(String... grid) {
        try {
            checkGrid(grid, grid.length, grid[0].length());
        } catch (AssertionError expected) {
            return;
        }
        throw new IllegalStateException("the checker accepted a wrong grid");
    }

    public static void main(String[] args) throws Exception {
        mustReject(() -> check(new int[] {0, 3}));
        mustReject(() -> check(new int[] {101, 3}));
        mustFail("AAA", "BBB");                             // straight pieces
        mustFail("AAB", "ABB", "AAB", "ABB");               // two trominoes with the same letter touch
        checkGrid(new String[] {"AADDBB", "ACCDEB", "BCAEEC", "BBAACC"}, 4, 6);

        for (int n = 1; n <= 36; n++) {
            for (int m = n; n * m <= 36; m++) {
                if (searched(n, m) != rule(n, m)) throw new AssertionError("the rule is wrong for " + n + " x " + m);
            }
        }
        if (searched(3, 21) || !searched(5, 9) || !searched(5, 15)) throw new AssertionError("search");

        check(new int[] {4, 6}, new int[] {4, 7});          // the official example
        if (!has("possible")) {
            for (int n = 1; n <= 7; n++) for (int m = 1; m <= 7; m++) check(new int[] {n, m});
            check(new int[] {5, 9}, new int[] {9, 5}, new int[] {9, 9}, new int[] {3, 11}, new int[] {1, 100});
        } else {
            for (int n = 1; n <= 100; n++) {
                int[][] row = new int[100][];
                for (int m = 1; m <= 100; m++) row[m - 1] = new int[] {n, m};
                check(row);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
