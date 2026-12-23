import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the All Letter Subgrid Count II page (run by `npm run problems:verify`).
 * Small grids are compared with a brute force that asks for each rectangle and each letter whether it is inside, with
 * prefix sums. Large grids have answers that follow from a formula.
 * Slow rungs only get grids that they can finish: looking at every rectangle (method "hasAll") n up to 12, growing from
 * each left edge (method "grow") n up to 150, counting letters (method "countLetters") n up to 250, and the sum over sets
 * of missing letters (method "avoiding") at most 2 * 10^7 steps 2^k * n^2.
 */
class Tests {
    static int cases = 0;
    static int limit = 500;
    static boolean allSets = false;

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
        if (n < 1 || n > 500 || k < 1 || k > 26) throw new IllegalStateException("bad size: " + n + " " + k);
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
        if (rows.length > limit || allSets && (long) rows.length * rows.length << k > 20_000_000) return;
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

    /** A rectangle is good if each letter occurs in it. */
    static String brute(int k, String... rows) {
        int n = rows.length;
        int[][][] letters = totals(k, rows);
        long good = 0;
        for (int top = 0; top < n; top++) {
            for (int bottom = top + 1; bottom <= n; bottom++) {
                for (int left = 0; left < n; left++) {
                    for (int right = left + 1; right <= n; right++) {
                        int x = 0;
                        while (x < k && inside(letters[x], top, left, bottom, right) > 0) x++;
                        if (x == k) good++;
                    }
                }
            }
        }
        return "" + good;
    }

    /** The rectangles in a grid of size n whose height plus width is at least the given sum. */
    static long rectangles(int n, int least) {
        long sum = 0;
        for (long h = 1; h <= n; h++) {
            for (long w = Math.max(1, least - h); w <= n; w++) sum += (n - h + 1) * (n - w + 1);
        }
        return sum;
    }

    /** All A, but one B at the given place. */
    static String[] single(int n, int r, int c) {
        String[] rows = one(n);
        rows[r] = "A".repeat(c) + "B" + "A".repeat(n - c - 1);
        return rows;
    }

    /** All A, but the column c has the letter B. */
    static String[] stripe(int n, int c) {
        String[] rows = new String[n];
        Arrays.fill(rows, "A".repeat(c) + "B" + "A".repeat(n - c - 1));
        return rows;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("hasAll")) limit = 12;
            if (m.getName().equals("grow")) limit = 150;
            if (m.getName().equals("countLetters")) limit = 250;
            if (m.getName().equals("avoiding")) allSets = true;
        }
        refuse(1);
        refuse(0, "A");
        refuse(27, "A");
        refuse(2, "AB", "A");
        refuse(2, "AB", "AC");
        refuse(1, one(501));

        // The examples, the official test, and the edge cases
        check("70", 3, "ABBBC", "BBBBC", "BCAAA", "AAAAA", "AAAAA");
        check("8", 2, "AAB", "AAA", "AAA");
        check("1785", 2, "AAAAAAABAA", "AAAAABAAAA", "AAAAAAABAA", "AAAAAAAAAA", "AAAAAAAAAA",
                "AAAAAAAAAA", "AAAAABAAAA", "AAAABAAAAA", "AAABABAAAA", "BBAAAAAAAA");
        check("1", 1, "A");
        check("0", 2, "A");
        check("36", 1, one(3));
        check("0", 2, one(3));
        check("1", 4, "AB", "CD");
        check("6", 3, "ABC", "ABC", "ABC");
        check("6", 3, "AAA", "BBB", "CCC");
        check("" + rectangles(4, 3), 2, checkerboard(4, 2));
        Random random = new Random(46);
        for (int t = 0; t < 400; t++) {
            int n = 1 + random.nextInt(9), k = 1 + random.nextInt(5);
            compare(k, random(random, n, k, 1 + random.nextInt(6)));
            compare(k, blocks(random, n, k));
        }
        for (int t = 0; t < 6; t++) {
            compare(26, random(random, 12, 26, 1 + t % 2));
            compare(26, random(random, 35, 26, 1 + 10 * (t % 2)));
            compare(3, blocks(random, 35, 3));
            compare(4, stripes(35, 4, 1 + t));
        }

        // A rectangle of h rows and w columns of the checkerboard has the letters of h + w - 1 diagonals in a row
        for (int n : new int[] {12, 150, 250, 500}) {
            long lines = n * (n + 1) / 2;
            expect("" + rectangles(n, 27), 26, checkerboard(n, 26));
            expect("" + rectangles(n, 6), 5, checkerboard(n, 5));
            expect("" + lines * lines, 1, one(n));
            expect("0", 26, one(n));
            expect("0", 2, one(n));
            expect("" + (lines * (n / 2 + 1) * (n - n / 2) - lines), 2, stripe(n, n / 2));
            expect("" + ((long) n * n - 1), 2, single(n, 0, n - 1));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
