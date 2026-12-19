import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Sliding Window Or page (run by `npm run problems:verify`).
 *
 * The page's slow alternatives run these tests too. They are recognised by their method names:
 * `xorOfWindowOrsFromScratch` (O(n * k)) skips any input with more than 3 * 10^7 element visits,
 * and `xorOfWindowOrsByBitCounts` (O(30 n), 0.3 to 2.3 s per official test) skips the extra
 * n = 10^7 inputs added here, keeping the official ones.
 */
class Tests {
    static int cases = 0;
    static int skipped = 0;
    static final boolean FROM_SCRATCH = declares("xorOfWindowOrsFromScratch");
    static final boolean BIT_COUNTS = declares("xorOfWindowOrsByBitCounts");

    public static void main(String[] args) throws Exception {
        // Section 1 examples; the first is also the dry-run input of every approach.
        check("8 3\n1 2 1 11\n", 3);           // values 1 3 7 4 9 8 6 2, window ORs 7 7 15 13 15 14
        check("5 1\n3 5 4 7\n", 5);            // k = 1: the XOR of the values 3 5 1 2 0
        check("5 5\n3 5 4 7\n", 7);            // k = n: one window, the OR of everything

        // The official CSES tests stored with the site (public/tests/cses/cses-sliding-window-or.json).
        check("100 20\n3 7 1 997\n", 1023);
        check("10000000 1000\n333333333 7 1 999999937\n", 1073741823);
        check("10000000 1000\n0 1 1 999999937\n", 5000191);
        check("10000000 1000\n0 1 1 999983\n", 1000447);
        check("10000000 10000000\n333333333 7 1 999999937\n", 1073741823);
        check("10000000 1\n1000000000 1000000000 1000000000 998244353\n", 860642281);
        check("10000000 3\n1000000000 1000000000 1000000000 998244353\n", 466742355);
        check("10000000 2\n1000000000 1000000000 1000000000 998244353\n", 1051631830);
        check("10000000 4\n1000000000 1000000000 1000000000 998244353\n", 304613300);
        check("10000000 1\n536870911 1 0 1000000000\n", 0);

        // Edge cases from section 3.
        check("1 1\n0 0 0 1\n", 0);                       // n = 1, value 0
        check("1 1\n1000000000 1000000000 1000000000 1\n", 1_000_000_000); // x_1 = x is not reduced mod c
        check("4 2\n5 3 9 1\n", 5);                       // c = 1: values 5 0 0 0, ORs 5 0 0
        check("5 2\n7 0 3 10\n", 4);                      // a = 0: values 7 3 3 3 3, ORs 7 3 3 3
        check("2 1\n1000000000 1000000000 1000000000 1000000000\n", 1_000_000_000); // second value is 0
        check("2 1\n999999999 999999999 0 1000000000\n", 999_999_998); // a * x = 999999998000000001 needs 60 bits
        check("6 6\n1000000000 999999999 999999999 1000000000\n", reference(6, 6, 1_000_000_000L, 999_999_999L, 999_999_999L, 1_000_000_000L));
        check("3 2\n536870912 1 0 1000000000\n", 0);      // bit 29 in every value, two equal windows
        check("8 3\n1 2 1 11", 3);                        // no final newline
        check("8 3\n1 2\n1 11\n", 3);                     // numbers over two lines

        // Random small inputs against an independent reference (BigInteger generator, nested loops).
        Random random = new Random(20261219L);
        for (int t = 0; t < 2000; t++) {
            int n = 1 + random.nextInt(60);
            int k = 1 + random.nextInt(n);
            long bound = t % 3 == 0 ? 16 : t % 3 == 1 ? 1_000 : 1_000_000_000L;
            long x = Math.floorMod(random.nextLong(), bound + 1);
            long a = Math.floorMod(random.nextLong(), bound + 1);
            long b = Math.floorMod(random.nextLong(), bound + 1);
            long c = 1 + Math.floorMod(random.nextLong(), bound);
            check(n + " " + k + "\n" + x + " " + a + " " + b + " " + c + "\n", reference(n, k, x, a, b, c));
        }

        // Medium sizes: every program, the slow ones included.
        for (int k : new int[] {1, 2, 3, 100, 2_999, 3_000}) {
            check("3000 " + k + "\n12345 678910 111213 999999937\n", reference(3_000, k, 12_345, 678_910, 111_213, 999_999_937));
        }

        // Extra inputs at the largest n, checked against an independent O(n log k) method.
        if (!FROM_SCRATCH && !BIT_COUNTS) {
            int n = 10_000_000;
            for (int k : new int[] {5_000_000, 9_999_999, 4_096, 4_097, 7}) {
                long x = 987_654_321, a = 1_000_000_000, b = 123_456_789, c = 1_000_000_000;
                check(n + " " + k + "\n" + x + " " + a + " " + b + " " + c + "\n", doublingReference(n, k, x, a, b, c));
            }
        }

        // The test inputs themselves must be valid.
        expectInvalid("0 1\n1 1 1 1\n");                  // n below 1
        expectInvalid("3 4\n1 1 1 1\n");                  // k above n
        expectInvalid("3 0\n1 1 1 1\n");                  // k below 1
        expectInvalid("10000001 1\n1 1 1 1\n");           // n above 10^7
        expectInvalid("3 1\n1 1 1 0\n");                  // c below 1
        expectInvalid("3 1\n1000000001 1 1 5\n");         // x above 10^9

        System.out.println("PASS " + cases + " cases" + (skipped > 0 ? " (" + skipped + " too slow for this approach, skipped)" : ""));
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    /** Independent reference: the generator in BigInteger, every window ORed from scratch. */
    static int reference(int n, int k, long x, long a, long b, long c) {
        int[] v = new int[n];
        BigInteger cur = BigInteger.valueOf(x);
        for (int i = 0; i < n; i++) {
            if (i > 0) cur = cur.multiply(BigInteger.valueOf(a)).add(BigInteger.valueOf(b)).mod(BigInteger.valueOf(c));
            v[i] = cur.intValueExact();
        }
        int answer = 0;
        for (int s = 0; s + k <= n; s++) {
            int or = 0;
            for (int i = s; i < s + k; i++) or |= v[i];
            answer ^= or;
        }
        return answer;
    }

    /**
     * Independent reference for large n: after round j, t[i] is the OR of the 2^j values starting at i
     * (rounds computed in place). A window of length k is covered by two overlapping runs of length
     * 2^p <= k, the one starting at its first value and the one ending at its last value.
     */
    static int doublingReference(int n, int k, long x, long a, long b, long c) {
        int[] t = new int[n];
        long cur = x;
        for (int i = 0; i < n; i++) {
            if (i > 0) cur = (a * cur + b) % c;
            t[i] = (int) cur;
        }
        int len = 1;
        while (2L * len <= k) {
            for (int i = 0; i + len < n; i++) t[i] |= t[i + len];
            len *= 2;
        }
        int answer = 0;
        for (int s = 0; s + k <= n; s++) answer ^= t[s] | t[s + k - len];
        return answer;
    }

    /** Null when the input is valid, otherwise the reason it is not. */
    static String invalid(String input) {
        String[] tok = input.trim().split("\\s+");
        if (tok.length != 6) return "expected 6 numbers";
        long n = Long.parseLong(tok[0]), k = Long.parseLong(tok[1]);
        long x = Long.parseLong(tok[2]), a = Long.parseLong(tok[3]), b = Long.parseLong(tok[4]), c = Long.parseLong(tok[5]);
        if (n < 1 || n > 10_000_000) return "n must be in 1..10^7";
        if (k < 1 || k > n) return "k must be in 1..n";
        if (x < 0 || x > 1_000_000_000 || a < 0 || a > 1_000_000_000 || b < 0 || b > 1_000_000_000) return "x, a, b must be in 0..10^9";
        if (c < 1 || c > 1_000_000_000) return "c must be in 1..10^9";
        return null;
    }

    static void expectInvalid(String input) {
        if (invalid(input) == null) throw new AssertionError("the input guard accepted an invalid input: " + input);
    }

    static void check(String input, int expected) throws Exception {
        String problem = invalid(input);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        String[] tok = input.trim().split("\\s+");
        long n = Long.parseLong(tok[0]), k = Long.parseLong(tok[1]);
        if (FROM_SCRATCH && (n - k + 1) * k > 30_000_000L) {
            skipped++;
            return;
        }
        String output = run(input);
        String got = output.trim();
        if (!got.equals(String.valueOf(expected))) {
            String shown = input.length() > 60 ? input.substring(0, 60) + "..." : input;
            throw new AssertionError("input " + shown + "\nexpected " + expected + ", got " + output);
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
