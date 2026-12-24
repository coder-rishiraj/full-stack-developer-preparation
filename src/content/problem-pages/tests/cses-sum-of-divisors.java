import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Sum of Divisors page (run by `npm run problems:verify`).
 * Up to 2,000,000 the reference is a table of divisor sums, filled over multiples. Larger answers are compared with
 * the sum of T(n / e) over all partners e, where T(m) = 1 + ... + m is computed with BigInteger.
 * Slow rungs: the program that finds the divisors of each number (method "sigma") only gets n <= 5,000, the one
 * that visits every divisor (method "eachDivisor") only n <= 10^7. The others get every n up to 10^12.
 */
class Tests {
    static int cases = 0;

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

    /** Compares token by token, so spaces and line ends do not matter. */
    static void compare(String input, String want) throws Exception {
        String[] got = run(input).trim().split("\\s+"), expected = want.trim().split("\\s+");
        if (got.length != expected.length) {
            throw new AssertionError("expected " + expected.length + " tokens, got " + got.length);
        }
        for (int i = 0; i < got.length; i++) {
            if (!got[i].equals(expected[i])) {
                throw new AssertionError("token " + (i + 1) + ": expected " + expected[i] + " but got " + got[i]
                        + (input.length() < 500 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    interface Case {
        void run() throws Exception;
    }

    /** The guard must refuse this case. */
    static void refuse(Case invalid) throws Exception {
        try {
            invalid.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static final long MOD = 1_000_000_007;
    static final int SMALL = 2_000_000;
    static final long[] TOTAL = new long[SMALL + 1];
    static long most = 1_000_000_000_000L;

    static long byPartners(long n) {
        BigInteger mod = BigInteger.valueOf(MOD);
        long total = 0;
        for (long e = 1; e <= n; ) {
            long m = n / e, last = n / m;
            long triangle = BigInteger.valueOf(m).multiply(BigInteger.valueOf(m + 1)).shiftRight(1).mod(mod).longValue();
            total = (total + (last - e + 1) % MOD * triangle) % MOD;
            e = last + 1;
        }
        return total;
    }

    static void check(long n) throws Exception {
        if (n < 1 || n > 1_000_000_000_000L) throw new IllegalStateException("bad n: " + n);
        if (n > most) return;
        long want = n <= SMALL ? TOTAL[(int) n] : byPartners(n);
        if (n <= 100_000 && want != byPartners(n)) throw new IllegalStateException("the reference is wrong");
        compare(n + "\n", "" + want);
    }

    static void expect(long n, long want) throws Exception {
        if ((n <= SMALL ? TOTAL[(int) n] : byPartners(n)) != want) throw new IllegalStateException("bad expected value for " + n);
        check(n);
    }

    public static void main(String[] args) throws Exception {
        if (has("sigma")) most = 5000;
        if (has("eachDivisor")) most = 10_000_000;
        for (int d = 1; d <= SMALL; d++) for (int m = d; m <= SMALL; m += d) TOTAL[m] += d;
        for (int i = 1; i <= SMALL; i++) TOTAL[i] = (TOTAL[i] + TOTAL[i - 1]) % MOD;
        refuse(() -> check(0));
        refuse(() -> check(-3));
        refuse(() -> check(1_000_000_000_001L));

        // Examples, dry runs and edge cases of the page
        expect(5, 21);
        expect(10, 87);
        expect(1, 1);
        expect(2, 4);
        expect(3, 8);
        expect(16, 220);
        expect(100, 8299);
        expect(40_000, 315_981_686);
        expect(1_000_000_000_000L, 146_462_362);

        // Every small n, squares and their neighbours, random n of all sizes
        for (int n = 1; n <= 400; n++) check(n);
        for (int r : new int[] {31, 100, 999, 1000, 1414}) for (int d = -1; d <= 1; d++) check((long) r * r + d);
        Random random = new Random(1082);
        for (int i = 0; i < 60; i++) check(1 + random.nextInt(SMALL));
        for (int i = 0; i < 20; i++) check(1 + random.nextInt(1_000_000_000));
        check(10_000_000);
        // Largest inputs, also just around 10^12 = (10^6)^2 and around the modulus
        for (long n : new long[] {MOD - 1, MOD, MOD + 1, 2 * MOD, 2 * MOD + 1, 999_998_000_001L, 999_998_000_000L,
                999_999_999_999L, 999_999_999_989L}) check(n);
        System.out.println("PASS " + cases + " cases");
    }
}
