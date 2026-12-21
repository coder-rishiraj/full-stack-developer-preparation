import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Sliding Window Sum page (run by `npm run problems:verify`).
 *
 * Expected answers come from the statement's examples, the official CSES tests, and an independent
 * reference: small inputs sum each window from scratch, large inputs use prefix sums held in this file.
 *
 * The page's recompute-every-window alternative (O(n*k)) is recognised by its method `sumOf`. It runs
 * every case except the n = 10^7 inputs whose k is near n/2 (about 2.5 * 10^13 additions); for those it
 * gets n = 4,000, k = 2,000 instead. At k = 1 and k = n it does about n additions, so it runs the
 * n = 10^7 inputs like every other program.
 */
class Tests {
    static int cases = 0;
    static final boolean SLOW = declares("sumOf");
    static final int MAX_N = 10_000_000;
    static final long MAX_V = 1_000_000_000L;

    public static void main(String[] args) throws Exception {
        // The CSES example, the page's second example, and the inputs traced in sections 4, 7 and 11.
        expect("8 5\n3 7 1 11\n", "12");
        expect("3 3\n999999999 1 0 1000000000\n", "2999999997");    // a sum above the int range
        expect("8 1\n3 7 1 11\n", "13");                            // k = 1: the xor of all values
        expect("8 8\n3 7 1 11\n", "31");                            // k = n: the total
        expect("4 2\n5 3 9 1\n", "5");                              // c = 1: values after the first are 0
        expect("1 1\n5 1 0 3\n", "5");                              // x >= c: x_1 is not reduced
        expect("3 3\n1000000000 1000000000 0 999999937\n", "1000254016");   // the int-generator bug prints 48618945

        // The official CSES tests stored with the site (public/tests/cses/cses-sliding-window-sum.json).
        expect("100 20\n3 7 1 997\n", "13949");
        expect("1 1\n1 1 1 1\n", "1");
        if (!SLOW) expect("10000000 5000000\n333333333 7 1 999999937\n", "2499395541124307");

        // Edge cases: n = 1, k = 1 with x = 0, a = 0 (constant after the first value), all values 10^9.
        check(1, 1, 0, 0, 0, 1);
        check(1, 1, MAX_V, MAX_V, MAX_V, MAX_V);
        check(5, 3, 7, 0, 4, 10);
        check(6, 2, MAX_V, 1, 0, MAX_V);                            // x_1 = 10^9, then 0s
        check(6, 6, 999_999_999, 1, 0, MAX_V);                      // every value 999999999

        // Random small inputs against summing each window from scratch.
        Random random = new Random(3220L);
        for (int t = 0; t < 2000; t++) {
            int n = 1 + random.nextInt(40);
            int k = 1 + random.nextInt(n);
            long c = 1 + (t % 2 == 0 ? random.nextInt(20) : random.nextInt(1_000_000_000));
            check(n, k, random.nextInt(1_000_000_001), random.nextInt(1_000_000_001), random.nextInt(1_000_000_001), c);
        }

        // Largest n = 10^7 with values near 10^9: k = 1, k = n, and k near n/2 (reduced for the slow rung).
        check(MAX_N, 1, MAX_V, MAX_V, MAX_V, 998_244_353);
        check(MAX_N, MAX_N, MAX_V, MAX_V, MAX_V, 998_244_353);      // one sum near 5 * 10^15
        if (SLOW) {
            check(4_000, 2_000, 333_333_333, 7, 1, 999_999_937);
        } else {
            check(MAX_N, MAX_N / 2 + 1, 999_999_999, 1, 999_999_999, MAX_V);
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

    /** The expected answer: direct sums for small n, prefix sums for large n. */
    static long reference(int n, int k, long x, long a, long b, long c) {
        int[] v = generate(n, x, a, b, c);
        long answer = 0;
        if ((long) n * k <= 5_000_000L) {
            for (int s = 0; s + k <= n; s++) {
                long sum = 0;
                for (int j = s; j < s + k; j++) sum += v[j];
                answer ^= sum;
            }
            return answer;
        }
        long[] prefix = new long[n + 1];
        for (int i = 0; i < n; i++) prefix[i + 1] = prefix[i] + v[i];
        for (int s = 0; s + k <= n; s++) answer ^= prefix[s + k] - prefix[s];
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
