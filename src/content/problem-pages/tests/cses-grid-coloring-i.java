import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Grid Coloring I page (run by `npm run problems:verify`).
 * Many grids are right, so the test checks the rules on the printed grid: only A to D, every letter changed, no
 * equal neighbours. IMPOSSIBLE is always wrong, as the page proves.
 * Slow rung: the program that tries all fillings (it has a method "isValid") only gets up to 9 squares and the
 * official example with 12.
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

    static void check(String... old) throws Exception {
        int n = old.length, m = n == 0 ? 0 : old[0].length();
        if (n < 1 || n > 500 || m < 1 || m > 500) throw new IllegalStateException("bad size");
        for (String row : old) if (row.length() != m || !row.matches("[A-D]+")) throw new IllegalStateException("bad row");
        String[] grid = run(n + " " + m + "\n" + String.join("\n", old) + "\n").split("\n");
        if (grid.length != n) throw new AssertionError("wrong number of rows: " + grid.length);
        for (int r = 0; r < n; r++) {
            if (!grid[r].matches("[A-D]+") || grid[r].length() != m) throw new AssertionError("bad row " + grid[r]);
            for (int c = 0; c < m; c++) {
                char x = grid[r].charAt(c);
                if (x == old[r].charAt(c)) throw new AssertionError("not changed: " + r + ", " + c);
                if (c > 0 && x == grid[r].charAt(c - 1)) throw new AssertionError("equal to the left: " + r + ", " + c);
                if (r > 0 && x == grid[r - 1].charAt(c)) throw new AssertionError("equal to above: " + r + ", " + c);
            }
        }
        cases++;
    }

    /** Number code in base 4 as a grid. */
    static String[] grid(int n, int m, long code) {
        String[] rows = new String[n];
        for (int r = 0; r < n; r++) {
            StringBuilder row = new StringBuilder();
            for (int c = 0; c < m; c++, code /= 4) row.append((char) ('A' + code % 4));
            rows[r] = row.toString();
        }
        return rows;
    }

    static String[] random(int n, int m, Random random) {
        String[] rows = new String[n];
        for (int r = 0; r < n; r++) {
            StringBuilder row = new StringBuilder();
            for (int c = 0; c < m; c++) row.append((char) ('A' + random.nextInt(4)));
            rows[r] = row.toString();
        }
        return rows;
    }

    public static void main(String[] args) throws Exception {
        boolean slow = false;
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("isValid")) slow = true;
        mustReject(() -> check());
        mustReject(() -> check("AB", "A"));
        mustReject(() -> check("ABE"));
        mustReject(() -> check("A".repeat(501)));

        check("AAAA", "BBBB", "CCDD");                      // the official example
        check("AB", "BA");                                  // the dry run and the edge cases of the page
        check("D");
        check("ABCDA");
        check("C", "C", "A", "B");
        check("ACA", "CAC", "ACA");
        int[][] shapes = {{1, 1}, {1, 2}, {2, 1}, {1, 3}, {3, 1}, {2, 2}, {1, 4}, {4, 1}, {1, 5}, {5, 1}};
        for (int[] s : shapes) for (long code = 0; code < 1L << (2 * s[0] * s[1]); code++) check(grid(s[0], s[1], code));
        Random random = new Random(3311);
        for (int i = 0; i < 60; i++) check(random(3, 1 + random.nextInt(slow ? 2 : 40), random));
        for (int i = 0; i < 60; i++) check(random(1 + random.nextInt(slow ? 4 : 40), 2, random));
        if (!slow) {
            check(random(500, 500, random));
            check(random(1, 500, random));
            check(random(500, 1, random));
            for (char x = 'A'; x <= 'D'; x++) {
                String[] rows = new String[500];
                java.util.Arrays.fill(rows, String.valueOf(x).repeat(500));
                check(rows);
            }
            for (String pair : new String[]{"AB", "AC", "CA", "BD", "CD"}) {
                String[] rows = new String[500];
                String odd = "" + pair.charAt(1) + pair.charAt(0);
                for (int r = 0; r < 500; r++) rows[r] = (r % 2 == 0 ? pair : odd).repeat(250);
                check(rows);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
