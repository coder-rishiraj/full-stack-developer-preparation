import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Corner Subgrid Check page (run by `npm run problems:verify`).
 * Small grids are compared with a check of all four corners, larger ones with a comparison of pairs of
 * columns (the page never compares two columns square by square), or with an answer known from the construction.
 * The hardest grids come from straight lines modulo a prime p: row (m, b) has letter (y - m*x - b) mod p in
 * column (x, y). Two different lines share at most one point, so no letter below p has a valid subgrid.
 * Slow rungs: the program with four loops (method "allCorners") gets n up to 40, the one that compares rows
 * square by square (method "compareRows") n up to 400, the bit sets (method "hasSubgrid") n up to 700,
 * because letters without a subgrid make it look at all pairs of rows.
 */
class Tests {
    static int cases = 0;
    static int mostRows = 3000;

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

    static boolean[] bruteForce(char[][] g, int k) {
        int n = g.length;
        boolean[] yes = new boolean[k];
        for (int l = 0; l < n; l++) for (int r = l + 1; r < n; r++) for (int t = 0; t < n; t++) {
            if (g[t][l] != g[t][r]) continue;
            for (int b = t + 1; b < n; b++) if (g[b][l] == g[t][l] && g[b][r] == g[t][l]) yes[g[t][l] - 'A'] = true;
        }
        return yes;
    }

    /** For each pair of columns, counts the rows in which both have the same letter. */
    static boolean[] byColumns(char[][] g, int k) {
        int n = g.length;
        boolean[] yes = new boolean[k];
        for (int l = 0; l < n; l++) for (int r = l + 1; r < n; r++) {
            int[] rows = new int[k];
            for (int t = 0; t < n; t++) if (g[t][l] == g[t][r] && ++rows[g[t][l] - 'A'] == 2) yes[g[t][l] - 'A'] = true;
        }
        return yes;
    }

    static String text(boolean[] yes) {
        StringBuilder s = new StringBuilder();
        for (boolean y : yes) s.append(y ? 'Y' : 'N');
        return s.toString();
    }

    /** expected has one character per letter: Y or N. */
    static void check(char[][] g, int k, String expected) throws Exception {
        int n = g.length;
        if (n < 1 || n > 3000 || k < 1 || k > 26) throw new IllegalStateException("bad size: " + n + " " + k);
        if (!expected.matches("[YN]{" + k + "}")) throw new IllegalStateException("bad expected value: " + expected);
        StringBuilder in = new StringBuilder().append(n).append(' ').append(k).append('\n');
        for (char[] row : g) {
            if (row.length != n) throw new IllegalStateException("the grid is not a square");
            for (char c : row) if (c < 'A' || c >= 'A' + k) throw new IllegalStateException("bad letter: " + c);
            in.append(row).append('\n');
        }
        if (n <= 60 && !text(bruteForce(g, k)).equals(expected)) throw new IllegalStateException("bad expected value: " + expected);
        if (n > mostRows) return;
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != k) throw new AssertionError("expected " + k + " lines, got " + got.length);
        for (int x = 0; x < k; x++) {
            if (!got[x].equals(expected.charAt(x) == 'Y' ? "YES" : "NO")) {
                throw new AssertionError("n = " + n + ", letter " + (char) ('A' + x) + ": expected " + expected.charAt(x) + " but got " + got[x]);
            }
        }
        cases++;
    }

    static char[][] grid(String... rows) {
        char[][] g = new char[rows.length][];
        for (int r = 0; r < rows.length; r++) g[r] = rows[r].toCharArray();
        return g;
    }

    static char[][] random(int n, int k, Random random) {
        char[][] g = new char[n][n];
        for (char[] row : g) for (int c = 0; c < n; c++) row[c] = (char) ('A' + random.nextInt(k));
        return g;
    }

    /** The letters below min(p, k - 1) come from lines modulo p; the last letter fills everything else. */
    static char[][] lines(int n, int p, int k) {
        char[][] g = new char[n][n];
        for (int r = 0; r < n; r++) for (int c = 0; c < n; c++) {
            int s = k - 1;
            if (r < p * p && c < p * p) s = Math.min(s, Math.floorMod(c % p - (r / p) * (c / p) - r % p, p));
            g[r][c] = (char) ('A' + s);
        }
        return g;
    }

    static void refuse(int k, String expected, String... rows) throws Exception {
        try {
            check(grid(rows), k, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("allCorners")) mostRows = 40;
            if (m.getName().equals("compareRows")) mostRows = 400;
            if (m.getName().equals("hasSubgrid")) mostRows = 700;
        }
        refuse(1, "N");
        refuse(27, "N".repeat(27), "A");
        refuse(1, "N", "AB", "AA");
        refuse(1, "Y", "AA", "A");
        refuse(1, "N", "AA", "AA");

        // Examples, dry runs, edge cases and official tests
        check(grid("AAAA", "CBBC", "CBBE", "AAAA"), 5, "YYNNN");
        check(grid("ABA", "BAB", "ABA"), 2, "YN");
        check(grid("A"), 1, "N");
        check(grid("C"), 3, "NNN");
        check(grid("AA", "AA"), 1, "Y");
        check(grid("AB", "BA"), 2, "NN");
        check(grid("AAA", "ABB", "ABB"), 3, "NYN");
        check(grid("AAB", "BAA", "ABA"), 2, "NN");
        check(grid("ZAZ", "AAA", "ZAZ"), 26, "N".repeat(25) + "Y");
        check(grid("ABAB", "AABB", "BBBB", "BBBB"), 2, "NY");
        check(grid("CBCDCCDBCA", "DDACDDCACA", "DBBCDCBAAA", "DAABBACBDC", "ACDBACBBBA",
                "DDADCCCABA", "BCABDCABDC", "ADCBADCDAB", "CCBBBDDDCB", "BCDBDBDCAA"), 4, "YYYY");

        Random random = new Random(3360);
        for (int n = 1; n <= 40; n++) {
            for (int k : new int[] {1, 2, 5, 12, 26}) {
                char[][] g = random(n, k, random);
                check(g, k, text(bruteForce(g, k)));
            }
        }
        // Letters without a subgrid, although they are frequent
        for (int p : new int[] {3, 5, 7, 11, 13, 17, 19}) {
            int k = Math.min(26, p + 1), n = p * p;
            char[][] g = lines(n, p, k);
            check(g, k, "N".repeat(k));
            for (int t = 0; t < 5; t++) {                   // a few changes can create some subgrids
                g[random.nextInt(n)][random.nextInt(n)] = (char) ('A' + random.nextInt(k));
            }
            check(g, k, text(byColumns(g, k)));
        }
        check(lines(700, 23, 24), 24, "N".repeat(23) + "Y");
        for (int n : new int[] {63, 64, 65, 129}) {
            char[][] g = random(n, 26, random);
            check(g, 26, text(byColumns(g, 26)));
            for (char[] row : g) Arrays.fill(row, 'A');
            check(g, 1, "Y");
        }
        // The largest size
        if (mostRows == 3000) {
            int n = 3000;
            check(lines(n, 53, 26), 26, "N".repeat(25) + "Y");
            char[][] g = random(n, 26, random);
            check(g, 26, "Y".repeat(26));
            for (char[] row : g) Arrays.fill(row, 'A');
            check(g, 1, "Y");
            for (int r = 0; r < n; r++) for (int c = 0; c < n; c++) g[r][c] = (char) ('A' + (r + c) % 26);
            check(g, 26, "Y".repeat(26));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
