import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Distributing Apples page (run by `npm run problems:verify`).
 * Small cases are checked by trying every list of n numbers from 0 to m. Cases with n + m up to 400 are compared with
 * Pascal's triangle in exact BigInteger numbers, larger ones with the prime factors of the answer (no division modulo a prime).
 * Slow rungs: the program that lists all ways (method "give") only gets cases with at most 300,000 ways, and the program
 * with the row (method "table") only cases with n * m up to 20,000,000. The others get every input up to 10^6 and 10^6.
 */
class Tests {
    static final long MOD = 1_000_000_007;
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

    static void compare(String input, long want) throws Exception {
        String got = run(input).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("expected " + want + " but got " + got + (input.length() < 300 ? " for\n" + input : ""));
        }
        cases++;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    /** n! / (product of the factorials of parts) modulo MOD, from prime factors (Legendre's formula, no division modulo MOD). */
    static long byPrimes(int n, int... parts) {
        boolean[] composite = new boolean[n + 1];
        long result = 1;
        for (int p = 2; p <= n; p++) {
            if (composite[p]) continue;
            for (long m = (long) p * p; m <= n; m += p) composite[(int) m] = true;
            long count = 0;
            for (long q = p; q <= n; q *= p) {
                count += n / q;
                for (int part : parts) count -= part / q;
            }
            for (long i = 0; i < count; i++) result = result * p % MOD;
        }
        return result;
    }

    static final BigInteger[][] pascal = new BigInteger[400][];

    /** Tries all lists of n numbers from 0 to m and counts those with the sum m. */
    static long count(int n, int m) {
        long lists = 1, good = 0;
        for (int i = 0; i < n; i++) lists *= m + 1;
        for (long code = 0; code < lists; code++) {
            long sum = 0;
            for (long rest = code; rest > 0; rest /= m + 1) sum += rest % (m + 1);
            if (sum == m) good++;
        }
        return good;
    }

    static void check(int n, int m) throws Exception {
        if (n < 1 || m < 1 || n > 1_000_000 || m > 1_000_000) throw new IllegalStateException("bad n or m");
        if (has("table") && (long) n * m > 20_000_000) return;
        long want;
        if (n + m <= 400) {
            BigInteger value = pascal[n + m - 1][m];
            if (Math.pow(m + 1, n) <= 50_000 && count(n, m) != value.longValueExact()) {
                throw new IllegalStateException("the reference is wrong");
            }
            if (has("give") && value.compareTo(BigInteger.valueOf(300_000)) > 0) return;
            want = value.mod(BigInteger.valueOf(MOD)).longValue();
            if (want != byPrimes(n + m - 1, m, n - 1)) throw new IllegalStateException("the reference is wrong");
        } else {
            if (has("give")) return;
            want = byPrimes(n + m - 1, m, n - 1);
        }
        compare(n + " " + m + "\n", want);
    }

    static void one(int n, int m, long want) throws Exception {
        if (byPrimes(n + m - 1, m, n - 1) != want) throw new IllegalStateException("bad expected value");
        check(n, m);
    }

    static void refuse(int n, int m) throws Exception {
        try {
            check(n, m);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (int a = 0; a < pascal.length; a++) {
            pascal[a] = new BigInteger[a + 1];
            for (int b = 0; b <= a; b++) {
                pascal[a][b] = b == 0 || b == a ? BigInteger.ONE : pascal[a - 1][b - 1].add(pascal[a - 1][b]);
            }
        }
        int max = 1_000_000;
        refuse(0, 3);
        refuse(3, 0);
        refuse(max + 1, 1);
        refuse(1, max + 1);

        one(3, 2, 6);
        one(4, 3, 20);
        one(2, 3, 4);
        one(1, 1, 1);
        one(1, 5, 1);
        one(5, 1, 5);
        one(18, 17, 333606206);
        for (int n = 1; n <= 12; n++) for (int m = 1; m <= 12; m++) check(n, m);
        Random r = new Random(1716);
        for (int i = 0; i < 100; i++) check(1 + r.nextInt(200), 1 + r.nextInt(200));
        for (int i = 0; i < 10; i++) check(1 + r.nextInt(4000), 1 + r.nextInt(4000));

        one(1, max, 1);
        one(max, 1, max);
        check(2, max);
        check(max, 2);
        check(max, max);
        check(max, max - 1);
        check(max - 1, max);
        for (int i = 0; i < 6; i++) check(1 + r.nextInt(max), 1 + r.nextInt(max));
        System.out.println("PASS " + cases + " cases");
    }
}
