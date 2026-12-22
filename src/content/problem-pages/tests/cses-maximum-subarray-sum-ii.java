import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.TreeMap;

/**
 * Tests for every "public class Main" on the Maximum Subarray Sum II page (run by `npm run problems:verify`).
 *
 * Expected answers come from the statement's example, the official CSES tests (all small), and an
 * independent reference: small inputs try every piece; large inputs keep the prefix sums of the allowed
 * starts in a sorted multiset (TreeMap), a method whose code is not on the page.
 *
 * Slow rungs, recognised by a helper method they declare:
 *  - `sumFromScratch` (add up every piece, about n^3/6 steps) gets n = 400 in place of the large inputs.
 *  - `smallestPrefix` (scan the allowed starts, about n^2/2 steps) gets n = 5,000 for wide ranges, and
 *    n = 2 * 10^5 where b - a is small.
 */
class Tests {
    static int cases = 0;
    static final boolean CUBIC = declares("sumFromScratch");
    static final boolean QUADRATIC = declares("smallestPrefix");
    static final int MAX_N = 200_000;
    static final int MAX_V = 1_000_000_000;

    public static void main(String[] args) throws Exception {
        // The CSES example, the page's second example, and the inputs used in sections 7, 9 and 11.
        expect("8 1 2\n-1 3 -2 5 3 -5 2 2\n", 8);
        expect("4 2 3\n-5 -2 -3 -4\n", -5);                         // all negative
        expect("1 1 1\n-21919\n", -21919);
        expect("5 1 1\n-1 3 -2 5 3\n", 5);
        expect("4 4 4\n1 2 3 4\n", 10);
        expect("5 1 5\n1 2 3 4 5\n", 15);
        expect("3 3 3\n1000000000 1000000000 1000000000\n", 3_000_000_000L);
        expect("3 1 2\n2 -1 3\n", 3);                               // Kadane with a length patch prints 2
        expect("4 1 2\n1 2 3 4\n", 7);                              // expiring one step early prints 4

        // The official CSES tests stored with the site (public/tests/cses/cses-maximum-subarray-sum-ii.json).
        expect("10 7 7\n-22 0 78 -48 94 68 -7 -73 8 62\n", 163);
        expect("4 1 2\n0 0 1 1\n", 2);
        expect("1 1 1\n1\n", 1);
        expect("8 1 2\n-1 100 -2 5 3 -5 2 2\n", 100);
        expect("8 3 6\n2 2 -3 9 87 87 87 -10000\n", 270);
        expect("8 1 1\n-1 3 -2 5 3 -5 2 2\n", 5);
        expect("7 3 7\n-10 -2 10 5 1 -20 -30\n", 16);
        expect("6 2 5\n7 -6 7 10 8 10\n", 35);
        expect("10 1 3\n0 1 0 0 0 1 1 2 0 0\n", 4);
        expect("3 2 3\n-1 1 -1\n", 0);
        expect("6 2 6\n-1 -1 2 -5 2 1\n", 3);

        // Random small inputs against trying every piece; small values give many equal prefix sums.
        Random random = new Random(1644L);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(25);
            int a = 1 + random.nextInt(n), b = a + random.nextInt(n - a + 1);
            check(n, a, b, values(random, n, t % 2 == 0 ? 3 : MAX_V));
        }

        // Large inputs: random, all 10^9 (sum 2 * 10^14), all -10^9, and prefix sums that only rise or fall.
        int wide = CUBIC ? 400 : QUADRATIC ? 5_000 : MAX_N;
        check(wide, 1, wide, values(random, wide, MAX_V));
        check(wide, wide / 4, 3 * wide / 4, values(random, wide, MAX_V));
        check(wide, wide / 2, wide / 2, values(random, wide, MAX_V));
        check(wide, wide, wide, values(random, wide, MAX_V));
        for (int v : new int[] {MAX_V, -MAX_V, 0}) {
            int[] same = new int[wide];
            java.util.Arrays.fill(same, v);
            check(wide, 1, wide, same);
            check(wide, 1, wide / 2, same);
        }
        if (!CUBIC) {
            check(MAX_N, 1, 5, values(random, MAX_N, MAX_V));
            check(MAX_N, MAX_N - 5, MAX_N, values(random, MAX_N, MAX_V));
        }

