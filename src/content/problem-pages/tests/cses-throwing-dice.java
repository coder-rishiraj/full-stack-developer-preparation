import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Throwing Dice page (run by `npm run problems:verify`).
 * Small sums are compared with a list of all rows of throws, sums up to 2,000,000 with a running sum of six
 * numbers, and large sums with a quotient of polynomials (exact, in BigInteger). None of them uses a matrix.
 * Slow rungs: the plain recursion (method "ways") only gets sums up to 20, and the loop over all sums
 * (method "step") only sums up to 3,000,000.
 */
class Tests {
    static final long MOD = 1_000_000_007;
    static int cases = 0;
    static long largest = Long.MAX_VALUE;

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
        return buf.toString("US-ASCII").trim();
    }

    static void guard(long n) {
        if (n < 1 || n > 1_000_000_000_000_000_000L) throw new IllegalStateException("bad sum: " + n);
    }

    static void check(long n, long expected) throws Exception {
        guard(n);
        if (expected < 0 || expected >= MOD) throw new IllegalStateException("bad expected value");
        if (n > largest) return;
        String got = run(n + "\n");
        if (!got.equals("" + expected)) throw new AssertionError("n = " + n + ": expected " + expected + " but got " + got);
        cases++;
    }

    static void refuse(long n) throws Exception {
        try {
            check(n, 1);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n);
    }

    /** Throws one die after the other and counts the rows that reach exactly n. */
    static int list(int sum, int n) {
        if (sum >= n) return sum == n ? 1 : 0;
        int count = 0;
        for (int die = 1; die <= 6; die++) count += list(sum + die, n);
        return count;
    }

    /** Coefficient of x^n in 1 / (1 - x - x^2 - ... - x^6), by halving n. */
    static long quotient(long n) {
        BigInteger p = BigInteger.valueOf(MOD);
        BigInteger[] top = new BigInteger[6], bottom = new BigInteger[7];
        for (int i = 0; i < 6; i++) top[i] = i == 0 ? BigInteger.ONE : BigInteger.ZERO;
        for (int i = 0; i < 7; i++) bottom[i] = BigInteger.valueOf(i == 0 ? 1 : -1);
        for (; n > 0; n /= 2) {
            BigInteger[] mirror = bottom.clone();
            for (int i = 1; i < 7; i += 2) mirror[i] = mirror[i].negate();
            BigInteger[] a = times(top, mirror, p), b = times(bottom, mirror, p);
            for (int i = 0; i < 6; i++) top[i] = a[2 * i + (int) (n % 2)];
            for (int i = 0; i < 7; i++) bottom[i] = b[2 * i];
        }
        return top[0].multiply(bottom[0].modInverse(p)).mod(p).longValue();
    }

    static BigInteger[] times(BigInteger[] a, BigInteger[] b, BigInteger p) {
        BigInteger[] c = new BigInteger[a.length + b.length - 1];
        java.util.Arrays.fill(c, BigInteger.ZERO);
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < b.length; j++) c[i + j] = c[i + j].add(a[i].multiply(b[j])).mod(p);
        }
        return c;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("ways")) largest = 20;
            if (m.getName().equals("step")) largest = 3_000_000;
        }
        refuse(0);
        refuse(-1);
        refuse(1_000_000_000_000_000_001L);

        // the example, the dry runs, the edge cases, and the official tests
        long[][] known = {{1, 1}, {2, 2}, {3, 4}, {4, 8}, {5, 16}, {6, 32}, {7, 63}, {8, 125}, {9, 248}, {10, 492},
                {20, 463968}, {31, 867844316}, {32, 721441089}, {2601346770L, 0}, {25663878706723543L, 82282995}};
        for (long[] k : known) check(k[0], k[1]);
        for (int n = 1; n <= 10; n++) check(n, list(0, n));

        // a running sum for all sums up to 2,000,000; some of them are tested
        int size = 2_000_000;
        long[] w = new long[size + 1];
        w[0] = 1;
        long sum = 1;
        for (int s = 1; s <= size; s++) {
            w[s] = sum;
            sum = (sum + w[s] + MOD - (s >= 6 ? w[s - 6] : 0)) % MOD;
        }
        for (int n = 1; n <= 200; n++) check(n, w[n]);
        Random random = new Random(54);
        for (int i = 0; i < 40; i++) {
            int n = 1 + random.nextInt(size);
            if (quotient(n) != w[n]) throw new IllegalStateException("the two references differ");
            check(n, w[n]);
        }
        check(size, w[size]);

        // large sums: the limits, powers of two and their neighbours, random numbers
        for (long n : new long[] {1_000_000_000_000_000_000L, 999_999_999_999_999_999L, MOD - 1, MOD, MOD + 1}) check(n, quotient(n));
        for (int bit = 25; bit < 60; bit++) for (long d = -1; d <= 1; d++) if ((1L << bit) + d <= 1_000_000_000_000_000_000L) check((1L << bit) + d, quotient((1L << bit) + d));
        for (int i = 0; i < 500; i++) {
            long n = 1 + (long) (random.nextDouble() * Math.pow(10, 1 + random.nextInt(18)));
            n = Math.min(n, 1_000_000_000_000_000_000L);
            check(n, quotient(n));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
