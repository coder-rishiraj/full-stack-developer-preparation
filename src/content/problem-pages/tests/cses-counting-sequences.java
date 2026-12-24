import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Counting Sequences page (run by `npm run problems:verify`).
 * Up to n = 300 the reference is a table that looks only at the last element; for tiny inputs it is checked against a list
 * of all sequences. Large n: exact formulas for k = 1, 2, n - 2, n - 1, n, and a sum with BigInteger powers for small k.
 * Slow rungs: the program that lists all sequences (method "extend") only gets k^n <= 2 million, the one with a table
 * (method "countByDistinct") only gets n * k <= 20 million. The others get every case, also n = k = 10^6.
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

    /** The program must print exactly one number, spaces and line ends do not matter. */
    static void compare(String input, long want) throws Exception {
        String got = run(input).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("expected " + want + " but got " + got + (input.length() < 500 ? " for\n" + input : ""));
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

    static final int MOST = 1_000_000;
    static long[][] small = new long[301][301];
    static boolean lists, table;

    static void check(int n, int k, long want) throws Exception {
        if (k < 1 || k > n || n > MOST) throw new IllegalStateException("bad size");
        if (n <= 300 && small[n][k] != want) throw new IllegalStateException("bad expected value, it is " + small[n][k]);
        if (lists && (n > 21 || n * Math.log(k) > Math.log(2_000_000))) return;
        if (table && (long) n * k > 20_000_000) return;
        compare(n + " " + k + "\n", want);
    }

    static long byList(int n, int k) {
        long all = 1, count = 0;
        for (int i = 0; i < n; i++) all *= k;
        for (long code = 0; code < all; code++) {
            boolean[] seen = new boolean[k];
            int different = 0;
            long rest = code;
            for (int i = 0; i < n; i++, rest /= k) {
                if (!seen[(int) (rest % k)]) different++;
                seen[(int) (rest % k)] = true;
            }
            if (different == k) count++;
        }
        return count;
    }

    static long factorial(int n) {
        long result = 1;
        for (int i = 2; i <= n; i++) result = result * i % MOD;
        return result;
    }

    /** n choose r for r <= 4, exact. */
    static BigInteger choose(int n, int r) {
        BigInteger result = BigInteger.ONE;
        for (int i = 0; i < r; i++) result = result.multiply(BigInteger.valueOf(n - i)).divide(BigInteger.valueOf(i + 1));
        return result;
    }

    static long times(BigInteger a, long b) {
        return a.multiply(BigInteger.valueOf(b)).mod(BigInteger.valueOf(MOD)).longValueExact();
    }

    /** Exact binomials, one BigInteger power per term. */
    static long bySum(int n, int k) {
        BigInteger mod = BigInteger.valueOf(MOD), exact = BigInteger.ONE, total = BigInteger.ZERO;
        for (int left = k; left >= 1; left--) {
            BigInteger term = exact.multiply(BigInteger.valueOf(left).modPow(BigInteger.valueOf(n), mod));
            total = (k - left) % 2 == 0 ? total.add(term) : total.subtract(term);
            exact = exact.multiply(BigInteger.valueOf(left)).divide(BigInteger.valueOf(k - left + 1));
        }
        return total.mod(mod).longValueExact();
    }

    /** For large n: k values that have an exact formula. */
    static void edges(int n) throws Exception {
        check(n, 1, 1);
        check(n, 2, BigInteger.TWO.modPow(BigInteger.valueOf(n), BigInteger.valueOf(MOD)).longValueExact() - 2);
        check(n, n, factorial(n));
        check(n, n - 1, times(choose(n, 2), factorial(n - 1)));
        check(n, n - 2, times(choose(n, 3).add(choose(n, 4).multiply(BigInteger.valueOf(3))), factorial(n - 2)));
    }

    public static void main(String[] args) throws Exception {
        lists = has("extend");
        table = has("countByDistinct");
        small[0][0] = 1;                                        // the last value is new, or it appeared before
        for (int n = 1; n <= 300; n++) for (int k = 1; k <= n; k++) small[n][k] = k * (small[n - 1][k] + small[n - 1][k - 1]) % MOD;
        for (int n = 1; n <= 6; n++) for (int k = 1; k <= n; k++) {
            if (small[n][k] != byList(n, k)) throw new IllegalStateException("the reference is wrong");
        }
        refuse(() -> check(3, 4, 0));
        refuse(() -> check(3, 0, 0));
        refuse(() -> check(MOST + 1, 1, 1));
        refuse(() -> check(3, 2, 5));

        // Examples, dry runs and edge cases of the page
        check(6, 4, 1560);
        check(3, 2, 6);
        check(1, 1, 1);
        check(5, 1, 1);
        check(4, 4, 24);
        check(4, 2, 14);
        check(10, 4, 818520);
        check(13, 13, small[13][13]);
        for (int n = 1; n <= 40; n++) for (int k = 1; k <= n; k++) check(n, k, small[n][k]);
        Random random = new Random(2228);
        for (int round = 0; round < 60; round++) {
            int n = 41 + random.nextInt(260), k = 1 + random.nextInt(n);
            check(n, k, small[n][k]);
        }
        check(500, 100, 610435728);
        edges(4000);
        edges(MOST);
        check(MOST, 20, bySum(MOST, 20));
        check(MOST, 1500, bySum(MOST, 1500));
        check(MOST - 1, 777, bySum(MOST - 1, 777));
        check(654321, 123456, 548242599);                       // official CSES tests
        check(747794, 238336, 685147545);
        System.out.println("PASS " + cases + " cases");
    }
}
