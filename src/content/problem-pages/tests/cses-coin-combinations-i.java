import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Coin Combinations I page (run by `npm run problems:verify`).
 * Small sums are compared with a count over all sets of coins, where each set adds the number of its
 * orders (a multinomial coefficient, exact). Large sums with coins up to 300 are compared with a
 * coefficient of the series 1 / (1 - sum of z^c), found by halving the index (Bostan and Mori).
 * Slow rungs: the plain recursion (method "count") only gets sums up to 30, because its calls grow
 * exponentially. The recursion with memory (method "remember") gets sums up to 5,000, because of its depth.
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

    /** Adds up, over all sets of coins with the sum left, the number of orders of the set. */
    static BigInteger enumerate(int[] coins, int i, int left, int used, BigInteger orders) {
        if (left == 0) return orders;
        if (i == coins.length) return BigInteger.ZERO;
        BigInteger total = BigInteger.ZERO;
        for (int k = 0; k * coins[i] <= left; k++) {
            if (k > 0) {                                    // one more coin of kind i: C(used + k, k) places
                orders = orders.multiply(BigInteger.valueOf(used + k)).divide(BigInteger.valueOf(k));
            }
            total = total.add(enumerate(coins, i + 1, left - k * coins[i], used + k, orders));
        }
        return total;
    }

    /** The coefficient of z^x in 1 / (1 - sum of z^c), modulo MOD. */
    static long series(int[] coins, long x) {
        int d = Arrays.stream(coins).max().getAsInt();
        long[] p = new long[d], q = new long[d + 1];
        p[0] = q[0] = 1;
        for (int c : coins) q[c] = MOD - 1;
        for (; x > 0; x >>= 1) {
            long[] r = q.clone();
            for (int i = 1; i <= d; i += 2) r[i] = (MOD - r[i]) % MOD;
            long[] u = multiply(p, r), v = multiply(q, r);
            for (int i = 0; i < d; i++) p[i] = 2 * i + (int) (x & 1) < u.length ? u[2 * i + (int) (x & 1)] : 0;
            for (int i = 0; i <= d; i++) q[i] = v[2 * i];
        }
        return p[0];                                        // q[0] stays 1
    }

    static long[] multiply(long[] a, long[] b) {
        long[] c = new long[a.length + b.length - 1];
        for (int i = 0; i < a.length; i++) {
            if (a[i] == 0) continue;
            for (int j = 0; j < b.length; j++) c[i + j] = (c[i + j] + a[i] * b[j]) % MOD;
        }
        return c;
    }

    static void validate(int x, int[] coins) {
        if (x < 1 || x > 1_000_000) throw new IllegalStateException("bad x: " + x);
        if (coins.length < 1 || coins.length > 100) throw new IllegalStateException("bad n: " + coins.length);
        for (int c : coins) if (c < 1 || c > 1_000_000) throw new IllegalStateException("bad coin: " + c);
        if (Arrays.stream(coins).distinct().count() != coins.length) throw new IllegalStateException("equal coins");
    }

    static void check(long want, int x, int... coins) throws Exception {
        validate(x, coins);
        if (x > limit) return;
        StringBuilder input = new StringBuilder(coins.length + " " + x + "\n");
        for (int i = 0; i < coins.length; i++) input.append(i == 0 ? "" : " ").append(coins[i]);
        String got = run(input.append("\n").toString()).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("x = " + x + ", coins " + Arrays.toString(coins) + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void refuse(int x, int... coins) throws Exception {
        try {
            check(0, x, coins);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + x + " " + Arrays.toString(coins));
    }

    static int[] distinct(Random random, int n, int max) {
        return random.ints(1, max + 1).distinct().limit(n).toArray();
    }

    static int[] range(int from, int to) {
        int[] a = new int[to - from + 1];
        for (int i = 0; i < a.length; i++) a[i] = from + i;
        return a;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("count")) limit = 30;
            if (m.getName().equals("remember")) limit = 5_000;
        }
        refuse(0, 1);
        refuse(1_000_001, 1);
        refuse(5);
        refuse(5, 0, 1);
        refuse(5, 1_000_001);
        refuse(5, 2, 2);
        refuse(5, range(1, 101));

        // The examples, the diagrams and the edge cases
        check(8, 9, 2, 3, 5);
        check(8, 9, 5, 3, 2);
        check(0, 9, 4, 6);
        check(3, 5, 2, 3, 5);
        check(5, 7, 2, 3, 5);
        check(1, 1, 1);
        check(0, 1, 1_000_000);
        check(0, 3, 27);
        check(1, 1_000_000, 1);
        check(0, 21, 2, 4, 6);
        check(0, 41, 2, 4, 6);
        check(11_015_157, 61, 2, 3, 5);
        check(641_778_114, 42, 1, 2, 3);
        // Official tests
        check(1504, 2000, 1, 1500, 1000);
        check(11, 9, 2, 3, 4);
        check(0, 74_057, 1, 2, 74012, 74005, 74003, 73999, 73998, 73997, 73996, 73995, 73994, 73993);
        check(851_260_131, 1_000_000, range(1, 100));

        Random random = new Random(1635);
        for (int t = 0; t < 400; t++) {
            int x = 1 + random.nextInt(24);
            int[] coins = distinct(random, 1 + random.nextInt(4), 12);
            BigInteger exact = enumerate(coins, 0, x, 0, BigInteger.ONE);
            long want = exact.mod(BigInteger.valueOf(MOD)).longValueExact();
            if (want != series(coins, x)) throw new IllegalStateException("the two references disagree");
            check(want, x, coins);
        }
        for (int t = 0; t < 40; t++) {
            int x = 1 + random.nextInt(5_000);
            int[] coins = distinct(random, 1 + random.nextInt(20), 21 + random.nextInt(150));
            check(series(coins, x), x, coins);
        }
        if (limit == 1_000_000) {
            check(1, 1_000_000, range(999_901, 1_000_000));
            check(series(range(201, 300), 1_000_000), 1_000_000, range(201, 300));
            for (int t = 0; t < 2; t++) {
                int[] coins = distinct(random, 100, 300);
                check(series(coins, 999_999), 999_999, coins);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
