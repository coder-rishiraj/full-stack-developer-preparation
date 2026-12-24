import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Tests for every "public class Main" on the Counting Bishops page (run by `npm run problems:verify`).
 * n <= 6: all legal placements are listed, for every k. All n: the numbers for one colour are read off a polynomial
 * (a product over the diagonals, taken apart by repeated differences), which shares no code with the page.
 * Slow rungs: the program that decides square by square (method "place") gets n <= 5, the one with a number per set
 * (method "addDiagonal") gets n <= 9. The third one gets everything, also n = 500 and k = 250,000.
 */
class Tests {
    static final long P = 1_000_000_007;
    static int cases = 0;
    static int largest = 500;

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

    static void check(int n, int k, long want) throws Exception {
        if (n < 1 || n > 500 || k < 1 || k > n * n) throw new IllegalStateException("bad input: " + n + " " + k);
        if (k == 1 && want != n * n) throw new IllegalStateException("one bishop has n * n squares");
        if (k > Math.max(1, 2 * n - 2) && want != 0) throw new IllegalStateException("too many bishops");
        if (n > largest) return;
        String got = run(n + " " + k + "\n").trim();
        if (!got.equals("" + want)) throw new AssertionError(n + " " + k + ": expected " + want + " but got " + got);
        cases++;
    }

    static void refuse(int n, int k, long want) throws Exception {
        try {
            check(n, k, want);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + k);
    }

    /** Lists all placements: every bishop stands on a later square than the one before. */
    static void list(int n, int from, int[] squares, int size, long[] found) {
        found[size]++;
        for (int s = from; s < n * n; s++) {
            boolean good = true;
            for (int i = 0; i < size; i++) {
                if (Math.abs(squares[i] / n - s / n) == Math.abs(squares[i] % n - s % n)) good = false;
            }
            if (!good) continue;
            squares[size] = s;
            list(n, s + 1, squares, size + 1, found);
        }
    }

    static long power(long a, long b) {
        long result = 1;
        for (a %= P; b > 0; b /= 2, a = a * a % P) if (b % 2 == 1) result = result * a % P;
        return result;
    }

    /** product of (x + length_i - i + 1) = sum of r_j * x(x-1)...(x-(m-j)+1), for lengths in increasing order. */
    static long[] colour(int n, int parity) {
        int[] lengths = new int[n];
        int m = 0;
        for (int sum = 0; sum <= 2 * n - 2; sum++) {
            if (sum % 2 == parity) lengths[m++] = Math.min(sum, 2 * n - 2 - sum) + 1;
        }
        lengths = Arrays.copyOf(lengths, m);
        Arrays.sort(lengths);
        long[] value = new long[m + 1];
        for (int x = 0; x <= m; x++) {
            value[x] = 1;
            for (int i = 0; i < m; i++) value[x] = value[x] * (x + lengths[i] - i + P) % P;
        }
        long[] r = new long[2 * n + 1];
        long factorial = 1;
        for (int j = 0; j <= m; j++) {
            r[m - j] = value[0] * power(factorial, P - 2) % P;
            for (int x = 0; x < m - j; x++) value[x] = (value[x + 1] - value[x] + P) % P;
            factorial = factorial * (j + 1) % P;
        }
        return r;
    }

    static long[] formula(int n) {
        long[] a = colour(n, 0), b = colour(n, 1), all = new long[2 * n + 1];
        for (int k = 0; k <= 2 * n; k++) {
            for (int i = 0; i <= k; i++) all[k] = (all[k] + a[i] * b[k - i]) % P;
        }
        return all;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("place")) largest = 5;
            if (m.getName().equals("addDiagonal")) largest = 9;
        }
        refuse(0, 1, 0);
        refuse(501, 1, 251001);
        refuse(3, 0, 1);
        refuse(3, 10, 0);
        refuse(3, 1, 8);
        refuse(3, 5, 1);

        // Examples, dry runs, edge cases of the page, some official tests
        check(5, 4, 2728);
        check(2, 2, 4);
        check(1, 1, 1);
        check(3, 2, 26);
        check(4, 6, 16);
        check(4, 7, 0);
        check(2, 3, 0);
        check(2, 4, 0);
        check(8, 8, 22522960);
        check(123, 42, 513304382);
        check(500, 500, 145760489);
        check(500, 998, 390483007);
        check(500, 999, 0);
        check(500, 250000, 0);

        for (int n = 1; n <= 6; n++) {
            long[] found = new long[2 * n + 1];
            list(n, 0, new int[2 * n + 1], 0, found);
            if (!Arrays.equals(found, formula(n))) throw new IllegalStateException("the references differ for n = " + n);
            for (int k = 1; k <= n * n; k++) check(n, k, k <= 2 * n ? found[k] : 0);
        }
        for (int n = 7; n <= 40; n++) {
            long[] want = formula(n);
            for (int k = 1; k <= 2 * n; k++) check(n, k, want[k]);
            check(n, n * n, 0);
        }
        for (int n : new int[] {99, 100, 255, 256, 499, 500}) {
            long[] want = formula(n);
            for (int k : new int[] {1, 2, n / 2, n - 1, n, n + 1, 3 * n / 2, 2 * n - 3, 2 * n - 2, 2 * n - 1, 2 * n}) {
                check(n, k, want[k]);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
