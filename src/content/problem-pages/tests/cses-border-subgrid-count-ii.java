import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Border Subgrid Count II page (run by `npm run problems:verify`).
 * Small grids are compared with a brute force that counts the letters on each border with prefix sums. Large grids have
 * answers that follow from a formula.
 * Slow rungs only get grids that they can finish: looking at each border (method "oneLetter") n up to 30, and checking
 * all pairs of corners with stored runs (method "countFrom") n up to 120.
 */
class Tests {
    static int cases = 0;
    static int limit = 500;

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

    /** A border is good if the rectangle without its inner part has as many cells of a letter as cells at all. */
    static String brute(int k, String... rows) {
        int n = rows.length;
        int[][][] letters = totals(k, rows);
        long[] good = new long[k];
        for (int top = 0; top < n; top++) {
            for (int bottom = top + 1; bottom <= n; bottom++) {
                for (int left = 0; left < n; left++) {
                    for (int right = left + 1; right <= n; right++) {
                        boolean hole = bottom - top > 2 && right - left > 2;
                        int cells = (bottom - top) * (right - left);
                        if (hole) cells -= (bottom - top - 2) * (right - left - 2);
                        for (int x = 0; x < k; x++) {
                            int found = inside(letters[x], top, left, bottom, right);
                            if (hole) found -= inside(letters[x], top + 1, left + 1, bottom - 1, right - 1);
                            if (found == cells) good[x]++;
                        }
                    }
                }
            }
        }
        return join(good);
    }

    static String[] allZ(int n) {
        String[] rows = new String[n];
        Arrays.fill(rows, "Z".repeat(n));
        return rows;
    }

    /** Rings around each other: the outer cells have A, the next ring B, and so on. */
    static String[] rings(int n, int k) {
        String[] rows = new String[n];
        for (int r = 0; r < n; r++) {
            StringBuilder row = new StringBuilder();
            for (int c = 0; c < n; c++) {
                int ring = Math.min(Math.min(r, c), Math.min(n - 1 - r, n - 1 - c));
                row.append((char) ('A' + ring % k));
            }
            rows[r] = row.toString();
        }
        return rows;
    }

    /** A frame of A, and only B inside. */
    static String[] frame(int n) {
        String[] rows = new String[n];
        Arrays.fill(rows, "A" + "B".repeat(n - 2) + "A");
        rows[0] = rows[n - 1] = "A".repeat(n);
        return rows;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("oneLetter")) limit = 30;
            if (m.getName().equals("countFrom")) limit = 120;
        }
        refuse(1);
        refuse(0, "A");
        refuse(27, "A");
        refuse(2, "AB", "A");
        refuse(2, "AB", "AC");
        refuse(1, one(501));

        // The examples, the official test, and the edge cases
        check("11 38 29", 3, "ABBBC", "ABABC", "ABBBC", "ABBBC", "CCCCC");
        check("21 1", 2, "AAA", "ABA", "AAA");
        check("1278 10", 2, "AAAAAAABAA", "AAAAABAAAA", "AAAAAAABAA", "AAAAAAAAAA", "AAAAAAAAAA",
                "AAAAAAAAAA", "AAAAABAAAA", "AAAABAAAAA", "AAABABAAAA", "BBAAAAAAAA");
        check("1", 1, "A");
        check("0 0 1", 3, "C");
        check("36 0", 2, one(3));
        check("8 8", 2, checkerboard(4, 2));
        check("6 6 6", 3, stripes(3, 3, 1));
        check("6 6 6", 3, "ABC", "ABC", "ABC");
        Random random = new Random(46);
        for (int t = 0; t < 400; t++) {
            int n = 1 + random.nextInt(9), k = 1 + random.nextInt(4);
            compare(k, random(random, n, k, 1 + random.nextInt(8)));
            compare(k, blocks(random, n, k));
        }
        for (int t = 0; t < 8; t++) {
            compare(3, random(random, 30, 3, 1 + 60 * (t % 2)));
            compare(3, blocks(random, 30, 3));
            compare(26, rings(23 + t, 1 + t));
            compare(26, stripes(30, 5, 1 + t));
        }

        for (int n : new int[] {30, 120, 500}) {
            long lines = n * (n + 1) / 2, inner = (n - 2) * (n - 1) / 2;
            expect("" + lines * lines, 1, one(n));
            expect("0 " + "0 ".repeat(24) + lines * lines, 26, allZ(n));
            expect(n * n / 2 + " " + n * n / 2, 2, checkerboard(n, 2));
            expect(n / 2 * lines + " " + n / 2 * lines, 2, stripes(n, 2, 1));
            // The four sides of the frame share four corner cells, and the frame itself is one more
            expect(4 * lines - 4 + 1 + " " + inner * inner, 2, frame(n));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
