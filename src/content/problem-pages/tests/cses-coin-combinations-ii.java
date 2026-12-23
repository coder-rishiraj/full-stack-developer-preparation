import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Coin Combinations II page (run by `npm run problems:verify`).
 * Small sums are compared with a count over all numbers of coins per kind. Large sums with few small
 * coins are compared with a coefficient of the series 1 / product of (1 - z^c), found by halving the
 * index (Bostan and Mori).
 * Slow rungs: the recursion (method "count") only gets sums up to 30. The version that tries every number
 * of copies (method "everyNumberOfCopies") gets sums up to 5,000.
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

    /** Tries 0, 1, 2, ... coins of kind i, then the next kinds. */
    static long enumerate(int[] coins, int i, int left) {
        if (left == 0) return 1;
        if (i == coins.length) return 0;
        long total = 0;
        for (int k = 0; k * coins[i] <= left; k++) total += enumerate(coins, i + 1, left - k * coins[i]);
        return total;
    }

    /** The coefficient of z^x in 1 / product of (1 - z^c), modulo MOD. */
    static long series(int[] coins, long x) {
        long[] q = {1};
        for (int c : coins) {
            long[] factor = new long[c + 1];
            factor[0] = 1;
            factor[c] = MOD - 1;
            q = multiply(q, factor);
        }
        int d = q.length - 1;
        long[] p = new long[d];
        p[0] = 1;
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
            if (m.getName().equals("everyNumberOfCopies")) limit = 5_000;
        }
        refuse(0, 1);
        refuse(1_000_001, 1);
        refuse(5);
        refuse(5, 0, 1);
        refuse(5, 1_000_001);
        refuse(5, 2, 2);
        refuse(5, range(1, 101));

        // The examples, the diagrams and the edge cases
        check(3, 9, 2, 3, 5);
        check(3, 9, 5, 3, 2);
        check(2, 5, 5, 3, 2);
        check(0, 9, 4, 6);
        check(1, 1, 1);
        check(0, 1, 1_000_000);
        check(2, 1_000_000, 1, 1_000_000);
        check(61_562, 123_123, 1, 2);
        check(1, 1_000_000, 1);
        // Official tests
        check(4, 2000, 1, 1500, 1000);
        check(0, 92_342, 1, 2, 3, 4, 67340, 67335, 67330, 67329, 67322, 67321, 67320, 67319, 67318);
        check(869_167_734, 1_000_000, range(1, 100));
        check(241_154_683, 1_000_000, range(50, 149));

        Random random = new Random(1636);
        for (int t = 0; t < 400; t++) {
            int x = 1 + random.nextInt(24);
            int[] coins = distinct(random, 1 + random.nextInt(4), 12);
            long want = enumerate(coins, 0, x);
            if (want != series(coins, x)) throw new IllegalStateException("the two references disagree");
            check(want, x, coins);
        }
        for (int t = 0; t < 40; t++) {
            int x = 1 + random.nextInt(5_000);
            int[] coins = distinct(random, 1 + random.nextInt(8), 40);
            check(series(coins, x), x, coins);
        }
        for (int t = 0; t < 10; t++) {                      // many kinds: the sum 122 leaves the int range
            check(series(range(1, 40), 110 + t * 3), 110 + t * 3, range(1, 40));
        }
        if (limit == 1_000_000) {
            check(1, 1_000_000, range(999_901, 1_000_000));
            for (int t = 0; t < 4; t++) {
                int[] coins = distinct(random, 8, 40);
                int x = 1_000_000 - random.nextInt(100);
                check(series(coins, x), x, coins);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
