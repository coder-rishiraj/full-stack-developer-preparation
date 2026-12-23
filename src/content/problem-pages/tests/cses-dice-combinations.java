import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Dice Combinations page (run by `npm run problems:verify`).
 * Small sums are compared with a real enumeration of all throw sequences, larger ones with powers of a
 * 6 x 6 matrix, which shares no code with the page.
 * Slow rungs: the plain recursion (method "count") only gets n up to 20, because its calls double with
 * each step. The recursion with memory (method "remember") gets n up to 5,000, because of its depth.
 */
class Tests {
    static final long MOD = 1_000_000_007L;
    static int cases = 0;
    static int limit = 1_000_000;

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

    /** Goes through every sequence of 1 to n throws like an odometer, and counts those with sum n. */
    static long enumerate(int n) {
        long found = 0;
        for (int length = 1; length <= n; length++) {
            int[] dice = new int[length];
            java.util.Arrays.fill(dice, 1);
            while (true) {
                int sum = 0;
                for (int d : dice) sum += d;
                if (sum == n) found++;
                int i = 0;
                while (i < length && dice[i] == 6) dice[i++] = 1;
                if (i == length) break;
                dice[i]++;
            }
        }
        return found;
    }

    static long[][] multiply(long[][] a, long[][] b) {
        long[][] c = new long[6][6];
        for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 6; j++) {
                for (int k = 0; k < 6; k++) c[i][j] = (c[i][j] + a[i][k] * b[k][j]) % MOD;
            }
        }
        return c;
    }

    static long byMatrix(int n) {
        long[][] step = new long[6][6], total = new long[6][6];
        for (int i = 0; i < 6; i++) {
            step[0][i] = 1;
            if (i > 0) step[i][i - 1] = 1;
            total[i][i] = 1;
        }
        for (int left = n; left > 0; left >>= 1) {
            if ((left & 1) == 1) total = multiply(total, step);
            step = multiply(step, step);
        }
        return total[0][0];
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > 1_000_000) throw new IllegalStateException("bad n: " + n);
        if (n > limit) return;
        String want = "" + byMatrix(n), got = run(n + "\n").trim();
        if (!got.equals(want)) throw new AssertionError("n = " + n + ": expected " + want + " but got " + got);
        cases++;
    }

    static void check(int n, long expected) throws Exception {
        if (byMatrix(n) != expected) throw new IllegalStateException("bad expected value for " + n);
        check(n);
    }

    static void refuse(int n) throws Exception {
        try {
            check(n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("count")) limit = 20;
            if (m.getName().equals("remember")) limit = 5_000;
        }
        refuse(0);
        refuse(-3);
        refuse(1_000_001);

        // The reference itself, against a real enumeration
        for (int n = 1; n <= 8; n++) {
            if (enumerate(n) != byMatrix(n)) throw new IllegalStateException("the reference is wrong for " + n);
        }
        // Examples, dry runs, edge cases, and the official tests with their expected outputs
        long[] first = {1, 2, 4, 8, 16, 32, 63, 125, 248, 492};
        for (int n = 1; n <= 10; n++) check(n, first[n - 1]);
        check(40, 567401756);
        check(50, 660641036);
        // Around the first sums that need the modulus, and where six int summands overflow
        check(31, 867844316);
        check(32, 721441089);
        check(33, 414621003);
        for (int n = 11; n <= 60; n++) check(n);
        Random random = new Random(34);
        for (int t = 0; t < 60; t++) check(1 + random.nextInt(5_000));
        for (int t = 0; t < 15; t++) check(1 + random.nextInt(1_000_000));
        check(999_999, 511319454);
        check(1_000_000, 874273980);
        System.out.println("PASS " + cases + " cases");
    }
}
