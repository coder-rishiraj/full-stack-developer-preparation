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
 * The slow alternative (every window summed from scratch, O(n * k)) is recognised by its method name
 * `xorOfWindowSumsFromScratch` and gets inputs up to n = 3,000 only. Every other program also gets
 * the inputs at n = 10^7, whose expected answers were computed independently (Python, exact integers).
 */
class Tests {
    static int cases = 0;
    static final boolean SLOW = declares("xorOfWindowSumsFromScratch");

    public static void main(String[] args) throws Exception {
        // Section 1 examples; the first is also every dry-run input on the page.
        check(input(6, 3, 3, 5, 2, 11), 4);           // values 3 6 10 8 9 3, sums 19 24 27 20
        check(input(5, 1, 3, 5, 2, 11), 14);          // k = 1: the XOR of the values themselves
        check(input(4, 4, 10, 0, 7, 8), 31);          // k = n, and x_1 = 10 is not reduced mod 8

        // The official CSES tests stored with the site (public/tests/cses/cses-sliding-window-sum.json).
        check(input(100, 20, 3, 7, 1, 997), 13949);
        check(input(1, 1, 1, 1, 1, 1), 1);            // reducing x mod c would print 0
        if (!SLOW) {
            check(input(10_000_000, 5_000_000, 333_333_333, 7, 1, 999_999_937), 2_499_395_541_124_307L);
        }

        // Edge cases from sections 3 and 7.
        check(input(8, 3, 4, 3, 1, 10), 13);          // values 4 3 0 1 4 3 0 1 (a repeating cycle)
        check(input(1, 1, 1_000_000_000, 1_000_000_000, 1_000_000_000, 1_000_000_000), 1_000_000_000);
        check(input(5, 5, 0, 0, 0, 1), 0);            // all zeros
        check(input(5, 2, 1_000_000_000, 5, 5, 1), 1_000_000_000); // c = 1: 10^9 then zeros
        check(input(3, 2, 7, 0, 0, 5), 7);            // values 7 0 0: sums 7 and 0
        check(input(2, 1, 2, 3, 4, 5), 2);            // values 2 0

        // Random small inputs against an independent brute force.
        Random random = new Random(20261219L);
        for (int t = 0; t < 1500; t++) {
            int n = 1 + random.nextInt(t % 5 == 0 ? 3 : 60);
            int k = 1 + random.nextInt(n);
            long c = t % 3 == 0 ? 1 + random.nextInt(20) : 1 + random.nextInt(1_000_000_000);
            long x = random.nextInt(1_000_000_001);
            long a = t % 7 == 0 ? 0 : random.nextInt(1_000_000_001);
            long b = random.nextInt(1_000_000_001);
            check(input(n, k, x, a, b, c), bruteForce(n, k, x, a, b, c));
        }

        // Medium sizes: every program, the slow one included.
        check(input(3_000, 1_500, 999_999_999, 999_999_999, 999_999_999, 999_999_937),
                bruteForce(3_000, 1_500, 999_999_999, 999_999_999, 999_999_999, 999_999_937));
        check(input(3_000, 1, 123, 456, 789, 1_000_000_000), bruteForce(3_000, 1, 123, 456, 789, 1_000_000_000));
        check(input(3_000, 3_000, 5, 1, 1, 7), bruteForce(3_000, 3_000, 5, 1, 1, 7));

        if (!SLOW) {
            // n = 10^7. Expected answers computed independently with exact integers.
            // One window of size 10^7 with values near 10^9: the sum is 9,999,999,990,000,001 > 2^53.
            check(input(10_000_000, 10_000_000, 1_000_000_000, 0, 999_999_999, 1_000_000_000), 9_999_999_990_000_001L);
            // Values 999999999, 999999998, ...: every window sum is about 9.45 * 10^15 > 2^53.
            check(input(10_000_000, 9_500_000, 999_999_999, 1, 999_999_999, 1_000_000_000), 9_449_940_459_939_664L);
            check(input(10_000_000, 1, 123_456_789, 987_654_321, 555_555_555, 999_999_999), 675_520_170L);
            check(input(10_000_000, 3, 1_000_000_000, 1_000_000_000, 1_000_000_000, 1), 1_000_000_000L);
            check(input(10_000_000, 9_999_999, 7, 1_000_000_000, 1_000_000_000, 999_999_937), 317_385_403L);
        }

        // The test inputs themselves must be valid.
        expectInvalid(0, 0, 1, 1, 1, 1);                       // n below 1
        expectInvalid(3, 4, 1, 1, 1, 1);                       // k above n
        expectInvalid(10_000_001, 1, 1, 1, 1, 1);              // n above 10^7
        expectInvalid(3, 1, 1_000_000_001, 1, 1, 1);           // x above 10^9
        expectInvalid(3, 1, 1, 1, 1, 0);                       // c below 1

        System.out.println("PASS " + cases + " cases");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    /** Independent reference: build the array, add every window from scratch. */
    static long bruteForce(int n, int k, long x, long a, long b, long c) {
        long[] v = new long[n];
        v[0] = x;
        for (int i = 1; i < n; i++) v[i] = (a * v[i - 1] + b) % c;
        long answer = 0;
        for (int s = 0; s + k <= n; s++) {
            long sum = 0;
            for (int i = s; i < s + k; i++) sum += v[i];
            answer ^= sum;
        }
        return answer;
    }

    /** Null when the input is valid, otherwise the reason it is not. */
    static String invalid(long n, long k, long x, long a, long b, long c) {
        if (n < 1 || n > 10_000_000) return "n must be in 1..10^7";
        if (k < 1 || k > n) return "k must be in 1..n";
        if (x < 0 || x > 1_000_000_000 || a < 0 || a > 1_000_000_000 || b < 0 || b > 1_000_000_000) {
            return "x, a, b must be in 0..10^9";
        }
        if (c < 1 || c > 1_000_000_000) return "c must be in 1..10^9";
        return null;
    }

    static void expectInvalid(long n, long k, long x, long a, long b, long c) {
        if (invalid(n, k, x, a, b, c) == null) throw new AssertionError("the input guard accepted an invalid input");
    }

    static String input(long n, long k, long x, long a, long b, long c) {
        String problem = invalid(n, k, x, a, b, c);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        return n + " " + k + "\n" + x + " " + a + " " + b + " " + c + "\n";
    }

    static void check(String input, long expected) throws Exception {
        String output = run(input);
        String got = output.trim();
        if (!got.equals(String.valueOf(expected)) || got.split("\\s+").length != 1) {
            throw new AssertionError("input " + input.replace('\n', '/') + "\nexpected " + expected + ", got " + output);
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