        // The test inputs themselves must be valid.
        expectInvalid(0, 1, 1, new int[0]);
        expectInvalid(MAX_N + 1, 1, 1, new int[MAX_N + 1]);
        expectInvalid(3, 0, 2, new int[3]);
        expectInvalid(3, 2, 1, new int[3]);
        expectInvalid(3, 1, 4, new int[3]);
        expectInvalid(3, 1, 2, new int[2]);
        expectInvalid(1, 1, 1, new int[] {MAX_V + 1});
        expectInvalid(1, 1, 1, new int[] {-MAX_V - 1});

        System.out.println("PASS " + cases + " cases");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    static int[] values(Random random, int n, int limit) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = (int) (random.nextInt(2 * limit + 1) - (long) limit);
        return x;
    }

    /** Null when the input is within the statement's limits, otherwise the reason. */
    static String invalid(int n, int a, int b, int[] x) {
        if (n < 1 || n > MAX_N) return "n must be in 1..2*10^5";
        if (a < 1 || a > b || b > n) return "1 <= a <= b <= n must hold";
        if (x.length != n) return "expected n values";
        for (int v : x) if (v < -MAX_V || v > MAX_V) return "values must be in -10^9..10^9";
        return null;
    }

    static void expectInvalid(int n, int a, int b, int[] x) {
        if (invalid(n, a, b, x) == null) throw new AssertionError("the input guard accepted an invalid input");
    }

    /** The expected answer: every piece for small n, otherwise a sorted multiset of the allowed prefix sums. */
    static long reference(int n, int a, int b, int[] x) {
        long best = Long.MIN_VALUE;
        if (n <= 400) {
            for (int s = 0; s < n; s++) {
                long sum = 0;
                for (int e = s; e < n && e - s + 1 <= b; e++) {
                    sum += x[e];
                    if (e - s + 1 >= a) best = Math.max(best, sum);
                }
            }
            return best;
        }
        long[] p = new long[n + 1];
        for (int i = 0; i < n; i++) p[i + 1] = p[i] + x[i];
        TreeMap<Long, Integer> allowed = new TreeMap<>();
        for (int e = a; e <= n; e++) {
            allowed.merge(p[e - a], 1, Integer::sum);
            if (e - b - 1 >= 0) allowed.computeIfPresent(p[e - b - 1], (key, count) -> count == 1 ? null : count - 1);
            best = Math.max(best, p[e] - allowed.firstKey());
        }
        return best;
    }

    static void check(int n, int a, int b, int[] x) throws Exception {
        StringBuilder sb = new StringBuilder().append(n).append(' ').append(a).append(' ').append(b).append('\n');
        for (int i = 0; i < x.length; i++) sb.append(i == 0 ? "" : " ").append(x[i]);
        expect(sb.append('\n').toString(), reference(n, a, b, x));
    }

    static void expect(String input, long expected) throws Exception {
        String[] t = input.trim().split("\\s+");
        int[] x = new int[t.length - 3];
        for (int i = 0; i < x.length; i++) x[i] = Integer.parseInt(t[i + 3]);
        String problem = invalid(Integer.parseInt(t[0]), Integer.parseInt(t[1]), Integer.parseInt(t[2]), x);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        String output = run(input).trim();
        if (!output.equals(Long.toString(expected))) {
            String shown = input.length() > 200 ? input.substring(0, 200) + "..." : input;
            throw new AssertionError("input " + shown.replace('\n', ' ') + ": expected " + expected + ", got " + output);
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
