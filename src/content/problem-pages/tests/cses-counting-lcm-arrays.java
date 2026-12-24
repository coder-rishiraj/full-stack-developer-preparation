import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Counting LCM Arrays page (run by `npm run problems:verify`).
 * Small cases are compared with a count that builds all arrays of n numbers from 1 to k and checks each finished array.
 * Large cases use facts that need no program: n = 2 has a product formula, e = 1 gives Fibonacci numbers (computed here
 * with the doubling rule), and the stored official answers.
 * Slow rungs: the program that builds every array (method "extend") only gets cases with n up to 12, k up to 60 and k^(n-1) up to
 * 10^5. The program with the divisor table (method "table") gets n up to 60 and k up to 10^6. The program that walks along
 * the whole array (method "stepByStep") gets n up to 100,000.
 */
class Tests {
    static final long MOD = 1_000_000_007;
    static int cases = 0;
    static int rung = 4;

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

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    static void guard(int n, int k) {
        if (n < 2 || n > 1_000_000_000) throw new IllegalStateException("bad n: " + n);
        if (k < 1 || k > 1_000_000_000) throw new IllegalStateException("bad k: " + k);
    }

    static boolean allowed(int n, int k) {
        if (rung == 1) return n <= 12 && k <= 60 && (n - 1) * Math.log(k) <= Math.log(100_001);
        if (rung == 2) return n <= 60 && k <= 1_000_000;
        return rung != 3 || n <= 100_000;
    }

    /** Each case is {n, k, expected}. */
    static void compare(long[]... tests) throws Exception {
        if (tests.length < 1 || tests.length > 1000) throw new IllegalStateException("bad t");
        StringBuilder in = new StringBuilder();
        long[][] asked = new long[tests.length][];
        int size = 0;
        for (long[] g : tests) {
            guard((int) g[0], (int) g[1]);
            if (!allowed((int) g[0], (int) g[1])) continue;
            in.append(g[0]).append(' ').append(g[1]).append('\n');
            asked[size++] = g;
        }
        if (size == 0) return;
        String[] got = run(size + "\n" + in).trim().split("\\s+");
        if (got.length != size) throw new AssertionError("expected " + size + " lines, got " + got.length);
        for (int i = 0; i < size; i++) {
            if (!got[i].equals("" + asked[i][2])) {
                throw new AssertionError("n = " + asked[i][0] + ", k = " + asked[i][1] + ": expected " + asked[i][2] + " but got " + got[i]);
            }
        }
        cases++;
    }

    static boolean lcmIs(int a, int b, int k) {
        int m = Math.max(a, b);
        while (m % a != 0 || m % b != 0) m++;
        return m == k;
    }

    /** Goes through all arrays with numbers 1..k and checks each finished one. */
    static long plain(int n, int k) {
        int[] a = new int[n];
        java.util.Arrays.fill(a, 1);
        long found = 0;
        while (true) {
            boolean good = true;
            for (int i = 0; i + 1 < n && good; i++) good = lcmIs(a[i], a[i + 1], k);
            if (good) found++;
            int at = 0;
            while (at < n && a[at] == k) a[at++] = 1;
            if (at == n) return found;
            a[at]++;
        }
    }

    static void check(int n, int k, long want) throws Exception {
        guard(n, k);
        if (plain(n, k) != want) throw new IllegalStateException("bad expected value: " + n + " " + k);
        compare(new long[] {n, k, want});
    }

    static void refuse(int n, int k) throws Exception {
        try {
            compare(new long[] {n, k, 1});
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** {F(m), F(m + 1)} modulo MOD, F(1) = F(2) = 1. */
    static long[] fibonacci(long m) {
        if (m == 0) return new long[] {0, 1};
        long[] h = fibonacci(m / 2);
        long a = h[0] * ((2 * h[1] - h[0] + MOD) % MOD) % MOD, b = (h[0] * h[0] + h[1] * h[1]) % MOD;
        return m % 2 == 0 ? new long[] {a, b} : new long[] {b, (a + b) % MOD};
    }

    public static void main(String[] args) throws Exception {
        if (has("extend")) rung = 1;
        if (has("table")) rung = 2;
        if (has("stepByStep")) rung = 3;
        refuse(1, 5);
        refuse(2, 0);
        refuse(1_000_000_001, 5);
        refuse(2, 1_000_000_001);

        // Examples, dry runs and edge cases of the page
        compare(new long[] {3, 4, 11}, new long[] {4, 6, 64}, new long[] {1337, 42, 602746233});
        check(3, 4, 11);
        check(4, 6, 64);
        check(3, 12, 55);
        check(2, 1, 1);
        check(5, 1, 1);
        check(2, 4, 5);
        check(2, 7, 3);
        check(5, 2, 13);
        compare(new long[] {1_000_000_000, 1, 1});
        compare(new long[] {8, 4, 341}, new long[] {3, 10, 25}, new long[] {8, 8, 1159}, new long[] {9, 1, 1},
            new long[] {10, 7, 144}, new long[] {6, 5, 21}, new long[] {10, 4, 1365}, new long[] {3, 5, 5},
            new long[] {9, 3, 89}, new long[] {4, 9, 21});

        for (int k = 1; k <= 30; k++) {
            for (int n = 2; n <= 6 && Math.pow(k, n) <= 200_000; n++) compare(new long[] {n, k, plain(n, k)});
        }
        // n = 2: an exponent e gives 2e + 1 pairs
        compare(new long[] {2, 1 << 29, 59}, new long[] {2, 735_134_400, 36_855},
            new long[] {2, 999_999_937, 3}, new long[] {2, 999_950_884, 125}, new long[] {2, 223_092_870, 19_683},
            new long[] {2, 720_720, 9 * 5 * 81}, new long[] {2, 999_983, 3});
        // different primes: each one gives the Fibonacci number F(n + 2)
        Random random = new Random(3169);
        int[] squareFree = {2, 6, 30, 210, 2310, 30_030, 510_510, 9_699_690, 223_092_870};
        for (int round = 0; round < 40; round++) {
            int limit = new int[] {60, 100_000, 1_000_000_000}[round % 3];
            int primes = round % 9, n = 2 + random.nextInt(limit - 1);
            long f = fibonacci(n + 2L)[0], want = 1;
            for (int i = 0; i <= primes; i++) want = want * f % MOD;
            compare(new long[] {n, squareFree[primes], want});
        }
        long f = fibonacci(1_000_000_002L)[0];
        compare(new long[] {1_000_000_000, 2, f}, new long[] {1_000_000_000, 999_999_937, f},
            new long[] {1_000_000_000, 6, f * f % MOD});
        // 1,000 cases at once: large primes and the largest n
        long[][] many = new long[1000][];
        for (int i = 0; i < 1000; i++) {
            int n = 1_000_000_000 - i;
            many[i] = new long[] {n, 999_999_937, fibonacci(n + 2L)[0]};
        }
        compare(many);
        System.out.println("PASS " + cases + " cases");
    }
}
