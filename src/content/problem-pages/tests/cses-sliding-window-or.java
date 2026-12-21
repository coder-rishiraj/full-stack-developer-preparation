import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Sliding Window Or page (run by `npm run problems:verify`).
 *
 * Expected answers come from the statement's examples, the official CSES tests, and an independent
 * reference: small inputs OR each window from scratch; large inputs use, for each bit, the last position
 * where it appeared (a method the page does not use), so the reference is independent of the page's code.
 *
 * The page's recompute-every-window alternative (O(n*k)) is recognised by its method `orOf`. It runs
 * every case except the n = 10^7 inputs with a middle-sized k: the three official tests with k = 1000
 * (10^10 ORs, about 3 s each) and the k near n/2 case (about 2.5 * 10^13 ORs). For the latter it gets
 * n = 4,000, k = 2,000 instead. At k <= 4 and k = n it does about n ORs, so it runs those n = 10^7
 * inputs like every other program.
 */
class Tests {
    static int cases = 0;
    static final boolean SLOW = declares("orOf");
    static final int MAX_N = 10_000_000;
    static final long MAX_V = 1_000_000_000L;

    public static void main(String[] args) throws Exception {
        // The CSES example, the page's second example, and the inputs traced in sections 4, 7 and 11.
        expect("8 5\n3 7 1 11\n", "4");
        expect("5 2\n1 1 1 1000\n", "2");                           // the front-slot and no-reset bugs print 0
        expect("8 1\n3 7 1 11\n", "13");                            // k = 1: the xor of all values
        expect("8 8\n3 7 1 11\n", "15");                            // k = n: the OR of everything
        expect("8 3\n3 7 1 11\n", "15");                            // k = 3: two rebuilds
        expect("6 3\n0 5 0 7\n", "0");                              // all values 0
        expect("4 2\n5 3 9 1\n", "5");                              // c = 1: values after the first are 0
        expect("1 1\n5 1 0 3\n", "5");                              // x >= c: x_1 is not reduced

        // The official CSES tests stored with the site (public/tests/cses/cses-sliding-window-or.json).
        expect("100 20\n3 7 1 997\n", "1023");
        if (!SLOW) {
            expect("10000000 1000\n333333333 7 1 999999937\n", "1073741823");
            expect("10000000 1000\n0 1 1 999999937\n", "5000191");
            expect("10000000 1000\n0 1 1 999983\n", "1000447");
        }
        expect("10000000 10000000\n333333333 7 1 999999937\n", "1073741823");
        expect("10000000 1\n1000000000 1000000000 1000000000 998244353\n", "860642281");
        expect("10000000 3\n1000000000 1000000000 1000000000 998244353\n", "466742355");
        expect("10000000 2\n1000000000 1000000000 1000000000 998244353\n", "1051631830");
        expect("10000000 4\n1000000000 1000000000 1000000000 998244353\n", "304613300");
        expect("10000000 1\n536870911 1 0 1000000000\n", "0");

        // Edge cases: n = 1, k = 1 with x = 0, a = 0 (constant after the first value), all values 10^9.
        check(1, 1, 0, 0, 0, 1);
        check(1, 1, MAX_V, MAX_V, MAX_V, MAX_V);
        check(5, 3, 7, 0, 4, 10);
        check(6, 2, MAX_V, 1, 0, MAX_V);                            // x_1 = 10^9, then 0s
        check(6, 6, 999_999_999, 1, 0, MAX_V);                      // every value 999999999

        // Random small inputs against OR-ing each window from scratch.
        Random random = new Random(3405L);
        for (int t = 0; t < 2000; t++) {
            int n = 1 + random.nextInt(40);
            int k = 1 + random.nextInt(n);
            long c = 1 + (t % 2 == 0 ? random.nextInt(20) : random.nextInt(1_000_000_000));
            check(n, k, random.nextInt(1_000_000_001), random.nextInt(1_000_000_001), random.nextInt(1_000_000_001), c);
        }

        // Largest n = 10^7 against the reference: k near n/2 (reduced for the slow rung), and sparse bits.
        if (SLOW) {
            check(4_000, 2_000, 333_333_333, 7, 1, 999_999_937);
            check(4_000, 1_999, 1, 2, 0, 1_000_000_000);
        } else {
            check(MAX_N, MAX_N / 2 + 1, 999_999_999, 1, 999_999_999, MAX_V);
            check(MAX_N, 777, 1, 2, 0, 1_000_000_000);              // powers of two, then their residues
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

    /** The expected answer: direct ORs for small n; for large n, the last position of each bit. */
    static long reference(int n, int k, long x, long a, long b, long c) {
        int[] v = generate(n, x, a, b, c);
        long answer = 0;
        if ((long) n * k <= 5_000_000L) {
            for (int s = 0; s + k <= n; s++) {
                long w = 0;
                for (int j = s; j < s + k; j++) w |= v[j];
                answer ^= w;
            }
            return answer;
        }
        int[] last = new int[31];
        java.util.Arrays.fill(last, -1);
        for (int i = 0; i < n; i++) {
            for (int bit = 0; bit < 31; bit++) if ((v[i] >>> bit & 1) == 1) last[bit] = i;
            if (i >= k - 1) {
                long w = 0;
                for (int bit = 0; bit < 31; bit++) if (last[bit] >= i - k + 1) w |= 1L << bit;
                answer ^= w;
            }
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
