import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Sliding Window Minimum page (run by `npm run problems:verify`).
 *
 * Expected answers come from the statement's example, the official CSES tests, and an independent
 * reference: small inputs scan each window from scratch; large inputs count, for each element, in how
 * many windows it is the minimum (from its nearest smaller neighbours), a method the page does not use.
 *
 * Slow rungs, recognised by a helper method they declare:
 *  - `minOf` (scan every window, O(n*k)) skips the n = 10^7 inputs with a middle-sized k, where it needs
 *    from about 6 s (k = 1000) to hours (k near n/2). It gets n = 4,000, k = 2,000 instead.
 *  - `smallestAt` (rescan when the minimum leaves) skips the n = 10^7 inputs with increasing values and a
 *    middle-sized k: 1.9 s at k = 1000, hours at k near n/2. It runs the random-looking ones.
 */
class Tests {
    static int cases = 0;
    static final boolean SCAN = declares("minOf");
    static final boolean RESCAN = declares("smallestAt");
    static final int MAX_N = 10_000_000;
    static final long MAX_V = 1_000_000_000L;

    public static void main(String[] args) throws Exception {
        // The CSES example, the page's second example, and the inputs traced in sections 4, 7 and 11.
        expect("8 5\n3 7 1 11\n", "3");
        expect("5 2\n1 1 1 1000\n", "4");                           // increasing: the front expires every step
        expect("8 1\n3 7 1 11\n", "13");                            // k = 1: the xor of all values
        expect("8 8\n3 7 1 11\n", "0");                             // k = n: one window
        expect("4 2\n4 1 0 10\n", "4");                             // all values equal
        expect("4 2\n5 3 9 1\n", "0");                              // c = 1: values after the first are 0
        expect("1 1\n5 1 0 3\n", "5");                              // x >= c: x_1 is not reduced
        expect("4 2\n333333333 7 1 999999937\n", "333334458");      // int generator arithmetic gives 714508037

        // The official CSES tests stored with the site (public/tests/cses/cses-sliding-window-minimum.json).
        expect("100 20\n3 7 1 997\n", "74");
        expect("3 3\n1 2 0 3\n", "1");
        expect("3 2\n1 1 1 4\n", "3");
        if (!SCAN) {
            expect("10000000 1000\n333333333 7 1 999999937\n", "8399506");
            expect("10000000 5000000\n333333333 7 1 999999937\n", "139");
            if (!RESCAN) expect("10000000 1000\n0 1 1 999999937\n", "9999000");
        }

        // Edge cases: n = 1, a = 0 (constant after the first value), largest values.
        check(1, 1, 0, 0, 0, 1);
        check(1, 1, MAX_V, MAX_V, MAX_V, MAX_V);
        check(5, 3, 7, 0, 4, 10);
        check(6, 2, MAX_V, 1, 0, MAX_V);                            // x_1 = 10^9, then 0s
        check(6, 6, 999_999_999, 1, 0, MAX_V);                      // every value 999999999
        for (int k = 1; k <= 17; k++) {                             // around every small ring size
            check(17, k, 0, 1, 1, 1000);                            // increasing: the deque fills up to k
            check(17, k, 100, 1, 999, 1000);                        // decreasing: the deque holds one element
        }

        // Random small inputs against scanning each window; a small c gives many equal values.
        Random random = new Random(3221L);
        for (int t = 0; t < 2000; t++) {
            int n = 1 + random.nextInt(40);
            int k = 1 + random.nextInt(n);
            long c = 1 + (t % 2 == 0 ? random.nextInt(20) : random.nextInt(1_000_000_000));
            check(n, k, random.nextInt(1_000_000_001), random.nextInt(1_000_000_001), random.nextInt(1_000_000_001), c);
        }

        // Largest n = 10^7 against the reference. k = 1 and k = n are fast for every program.
        check(MAX_N, 1, MAX_V, MAX_V, MAX_V, 998_244_353);
        check(MAX_N, MAX_N, 333_333_333, 7, 1, 999_999_937);
        if (SCAN || RESCAN) {
            check(4_000, 2_000, 0, 1, 1, MAX_V);
            check(4_000, 1_999, 333_333_333, 7, 1, 999_999_937);
        } else {
            check(MAX_N, MAX_N / 2, 0, 1, 1, MAX_V);                // increasing: the deque holds k elements
        }

        // The test inputs themselves must be valid.
        expectInvalid(0, 1, 1, 1, 1, 1);
        expectInvalid(MAX_N + 1, 1, 1, 1, 1, 1);
        expectInvalid(5, 0, 1, 1, 1, 1);
        expectInvalid(5, 6, 1, 1, 1, 1);
        expectInvalid(5, 2, MAX_V + 1, 1, 1, 1);
        expectInvalid(5, 2, 1, -1, 1, 1);
        expectInvalid(5, 2, 1, 1, 1, 0);
        expectInvalid(5, 2, 1, 1, 1, MAX_V + 1);

        System.out.println("PASS " + cases + " cases");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    /** Null when the parameters are within the statement's limits, otherwise the reason. */
    static String invalid(long n, long k, long x, long a, long b, long c) {
        if (n < 1 || n > MAX_N) return "n must be in 1..10^7";
        if (k < 1 || k > n) return "k must be in 1..n";
        if (x < 0 || x > MAX_V || a < 0 || a > MAX_V || b < 0 || b > MAX_V) return "x, a, b must be in 0..10^9";
        if (c < 1 || c > MAX_V) return "c must be in 1..10^9";
        return null;
    }

    static void expectInvalid(long n, long k, long x, long a, long b, long c) {
        if (invalid(n, k, x, a, b, c) == null) throw new AssertionError("the input guard accepted an invalid input");
    }

    /** The values x_1..x_n of the statement's generator. */
    static int[] generate(int n, long x, long a, long b, long c) {
        int[] v = new int[n];
        long cur = x;
        for (int i = 0; i < n; i++) {
            v[i] = (int) cur;
            cur = (a * cur + b) % c;
        }
        return v;
    }

    /** The expected answer: direct scans for small inputs; otherwise count the windows each element wins. */
    static long reference(int n, int k, long x, long a, long b, long c) {
        int[] v = generate(n, x, a, b, c);
        long answer = 0;
        if ((long) n * k <= 100_000L) {
            for (int s = 0; s + k <= n; s++) {
                int min = Integer.MAX_VALUE;
                for (int j = s; j < s + k; j++) min = Math.min(min, v[j]);
                answer ^= min;
            }
            return answer;
        }
        // Element i is the last minimum of the windows that start after the previous smaller element and
        // end before the next smaller-or-equal one. It counts when the number of such windows is odd.
        int[] left = new int[n];
        for (int i = 0; i < n; i++) {
            int p = i - 1;
            while (p >= 0 && v[p] >= v[i]) p = left[p];
            left[i] = p;
        }
        int[] right = new int[n];
        for (int i = n - 1; i >= 0; i--) {
            int p = i + 1;
            while (p < n && v[p] > v[i]) p = right[p];
            right[i] = p;
        }
        for (int i = 0; i < n; i++) {
            int first = Math.max(left[i] + 1, i - k + 1);
            int last = Math.min(i, right[i] - k);
            if (last >= first && (last - first) % 2 == 0) answer ^= v[i];
        }
        return answer;
    }

    static void check(int n, int k, long x, long a, long b, long c) throws Exception {
        String problem = invalid(n, k, x, a, b, c);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        expect(n + " " + k + "\n" + x + " " + a + " " + b + " " + c + "\n", Long.toString(reference(n, k, x, a, b, c)));
    }

    static void expect(String input, String expected) throws Exception {
        String[] t = input.trim().split("\\s+");
        String problem = t.length != 6 ? "expected six numbers" : invalid(Long.parseLong(t[0]), Long.parseLong(t[1]),
                Long.parseLong(t[2]), Long.parseLong(t[3]), Long.parseLong(t[4]), Long.parseLong(t[5]));
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        String output = run(input).trim();
        if (!output.equals(expected)) {
            throw new AssertionError("input " + input.replace('\n', ' ') + ": expected " + expected + ", got " + output);
        }
        cases++;
    }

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
}
