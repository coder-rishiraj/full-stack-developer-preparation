import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Distinct Values Subarrays page (run by
 * `npm run problems:verify`).
 *
 * Expected answers come from a brute force that tests every subarray by comparing every pair inside
 * it (small inputs), from closed forms (all distinct: n(n + 1)/2, all equal: n, alternating: 2n - 1,
 * a list written twice), and on large random inputs from a reference that finds each value's
 * previous copy by sorting (value, index) pairs, with no hashing.
 *
 * Two programs on the page are too slow for n = 2 * 10^5 and are recognised by a method name:
 * - `countByCheckingEverySubarray` (every subarray from scratch, O(n^3)): medium inputs have
 *   n <= 40 and the "largest" inputs n = 200.
 * - `countByExtendingEachStart` (every start, extended until a repeat): the largest inputs have
 *   n = 2,000.
 */
class Tests {
    static int cases = 0;
    static final boolean CUBIC = declares("countByCheckingEverySubarray");
    static final boolean QUADRATIC = declares("countByExtendingEachStart");
    static final int MAX_N = 200_000;
    static final int MAX_X = 1_000_000_000;

    public static void main(String[] args) throws Exception {
        // The official CSES test stored with the site (public/tests/cses/cses-distinct-values-subarrays.json).
        check("100\n10 9 6 10 10 3 6 7 6 5 7 4 6 2 7 7 2 9 6 7 7 5 1 6 10 2 8 4 3 6 10 8 10 5 4 9 2 9 10 10 1 2 7 10 1 1 4 4 2 5 4 8 10 6 1 10 6 7 10 4 9 1 9 5 4 10 3 9 9 9 3 1 8 10 8 1 9 8 9 6 9 10 5 5 2 3 1 3 6 2 4 8 9 5 1 9 3 7 6 10\n", 370L);

        // Section 1 examples; the first is the dry-run input of every approach.
        check("6\n3 5 5 8 3 2\n", 13);
        check("6\n3 5 3 8 5 2\n", 15);
        check("3\n4 4 4\n", 3);
        check("4\n1 2 3 4\n", 10);

        // Edge cases from sections 3, 7 and 11.
        check("1\n1\n", 1);
        check("1\n1000000000\n", 1);
        check("2\n5 5\n", 2);
        check("2\n5 6\n", 3);
        check("4\n1 2 2 1\n", 6);                    // stale last index: left must not move back
        check("5\n9 1 2 3 9\n", 14);                 // the same value at both ends
        check("6\n1 2 1 2 1 2\n", 11);
        check("4\n1 1000000000 1 1000000000\n", 7);  // smallest and largest values
        check("3\n5 6\n7\n", 6);                     // numbers split over lines differently

        // Random small inputs against the brute force.
        Random random = new Random(20261219L);
        for (int t = 0; t < 2000; t++) {
            int n = 1 + random.nextInt(12);
            int range = new int[] {1, 2, 3, 5, 10, MAX_X}[random.nextInt(6)];
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(range);
            check(input(x), bruteForce(x));
        }
        // Medium random inputs.
        for (int t = 0; t < 200; t++) {
            int n = CUBIC ? 20 + random.nextInt(21) : 50 + random.nextInt(300);
            int[] x = new int[n];
            int range = 1 + random.nextInt(80);
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(range);
            check(input(x), bruteForce(x));
        }

        // The largest inputs (smaller for the two slow programs).
        int n = CUBIC ? 200 : QUADRATIC ? 2_000 : MAX_N;
        int[] distinct = new int[n];
        for (int i = 0; i < n; i++) distinct[i] = MAX_X - i;
        check(input(distinct), (long) n * (n + 1) / 2);              // 20,000,100,000 at n = 2 * 10^5
        check(input(collidingIds(n)), (long) n * (n + 1) / 2);      // values that crowd a few HashMap buckets
        int[] same = new int[n];
        Arrays.fill(same, MAX_X);
        check(input(same), n);                                        // only single elements
        int[] alternating = new int[n];
        for (int i = 0; i < n; i++) alternating[i] = 1 + i % 2;
        check(input(alternating), 2L * n - 1);
        int[] twice = new int[n];
        int half = n / 2;
        for (int i = 0; i < n; i++) twice[i] = 1 + i % half;
        // Ends before index half: i + 1 subarrays; ends r >= half: exactly half subarrays.
        check(input(twice), (long) half * (half + 1) / 2 + (long) (n - half) * half);
        for (int range : new int[] {1_000, 100_000, MAX_X}) {
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(range);
            check(input(x), bySortedPrevious(x));
        }
        // The two references agree on random inputs, so the sorted one can be trusted at size.
        for (int t = 0; t < 300; t++) {
            int[] x = new int[1 + random.nextInt(40)];
            for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(1 + t % 20);
            if (bruteForce(x) != bySortedPrevious(x)) throw new AssertionError("references disagree");
        }

        // The input guard rejects invalid tests.
        expectInvalid(new int[0]);
        expectInvalid(new int[] {0});
        expectInvalid(new int[] {MAX_X + 1});
        expectInvalid(new int[MAX_N + 1]);

        System.out.println("PASS " + cases + " cases");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    /** Counts subarrays by testing each one, comparing every pair of elements inside it. */
    static long bruteForce(int[] x) {
        long count = 0;
        for (int l = 0; l < x.length; l++) {
            for (int r = l; r < x.length; r++) {
                boolean repeat = false;
                for (int i = l; i <= r && !repeat; i++) {
                    for (int j = i + 1; j <= r; j++) {
                        if (x[i] == x[j]) {
                            repeat = true;
                            break;
                        }
                    }
                }
                if (!repeat) count++;
            }
        }
        return count;
    }

    /** Previous copy of each value found by sorting (value, index) pairs; the valid starts for
     *  end r are those after the latest previous copy among x[0..r]. */
    static long bySortedPrevious(int[] x) {
        int n = x.length;
        long[] pairs = new long[n];
        for (int i = 0; i < n; i++) pairs[i] = (long) x[i] * MAX_N * 2 + i;
        Arrays.sort(pairs);
        int[] previous = new int[n];
        Arrays.fill(previous, -1);
        for (int k = 1; k < n; k++) {
            if (pairs[k] / (MAX_N * 2L) == pairs[k - 1] / (MAX_N * 2L)) {
                previous[(int) (pairs[k] % (MAX_N * 2L))] = (int) (pairs[k - 1] % (MAX_N * 2L));
            }
        }
        int start = 0;
        long count = 0;
        for (int r = 0; r < n; r++) {
            start = Math.max(start, previous[r] + 1);
            count += r - start + 1;
        }
        return count;
    }

    /** Distinct ids that a HashMap with 2^19 buckets (its size for 2 * 10^5 keys) puts in about
     *  a hundred buckets: for each bucket, the low 19 bits are solved so that h ^ (h >>> 16) lands there. */
    static int[] collidingIds(int count) {
        int[] ids = new int[count];
        int k = 0;
        for (int bucket = 0; k < count; bucket++) {
            int top = bucket >>> 16;
            int low = bucket & 0xFFFF;
            for (int high = 0; high < 2048 && k < count; high++) {
                int value = (high << 19) | (top << 16) | ((low ^ (high << 3) ^ top) & 0xFFFF);
                if (value >= 1 && value <= MAX_X) ids[k++] = value;
            }
        }
        return ids;
    }

    /** Null when the input is valid, otherwise the reason it is not. */
    static String invalid(int[] x) {
        if (x.length < 1 || x.length > MAX_N) return "n must be in 1..2*10^5";
        for (int v : x) if (v < 1 || v > MAX_X) return "value " + v + " outside 1..10^9";
        return null;
    }

    static void expectInvalid(int[] x) {
        if (invalid(x) == null) throw new AssertionError("the input guard accepted an invalid input");
    }

    static String input(int[] x) {
        String problem = invalid(x);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        StringBuilder sb = new StringBuilder();
        sb.append(x.length).append('\n');
        for (int i = 0; i < x.length; i++) sb.append(i > 0 ? " " : "").append(x[i]);
        return sb.append('\n').toString();
    }

    static void check(String input, long expected) throws Exception {
        String output = run(input);
        String got = output.trim();
        if (!got.equals(String.valueOf(expected))) {
            String shown = input.length() > 80 ? input.substring(0, 80) + "..." : input;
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
