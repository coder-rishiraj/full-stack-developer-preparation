import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Counting Tilings page (run by `npm run problems:verify`).
 * The reference is not a table over borders: it is the determinant method of Kasteleyn. Colour the grid like a
 * chessboard, put 1 for a lying and (-1)^column for a standing pair of neighbours into a matrix (black cells times
 * white cells). All coverings then have the same sign in the determinant, and that sign is read off one covering.
 * Grids with at most 30 cells are also counted by a plain search.
 * Slow rungs, recognised by a method name: "fill" (Approach 1) finds coverings one by one, so it only gets grids
 * with at most 42 cells. "testPairs" (Approach 2) gets everything with m * 4^n up to 2 * 10^8, and the
 * largest input 10 x 1000 once.
 */
class Tests {
    static final long MOD = 1_000_000_007L;
    static int cases = 0;
    static boolean search = false, pairs = false;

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

    static long inverse(long a) {
        long r = 1;
        for (long e = MOD - 2; e > 0; e >>= 1, a = a * a % MOD) if ((e & 1) == 1) r = r * a % MOD;
        return r;
    }

    /** Cells are numbered down each column; a black and the white cell with the same index are close together. */
    static long determinant(int n, int m) {
        if (n * m % 2 == 1) return 0;
        int half = n * m / 2;
        int[] index = new int[n * m];
        int black = 0, white = 0;
        for (int c = 0; c < n * m; c++) index[c] = (c % n + c / n) % 2 == 0 ? black++ : white++;
        int reach = 2 * n + 2, width = 3 * reach;           // row i holds the columns i - reach .. i + 2 * reach
        long[][] a = new long[half][width];
        for (int c = 0; c < n * m; c++) {
            int row = c % n, col = c / n;
            if ((row + col) % 2 != 0) continue;
            int i = index[c];
            long stand = col % 2 == 0 ? 1 : MOD - 1;
            if (col > 0) a[i][index[c - n] - i + reach] = 1;
            if (col + 1 < m) a[i][index[c + n] - i + reach] = 1;
            if (row > 0) a[i][index[c - 1] - i + reach] = stand;
            if (row + 1 < n) a[i][index[c + 1] - i + reach] = stand;
        }
        long sign = sign(n, m, index, half), det = sign;
        for (int k = 0; k < half; k++) {
            int p = k;
            while (p < half && p <= k + reach && a[p][k - p + reach] == 0) p++;
            if (p == half || p > k + reach) return 0;
            if (p != k) {                                   // swap the rows k and p, from column k on
                for (int col = k; col <= k + 2 * reach - 1; col++) {
                    int x = col - k + reach, y = col - p + reach;
                    long t = a[k][x];
                    a[k][x] = a[p][y];
                    a[p][y] = t;
                }
                det = MOD - det;
            }
            det = det * a[k][reach] % MOD;
            long inv = inverse(a[k][reach]);
            for (int r = k + 1; r < half && r <= k + reach; r++) {
                long f = a[r][k - r + reach] * inv % MOD;
                if (f == 0) continue;
                for (int col = k; col <= k + 2 * reach - 1; col++) {
                    int y = col - r + reach;
                    a[r][y] = (a[r][y] + (MOD - f) * a[k][col - k + reach]) % MOD;
                }
            }
        }
        return det;
    }

    /** The sign of the covering with only lying tiles (m even) or only standing tiles (n even). */
    static long sign(int n, int m, int[] index, int half) {
        int[] partner = new int[half];
        boolean minus = false;
        for (int c = 0; c < n * m; c++) {
            int row = c % n, col = c / n;
            if ((row + col) % 2 != 0) continue;
            if (m % 2 == 0) {
                partner[index[c]] = index[col % 2 == 0 ? c + n : c - n];
            } else {
                partner[index[c]] = index[row % 2 == 0 ? c + 1 : c - 1];
                if (col % 2 == 1) minus = !minus;
            }
        }
        boolean[] seen = new boolean[half];
        for (int i = 0; i < half; i++) {
            int length = 0;
            for (int j = i; !seen[j]; j = partner[j]) {
                seen[j] = true;
                length++;
            }
            if (length > 0 && length % 2 == 0) minus = !minus;
        }
        return minus ? MOD - 1 : 1;
    }

    static long plain(int n, int m, boolean[] used, int cell) {
        while (cell < n * m && used[cell]) cell++;
        if (cell == n * m) return 1;
        long ways = 0;
        used[cell] = true;
        if (cell % m + 1 < m && !used[cell + 1]) {          // here the cells run along the rows
            used[cell + 1] = true;
            ways += plain(n, m, used, cell + 2);
            used[cell + 1] = false;
        }
        if (cell + m < n * m) {
            used[cell + m] = true;
            ways += plain(n, m, used, cell + 1);
            used[cell + m] = false;
        }
        used[cell] = false;
        return ways;
    }

    static void check(int n, int m, boolean always) throws Exception {
        if (n < 1 || n > 10 || m < 1 || m > 1000) throw new IllegalStateException("bad size " + n + " " + m);
        long want = determinant(n, m);
        if (n * m <= 30 && plain(n, m, new boolean[n * m], 0) != want) {
            throw new IllegalStateException("the references differ: " + n + " " + m);
        }
        if (search && n * m > 42) return;
        if (pairs && !always && (double) m * (1 << (2 * n)) > 2e8) return;
        String got = run(n + " " + m + "\n").trim();
        if (!got.equals("" + want)) throw new AssertionError(n + " " + m + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(int n, int m, long want) throws Exception {
        if (determinant(n, m) != want) throw new IllegalStateException("bad expected value for " + n + " " + m);
        check(n, m, n * m == 10_000);
    }

    static void refuse(int n, int m) throws Exception {
        try {
            check(n, m, false);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + m);
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("fill")) search = true;
            if (method.getName().equals("testPairs")) pairs = true;
        }
        refuse(0, 5);
        refuse(11, 2);
        refuse(3, 1001);
        refuse(3, 0);

        expect(4, 7, 781);                                  // the CSES example
        expect(3, 2, 3);                                    // Example 2 and the dry runs
        // Edge cases
        expect(1, 1, 0);
        expect(1, 2, 1);
        expect(2, 1, 1);
        expect(10, 1, 1);
        expect(9, 999, 0);
        expect(10, 1000, 789_797_918);
        // Other values from the page and from the official CSES tests
        expect(3, 4, 11);
        expect(4, 6, 281);
        expect(6, 4, 281);
        expect(1, 999, 0);
        expect(1, 1000, 1);
        expect(7, 50, 217_283_915);
        expect(8, 123, 391_705_009);
        expect(9, 1000, 296_820_210);
        expect(2, 44, 134_903_163);                         // the first grid with 2 rows above the modulus

        for (int n = 1; n <= 10; n++) for (int m = 1; m <= 12; m++) check(n, m, false);
        Random random = new Random(2181);
        for (int t = 0; t < 40; t++) check(1 + random.nextInt(10), 1 + random.nextInt(300), false);
        for (int n = 1; n <= 10; n++) check(n, 1000 - n % 2, false);
        System.out.println("PASS " + cases + " cases");
    }
}
