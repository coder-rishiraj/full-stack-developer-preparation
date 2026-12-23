import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Corner Subgrid Count page (run by `npm run problems:verify`).
 * Small grids are compared with a check of all four corners. Larger grids are compared with a count over
 * pairs of columns (the page works on pairs of rows), or with a formula.
 * Slow rungs: the program with four loops (method "allCorners") gets n up to 40, and the one that compares
 * two rows square by square (method "commonColumns" on char arrays) n up to 400. The program that counts
 * pairs of columns (method "addPairs") gets every size, but at most 200 million pairs of black squares.
 */
class Tests {
    static int cases = 0;
    static int mostRows = 3000;
    static long mostPairs = Long.MAX_VALUE;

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

    /** Every subgrid, all four corners. */
    static long bruteForce(boolean[][] g) {
        int n = g.length;
        long total = 0;
        for (int l = 0; l < n; l++) for (int r = l + 1; r < n; r++) for (int t = 0; t < n; t++) {
            if (!g[t][l] || !g[t][r]) continue;
            for (int b = t + 1; b < n; b++) if (g[b][l] && g[b][r]) total++;
        }
        return total;
    }

    /** Pairs of columns, with 32 rows in an int. */
    static long byColumns(boolean[][] g) {
        int n = g.length;
        int[][] column = new int[n][n / 32 + 1];
        for (int r = 0; r < n; r++) for (int c = 0; c < n; c++) if (g[r][c]) column[c][r >> 5] |= 1 << (r & 31);
        long total = 0;
        for (int a = 0; a < n; a++) for (int b = 0; b < a; b++) {
            long common = 0;
            for (int w = 0; w < column[a].length; w++) common += Integer.bitCount(column[a][w] & column[b][w]);
            total += common * (common - 1) / 2;
        }
        return total;
    }

    static void check(boolean[][] g, long expected) throws Exception {
        int n = g.length;
        if (n < 1 || n > 3000) throw new IllegalStateException("bad n: " + n);
        long pairs = 0;
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (boolean[] row : g) {
            if (row.length != n) throw new IllegalStateException("the grid is not a square");
            long black = 0;
            for (boolean b : row) {
                in.append(b ? '1' : '0');
                if (b) black++;
            }
            in.append('\n');
            pairs += black * (black - 1) / 2;
        }
        if (n <= 60 && bruteForce(g) != expected) throw new IllegalStateException("bad expected value: " + expected);
        if (n > mostRows || pairs > mostPairs) return;
        String got = run(in.toString()).trim();
        if (!got.equals("" + expected)) throw new AssertionError("n = " + n + ": expected " + expected + " but got " + got);
        cases++;
    }

    static boolean[][] grid(String... rows) {
        boolean[][] g = new boolean[rows.length][];
        for (int r = 0; r < rows.length; r++) {
            g[r] = new boolean[rows[r].length()];
            for (int c = 0; c < g[r].length; c++) g[r][c] = rows[r].charAt(c) == '1';
        }
        return g;
    }

    static boolean[][] random(int n, double black, Random random) {
        boolean[][] g = new boolean[n][n];
        for (boolean[] row : g) for (int c = 0; c < n; c++) row[c] = random.nextDouble() < black;
        return g;
    }

    static long choose2(long c) {
        return c * (c - 1) / 2;
    }

    static void refuse(long expected, String... rows) throws Exception {
        try {
            check(grid(rows), expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("allCorners")) mostRows = 40;
            if (m.getName().equals("commonColumns") && m.getParameterTypes()[0] == char[].class) mostRows = 400;
            if (m.getName().equals("addPairs")) mostPairs = 200_000_000;
        }
        refuse(0);
        refuse(0, "10", "1");
        refuse(2, "11", "11");

        // Examples, dry runs, edge cases and official tests
        check(grid("00010", "11111", "00110", "11001", "00010"), 4);
        check(grid("111", "111", "111"), 9);
        check(grid("1"), 0);
        check(grid("0"), 0);
        check(grid("11", "11"), 1);
        check(grid("11", "10"), 0);
        check(grid("000", "000", "000"), 0);
        check(grid("111", "100", "100"), 0);
        check(grid("1001", "0000", "0000", "1001"), 1);
        check(grid("10001", "11101", "11001", "10111", "01001"), 12);
        check(grid("0011011011", "1010001000", "1000100000", "1111011001", "0000110101",
                "0001011100", "1001011000", "1000101010", "1000110111", "0101010011"), 77);

        Random random = new Random(2137);
        for (int n = 1; n <= 40; n++) {
            for (double black : new double[] {0.2, 0.5, 0.9}) {
                boolean[][] g = random(n, black, random);
                check(g, bruteForce(g));
            }
        }
        // Around the word size: all black, and one subgrid with its corners in the last columns
        for (int n : new int[] {63, 64, 65, 127, 128, 129, 400}) {
            boolean[][] all = new boolean[n][n], corners = new boolean[n][n];
            for (boolean[] row : all) Arrays.fill(row, true);
            check(all, choose2(n) * choose2(n));
            corners[0][0] = corners[0][n - 1] = corners[n - 1][0] = corners[n - 1][n - 1] = true;
            check(corners, 1);
            boolean[][] g = random(n, 0.5, random);
            check(g, byColumns(g));
        }
        // Larger sizes: a checkerboard, random, all black, and few black squares
        boolean[][] board = new boolean[1000][1000], all = new boolean[3000][3000];
        for (int r = 0; r < 1000; r++) for (int c = 0; c < 1000; c++) board[r][c] = (r + c) % 2 == 0;
        for (boolean[] row : all) Arrays.fill(row, true);
        check(board, 2 * choose2(500) * choose2(500));
        boolean[][] half = random(1000, 0.5, random);
        check(half, byColumns(half));
        check(all, 20_236_502_250_000L);
        if (mostRows == 3000) {
            boolean[][] few = random(3000, 0.02, random);
            check(few, byColumns(few));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
