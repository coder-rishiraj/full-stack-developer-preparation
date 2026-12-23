import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Filled Subgrid Count I page (run by `npm run problems:verify`).
 * Small grids are compared with a brute force that counts each letter in each square with prefix sums. Large grids
 * have answers that follow from a formula.
 * Slow rungs: checking every square from scratch (method "oneLetter") only gets n up to 40, growing each square
 * (method "grow") n up to 150, and climbing over the runs (method "climb") n up to 600.
 */
class Tests {
    static int cases = 0;
    static int limit = 3000;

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

    /** Builds the input text, and refuses a grid that the statement does not allow. */
    static String text(int k, String... rows) {
        int n = rows.length;
        if (n < 1 || n > 3000 || k < 1 || k > 26) throw new IllegalStateException("bad size: " + n + " " + k);
        StringBuilder text = new StringBuilder(n * (n + 1) + 20).append(n).append(' ').append(k).append('\n');
        for (String row : rows) {
            if (row.length() != n) throw new IllegalStateException("the grid is not a square");
            for (int c = 0; c < n; c++) {
                if (row.charAt(c) < 'A' || row.charAt(c) >= 'A' + k) throw new IllegalStateException("bad letter");
            }
            text.append(row).append('\n');
        }
        return text.toString();
    }

    static void refuse(int k, String... rows) {
        try {
            text(k, rows);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static String join(long[] values) {
        StringBuilder out = new StringBuilder();
        for (long v : values) out.append(v).append(' ');
        return out.toString().trim();
    }

    /** Compares the output token by token with the expected one. */
    static void expect(String want, int k, String... rows) throws Exception {
        String input = text(k, rows);
        if (rows.length > limit) return;
        String got = run(input).trim().replaceAll("\\s+", " ");
        if (!got.equals(want)) {
            throw new AssertionError("n = " + rows.length + ", k = " + k + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    /** Checks the page against the brute force of this file. */
    static void compare(int k, String... rows) throws Exception {
        expect(brute(k, rows), k, rows);
    }

    /** The same with a known answer, which the brute force has to confirm too. */
    static void check(String want, int k, String... rows) throws Exception {
        if (!brute(k, rows).equals(want)) throw new IllegalStateException("bad expected value: " + want);
        expect(want, k, rows);
    }

    static String[] one(int n) {
        String[] rows = new String[n];
        Arrays.fill(rows, "A".repeat(n));
        return rows;
    }

    /** Horizontal stripes of the given height, with the letters in turn. */
    static String[] stripes(int n, int k, int height) {
        String[] rows = new String[n];
        for (int r = 0; r < n; r++) rows[r] = String.valueOf((char) ('A' + r / height % k)).repeat(n);
        return rows;
    }

    /** The letters repeat along each row, and each row starts one letter later. */
    static String[] checkerboard(int n, int k) {
        String[] rows = new String[n];
        for (int r = 0; r < n; r++) {
            StringBuilder row = new StringBuilder();
            for (int c = 0; c < n; c++) row.append((char) ('A' + (r + c) % k));
            rows[r] = row.toString();
        }
        return rows;
    }

    /** Random letters. With "rare" above 1, letters other than A are that much rarer. */
    static String[] random(Random random, int n, int k, int rare) {
        String[] rows = new String[n];
        for (int r = 0; r < n; r++) {
            StringBuilder row = new StringBuilder();
            for (int c = 0; c < n; c++) row.append(random.nextInt(rare) > 0 ? 'A' : (char) ('A' + random.nextInt(k)));
            rows[r] = row.toString();
        }
        return rows;
    }

    /** Random blocks of one letter painted over each other. */
    static String[] blocks(Random random, int n, int k) {
        char[][] grid = new char[n][n];
        for (char[] row : grid) Arrays.fill(row, 'A');
        for (int t = 0; t < 2 * n; t++) {
            int r = random.nextInt(n), c = random.nextInt(n), h = random.nextInt(n) + 1, w = random.nextInt(n) + 1;
            char letter = (char) ('A' + random.nextInt(k));
            for (int i = r; i < Math.min(n, r + h / 2 + 1); i++) {
                for (int j = c; j < Math.min(n, c + w / 2 + 1); j++) grid[i][j] = letter;
            }
        }
        String[] rows = new String[n];
        for (int r = 0; r < n; r++) rows[r] = new String(grid[r]);
        return rows;
    }

    /** letters[x][r][c] = how often letter x occurs in the first r rows and the first c columns. */
    static int[][][] totals(int k, String... rows) {
        int n = rows.length;
        int[][][] letters = new int[k][n + 1][n + 1];
        for (int x = 0; x < k; x++) {
            for (int r = 0; r < n; r++) {
                int line = 0;
                for (int c = 0; c < n; c++) {
                    if (rows[r].charAt(c) == 'A' + x) line++;
                    letters[x][r + 1][c + 1] = letters[x][r][c + 1] + line;
                }
            }
        }
        return letters;
    }

    /** How often a letter occurs in the rows top..bottom - 1 and the columns left..right - 1. */
    static int inside(int[][] sum, int top, int left, int bottom, int right) {
        return sum[bottom][right] - sum[top][right] - sum[bottom][left] + sum[top][left];
    }

    /** A square is filled with a letter if it contains it size * size times. */
    static String brute(int k, String... rows) {
        int n = rows.length;
        int[][][] letters = totals(k, rows);
        long[] count = new long[k];
        for (int x = 0; x < k; x++) {
            for (int size = 1; size <= n; size++) {
                for (int r = 0; r + size <= n; r++) {
                    for (int c = 0; c + size <= n; c++) {
                        if (inside(letters[x], r, c, r + size, c + size) == size * size) count[x]++;
                    }
                }
            }
        }
        return join(count);
    }

    /** The number of squares inside a block of the given height and width. */
    static long squares(int height, int width) {
        long sum = 0;
        for (int size = 1; size <= Math.min(height, width); size++) sum += (long) (height - size + 1) * (width - size + 1);
        return sum;
    }

    /** The answer for stripes: each stripe is a block of its own. */
    static String forStripes(int n, int k, int height) {
        long[] count = new long[k];
        for (int top = 0; top < n; top += height) count[top / height % k] += squares(Math.min(height, n - top), n);
        return join(count);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("oneLetter")) limit = 40;
            if (m.getName().equals("grow")) limit = 150;
            if (m.getName().equals("climb")) limit = 600;
        }
        refuse(1);
        refuse(0, "A");
        refuse(27, "A");
        refuse(2, "AB", "A");
        refuse(2, "AB", "AC");

        // The examples, the official test, and the edge cases
        check("21 10 3", 3, "ABBBC", "BBBBC", "BCAAA", "AAAAA", "AAAAA");
        check("14 0", 2, one(3));
        check("198 9", 2, "AAAAAAABAA", "AAAAABAAAA", "AAAAAAABAA", "AAAAAAAAAA", "AAAAAAAAAA",
                "AAAAAAAAAA", "AAAAABAAAA", "AAAABAAAAA", "AAABABAAAA", "BBAAAAAAAA");
        check("1", 1, "A");
        check("0 0 1", 3, "C");
        check("8 8", 2, checkerboard(4, 2));
        check("3 1", 2, "BA", "AA");
        check("11 1", 2, "BAA", "AAA", "AAA");
        check("2 0 2", 3, "AC", "CA");
        Random random = new Random(46);
        for (int t = 0; t < 300; t++) {
            int n = 1 + random.nextInt(9), k = 1 + random.nextInt(4);
            compare(k, random(random, n, k, 1 + random.nextInt(6)));
            compare(k, blocks(random, n, k));
        }
        for (int t = 0; t < 6; t++) {
            compare(26, random(random, 30, 26, 1 + 40 * (t % 2)));
            compare(3, blocks(random, 30, 3));
        }
        for (int n : new int[] {40, 41, 149}) expect("" + squares(n, n), 1, one(n));
        expect(forStripes(40, 3, 7), 3, stripes(40, 3, 7));
        expect(forStripes(600, 26, 11), 26, stripes(600, 26, 11));

        // Around the largest int, and the largest grids
        expect("2146682110", 1, one(1860));
        expect("2150145431", 1, one(1861));
        expect("9004500500 0", 2, one(3000));
        expect(forStripes(3000, 2, 1500), 2, stripes(3000, 2, 1500));
        expect(forStripes(3000, 26, 7), 26, stripes(3000, 26, 7));
        expect("4500000 4500000", 2, checkerboard(3000, 2));
        System.out.println("PASS " + cases + " cases");
    }
}
