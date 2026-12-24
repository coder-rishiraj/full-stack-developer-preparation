import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Grid Coloring II page (run by `npm run problems:verify`).
 * Many grids are right, so the test checks the rules on the printed grid. Whether a solution exists comes from a
 * separate method: for grids with up to 8 columns, the test goes row by row and keeps all rows that are still
 * possible. For large grids it hides a right answer, or it uses a grid with a known contradiction.
 * Slow rungs, found by their methods: the program that tries all choices (no method "forced") gets up to 12 squares.
 * The program that guesses and starts again after a failure ("decide") gets its worst case, diagonal stripes with
 * one changed letter, only with 60 x 60 squares.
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

    /** Is there a right grid? Bit j of a mask means: column j takes the later one of its two letters. */
    static boolean solvable(String[] old) {
        int m = old[0].length();
        boolean[] possible = null;
        String[] letters = null;
        for (String row : old) {
            boolean[] now = new boolean[1 << m];
            String[] nowLetters = new String[1 << m];
            boolean any = false;
            for (int mask = 0; mask < 1 << m; mask++) {
                StringBuilder s = new StringBuilder();
                boolean ok = true;
                for (int j = 0; j < m; j++) {
                    char x = "ABC".replace(row.substring(j, j + 1), "").charAt(mask >> j & 1);
                    if (j > 0 && s.charAt(j - 1) == x) ok = false;
                    s.append(x);
                }
                nowLetters[mask] = s.toString();
                if (!ok) continue;
                boolean fits = possible == null;
                for (int before = 0; !fits && before < 1 << m; before++) {
                    if (!possible[before]) continue;
                    fits = true;
                    for (int j = 0; j < m; j++) if (letters[before].charAt(j) == s.charAt(j)) fits = false;
                }
                now[mask] = fits;
                any |= fits;
            }
            if (!any) return false;
            possible = now;
            letters = nowLetters;
        }
        return true;
    }

    static void check(boolean solvable, String... old) throws Exception {
        int n = old.length, m = n == 0 ? 0 : old[0].length();
        if (n < 1 || n > 500 || m < 1 || m > 500) throw new IllegalStateException("bad size");
        for (String row : old) if (row.length() != m || !row.matches("[ABC]+")) throw new IllegalStateException("bad row");
        String[] grid = run(n + " " + m + "\n" + String.join("\n", old) + "\n").split("\n");
        cases++;
        if (grid[0].equals("IMPOSSIBLE") || !solvable) {
            if (solvable || !grid[0].equals("IMPOSSIBLE") || grid.length != 1) {
                throw new AssertionError("a solution " + (solvable ? "exists: " : "does not exist: ") + old[0] + " ...");
            }
            return;
        }
        if (grid.length != n) throw new AssertionError("wrong number of rows: " + grid.length);
        for (int r = 0; r < n; r++) {
            if (!grid[r].matches("[ABC]+") || grid[r].length() != m) throw new AssertionError("bad row " + grid[r]);
            for (int c = 0; c < m; c++) {
                char x = grid[r].charAt(c);
                if (x == old[r].charAt(c)) throw new AssertionError("not changed: " + r + ", " + c);
                if (c > 0 && x == grid[r].charAt(c - 1)) throw new AssertionError("equal to the left: " + r + ", " + c);
                if (r > 0 && x == grid[r - 1].charAt(c)) throw new AssertionError("equal to above: " + r + ", " + c);
            }
        }
    }

    static void check(String... old) throws Exception {
        check(solvable(old), old);
    }

    static String[] random(int n, int m, Random random) {
        String[] rows = new String[n];
        for (int r = 0; r < n; r++) {
            StringBuilder row = new StringBuilder();
            for (int c = 0; c < m; c++) row.append((char) ('A' + random.nextInt(3)));
            rows[r] = row.toString();
        }
        return rows;
    }

    /** A grid with a random right answer hidden in it: every old letter differs from the hidden one. */
    static String[] hidden(int n, int m, Random random) {
        int[][] answer = new int[n][m];
        String[] rows = new String[n];
        for (int r = 0; r < n; r++) {
            StringBuilder row = new StringBuilder();
            for (int c = 0; c < m; c++) {
                int up = r > 0 ? answer[r - 1][c] : -1, left = c > 0 ? answer[r][c - 1] : -1;
                int x = random.nextInt(3);
                while (x == up || x == left) x = (x + 1) % 3;
                answer[r][c] = x;
                row.append((char) ('A' + (x + 1 + random.nextInt(2)) % 3));
            }
            rows[r] = row.toString();
        }
        return rows;
    }

    /** Diagonal stripes: a choice spreads to all squares on the right and below. One changed letter near the end is a contradiction. */
    static String[] stripes(int n, int m) {
        String[] rows = new String[n];
        for (int r = 0; r < n; r++) {
            StringBuilder row = new StringBuilder();
            for (int c = 0; c < m; c++) row.append("CBA".charAt((r + c) % 3));
            if (r == n - 2) row.setCharAt(m - 1, "CBA".charAt((r + m + 1) % 3));
            rows[r] = row.toString();
        }
        return rows;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    public static void main(String[] args) throws Exception {
        boolean slow = !has("forced");
        mustReject(() -> check(true));
        mustReject(() -> check(true, "AB", "A"));
        mustReject(() -> check(true, "ABD"));
        mustReject(() -> check(true, "A".repeat(501)));

        check(true, "AAAA", "CCBB", "ABCA");                // the official example
        check("B");
        for (int cells = 1; cells <= 6; cells++) {          // all small grids
            for (int n = 1; n <= cells; n++) {
                if (cells % n != 0) continue;
                int total = (int) Math.round(Math.pow(3, cells)), m = cells / n;
                for (int code = 0; code < total; code++) {
                    String[] rows = new String[n];
                    for (int r = 0, rest = code; r < n; r++) {
                        StringBuilder row = new StringBuilder();
                        for (int c = 0; c < m; c++, rest /= 3) row.append((char) ('A' + rest % 3));
                        rows[r] = row.toString();
                    }
                    check(rows);
                }
            }
        }
        Random random = new Random(3312);
        for (int i = 0; i < 200; i++) check(random(3, 4, random));
        for (int i = 0; i < 100; i++) check(random(6, 2, random));
        if (!slow) {
            for (int i = 0; i < 300; i++) check(random(1 + random.nextInt(9), 1 + random.nextInt(6), random));
            for (int i = 0; i < 100; i++) check(hidden(1 + random.nextInt(12), 1 + random.nextInt(6), random));
            for (int m = 1; m <= 6; m++) for (int n = 2; n <= 7; n++) check(stripes(n, m));
            check(true, hidden(500, 500, random));
            check(true, hidden(1, 500, random));
            check(true, hidden(500, 1, random));
            check(true, stripes(1, 500));
            String[] equal = new String[500];
            java.util.Arrays.fill(equal, "A".repeat(500));
            check(true, equal);
            boolean restarts = has("decide");
            int size = restarts ? 60 : 500;
            String[] plain = stripes(size, size);
            String row = plain[size - 2];                    // without the change, no guess fails
            plain[size - 2] = row.substring(0, size - 1) + "CBA".charAt((2 * size - 3) % 3);
            check(true, plain);
            check(true, stripes(size, size));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
