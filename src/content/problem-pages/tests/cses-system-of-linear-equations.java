import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the System of Linear Equations page (run by `npm run problems:verify`).
 * Many solutions can be right, so a printed solution is put into every equation. Whether a solution exists is known
 * without elimination: for small systems from determinants of all square parts (the rank with and without the
 * right side), for large ones from the way they are built (a chosen solution, or a sum of rows with a wrong right side).
 * Slow rung: the program that copies the system for every unknown (method "substitute") needs hundreds of
 * megabytes for the largest input, so it only gets systems with n * m up to 40,000.
 */
class Tests {
    static final long P = 1_000_000_007;
    static int cases = 0;
    static boolean copies;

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

    /** Returns null if the output is right, and otherwise what is wrong. */
    static String judge(long[][] a, boolean solvable, String printed) {
        int m = a[0].length - 1;
        String[] got = printed.trim().split("\\s+");
        if (got.length == 1 && got[0].equals("-1")) return solvable ? "-1, but there is a solution" : null;
        if (!solvable) return "a solution was printed, but there is none";
        if (got.length != m) return "expected " + m + " numbers, got " + got.length;
        long[] x = new long[m];
        for (int j = 0; j < m; j++) {
            x[j] = Long.parseLong(got[j]);
            if (x[j] < 0 || x[j] >= P) return "number out of range: " + x[j];
        }
        for (int i = 0; i < a.length; i++) if (left(a[i], x) != a[i][m]) return "equation " + (i + 1) + " is not satisfied";
        return null;
    }

    static long left(long[] row, long[] x) {
        long sum = 0;
        for (int j = 0; j < x.length; j++) sum = (sum + row[j] * x[j]) % P;
        return sum;
    }

    static void check(long[][] a, boolean solvable) throws Exception {
        int n = a.length, m = n == 0 ? 0 : a[0].length - 1;
        if (n < 1 || n > 500 || m < 1 || m > 500) throw new IllegalStateException("bad size");
        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (long[] row : a) {
            if (row.length != m + 1) throw new IllegalStateException("rows of different length");
            for (long v : row) {
                if (v < 0 || v >= P) throw new IllegalStateException("bad value: " + v);
                in.append(v).append(' ');
            }
            in.append('\n');
        }
        if (n <= 4 && m <= 4 && solvable != (rank(a, m) == rank(a, m + 1))) throw new IllegalStateException("wrong expectation");
        if (copies && n * m > 40_000) return;
        String wrong = judge(a, solvable, run(in.toString()));
        if (wrong != null) throw new AssertionError(wrong + (in.length() < 300 ? " for\n" + in : ""));
        cases++;
    }

    static void refuse(long[][] a, boolean solvable) throws Exception {
        try {
            check(a, solvable);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** The size of the largest square part with a determinant other than 0, using the first `columns` columns. */
    static int rank(long[][] a, int columns) {
        int best = 0;
        for (int r = 1; r < 1 << a.length; r++) {
            for (int c = 1; c < 1 << columns; c++) {
                int size = Integer.bitCount(r);
                if (size > best && size == Integer.bitCount(c) && determinant(a, r, c) != 0) best = size;
            }
        }
        return best;
    }

    /** Expansion along the first chosen row. */
    static long determinant(long[][] a, int rows, int columns) {
        if (rows == 0) return 1;
        int r = Integer.numberOfTrailingZeros(rows);
        long sum = 0, sign = 1;
        for (int c = 0; c < a[0].length; c++) {
            if ((columns >> c & 1) == 0) continue;
            sum = (sum + sign * a[r][c] % P * determinant(a, rows & rows - 1, columns ^ 1 << c)) % P;
            sign = P - sign;
        }
        return sum;
    }

    /** A solvable system. Only `rank` rows are free, the others are sums of multiples of them. */
    static long[][] build(Random random, int n, int m, int rank, int zerosOfTen) {
        long[][] a = new long[n][m + 1];
        long[] x = new long[m];
        for (int j = 0; j < m; j++) x[j] = random.nextInt((int) P);
        for (int i = 0; i < n; i++) {
            if (i < rank) {
                for (int j = 0; j < m; j++) a[i][j] = random.nextInt(10) < zerosOfTen ? 0 : random.nextInt((int) P);
                a[i][m] = left(a[i], x);
            } else {
                for (int k = 0; k < 3; k++) {
                    long[] from = a[random.nextInt(rank)];
                    long factor = random.nextInt((int) P);
                    for (int j = 0; j <= m; j++) a[i][j] = (a[i][j] + factor * from[j]) % P;
                }
            }
        }
        return a;
    }

    static void shuffle(Random random, long[][] a) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            long[] row = a[i];
            a[i] = a[j];
            a[j] = row;
        }
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) copies |= method.getName().equals("substitute");
        refuse(new long[0][], true);
        refuse(new long[][] {{1, P}}, true);
        refuse(new long[][] {{1, -1}}, true);
        refuse(new long[][] {{0, 1}}, true);
        refuse(new long[][] {{1, 1}}, false);
        refuse(new long[501][2], true);
        long[][] example = {{2, 0, 1, 7}, {1, 2, 0, 0}, {1, 3, 1, 2}};
        if (judge(example, true, "2 1000000006 3") != null || judge(example, true, "2 1000000006 4") == null
                || judge(example, true, "-1") == null || judge(example, true, "2 -1 3") == null) {
            throw new IllegalStateException("the judge is wrong");
        }

        // Examples, dry runs and edge cases of the page
        check(example, true);
        check(new long[][] {{0, 2, 4, 6}, {1, 1, 1, 6}}, true);
        check(new long[][] {{1, 2, 2}, {1, 2, 3}}, false);
        check(new long[][] {{1, 2, 1, 4}, {2, 4, 3, 9}}, true);
        check(new long[][] {{1, 2, 3}, {2, 4, 6}, {3, 6, 9}}, true);
        check(new long[][] {{1, 2}, {1, 2}, {1, 3}}, false);
        check(new long[][] {{0, 0}}, true);
        check(new long[][] {{0, 5}}, false);
        check(new long[][] {{3, 1}}, true);
        check(new long[][] {{0, 0, 0}, {0, 0, 0}}, true);
        check(new long[][] {{P - 1, P - 1, P - 1}, {P - 1, 1, 0}}, true);
        check(new long[][] {{1, 2, 5, 1, 8}, {0, 1, 2, 1, 3}, {1, 0, 1, 1, 4}}, true);

        // Small random systems: solvable or not is decided with determinants
        Random random = new Random(3154);
        long[] values = {0, 0, 1, 2, 3, P - 1, P - 2, 500_000_004};
        for (int round = 0; round < 6000; round++) {
            int n = 1 + random.nextInt(4), m = 1 + random.nextInt(4), kinds = 2 + random.nextInt(values.length - 1);
            long[][] a = new long[n][m + 1];
            for (long[] row : a) for (int j = 0; j <= m; j++) row[j] = values[random.nextInt(kinds)];
            check(a, rank(a, m) == rank(a, m + 1));
        }
        // Medium and large systems with a known answer
        int[][] sizes = {{30, 30, 30}, {60, 20, 20}, {20, 60, 20}, {50, 50, 25}, {200, 200, 200}, {200, 200, 90},
            {1, 500, 1}, {500, 1, 1}, {500, 500, 500}, {500, 500, 250}, {500, 300, 300}, {300, 500, 300}};
        for (int[] s : sizes) {
            for (int zeros = 0; zeros <= (s[0] * s[1] > 40_000 ? 0 : 9); zeros += 3) {
                long[][] a = build(random, s[0], s[1], s[2], zeros);
                shuffle(random, a);
                check(a, true);
                if (s[2] < s[0]) {                          // spoil a row that depends on the others
                    long[][] b = build(random, s[0], s[1], s[2], zeros);
                    b[s[0] - 1][s[1]] = (b[s[0] - 1][s[1]] + 1) % P;
                    shuffle(random, b);
                    check(b, false);
                }
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
