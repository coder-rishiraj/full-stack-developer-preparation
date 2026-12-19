import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.TreeMap;

/**
 * Tests for every "public class Main" on the Subarray Sums I page (run by `npm run problems:verify`).
 *
 * The page's two slow alternatives run these tests too. They are recognised by their method names:
 * `countByTripleLoop` (O(n^3)) gets inputs up to n = 300, `countByRunningSum` (O(n^2) in the worst
 * case) inputs up to n = 3,000. Every other program also gets the inputs at n = 2 * 10^5.
 */
class Tests {
    static int cases = 0;
    static final boolean CUBIC = declares("countByTripleLoop");
    static final boolean QUADRATIC = declares("countByRunningSum");
    /** The 100 values of the official test "100 61" with expected answer 19. */
    static final String OFFICIAL_VALUES = "7 6 4 6 2 9 4 8 10 4 10 3 7 10 2 9 4 1 7 4 5 9 9 7 9 6 5 10 8 4 "
            + "7 10 5 3 3 1 6 7 6 1 5 7 7 7 7 2 3 5 10 8 4 8 7 5 8 6 8 6 7 9 3 10 6 6 8 1 5 8 5 9 9 5 8 8 4 6 "
            + "6 3 1 2 1 2 9 2 10 9 9 6 5 7 9 10 5 8 2 7 4 1 4 7";

    public static void main(String[] args) throws Exception {
        // Section 1 examples; Example 1 is also every dry-run input on the page.
        check("6 8\n3 1 4 1 2 5\n", 3);
        check("4 5\n5 5 5 5\n", 4);
        check("3 10\n1 2 3\n", 0);

        // The official CSES tests stored with the site (public/tests/cses/cses-subarray-sums-i.json).
        check(input(50, repeat(1, 100)), 51);
        check(input(1_000_000_000, repeat(1_000_000_000, 100)), 100);
        check("100 61\n" + OFFICIAL_VALUES + "\n", 19);
        check(input(536_870_912, repeat(268_435_456, 20)), 19);
        check("10 7\n1 1 1 1 1 1 1 1 3 4\n", 4);
        check("5 1\n10 9 1 1 2\n", 2);

        // Edge cases from section 3.
        check("1 5\n5\n", 1);                          // n = 1, a match
        check("1 5\n4\n", 0);                          // n = 1, the value is too small
        check("1 5\n6\n", 0);                          // n = 1, the value is too big
        check("1 1000000000\n1000000000\n", 1);        // value and target at the limit
        check("3 1000000000\n1 1 1\n", 0);             // x larger than the whole array
        check("3 6\n1 2 3\n", 1);                      // only the whole array
        check("4 1\n1 1 1 1\n", 4);                    // every single element
        check("5 3\n9 9 3 9 9\n", 1);                  // a match surrounded by big values
        check("4 4\n2 2 2 2\n", 3);                    // duplicates: three overlapping pairs
        check("6 8\n3 1 4 1 2 5", 3);                  // no final newline
        check("6 8\n3 1 4\n1 2 5\n", 3);               // numbers over two lines

        // Random inputs against an independent triple loop.
        Random random = new Random(20261219L);
        int maxN = CUBIC ? 40 : 80;
        for (int t = 0; t < 1500; t++) {
            int n = 1 + random.nextInt(maxN);
            int bound = t % 3 == 0 ? 2 : t % 3 == 1 ? 10 : 1_000_000_000;
            int[] a = new int[n];
            for (int i = 0; i < n; i++) a[i] = 1 + random.nextInt(bound);
            long x;
            if (t % 4 == 0) {
                x = 1 + random.nextInt(bound);
            } else {
                int l = random.nextInt(n);
                int r = l + random.nextInt(n - l);
                long s = 0;
                for (int k = l; k <= r; k++) s += a[k];
                x = Math.min(1_000_000_000L, s);       // often an existing sum
            }
            check(input(x, a), byTripleLoop(a, x));
        }

        // Medium sizes: every program, the slow ones included.
        int medium = CUBIC ? 300 : 3_000;
        int[] mediumValues = new int[medium];
        for (int i = 0; i < medium; i++) mediumValues[i] = 1 + random.nextInt(10);
        check(input(25, mediumValues), byTreeMap(mediumValues, 25));
        check(input(1_000_000_000, repeat(1, medium)), 0);  // worst case for the running sum

        if (!CUBIC && !QUADRATIC) {
            int max = 200_000;
            // Every single element matches: the largest possible answer, n.
            check(input(1, repeat(1, max)), max);
            check(input(1_000_000_000, repeat(1_000_000_000, max)), max);
            // The largest prefix sums, 2 * 10^14, and a target no subarray reaches exactly.
            check(input(999_999_999, repeat(1_000_000_000, max)), 0);
            // Small values with a huge target: every window keeps growing (worst case for a running sum).
            check(input(1_000_000_000, repeat(1, max)), 0);
            check(input(100_000, repeat(1, max)), max - 100_000 + 1);
            // Random values, small and wide.
            int[] small = new int[max];
            for (int i = 0; i < max; i++) small[i] = 1 + random.nextInt(10);
            check(input(50, small), byTreeMap(small, 50));
            int[] wide = new int[max];
            for (int i = 0; i < max; i++) wide[i] = 1 + random.nextInt(1_000_000_000);
            long x = (long) wide[100] + wide[101] + wide[102];
            check(input(Math.min(x, 1_000_000_000L), wide), byTreeMap(wide, Math.min(x, 1_000_000_000L)));
        }

        // The test inputs themselves must be valid.
        expectInvalid(1, new int[] {});                         // n below 1
        expectInvalid(0, new int[] {1});                        // x below 1
        expectInvalid(1_000_000_001L, new int[] {1});           // x above 10^9
        expectInvalid(5, new int[] {0});                        // a value below 1
        expectInvalid(5, new int[] {-3});                       // negative values are not allowed
        expectInvalid(5, new int[200_001]);                     // n above 2 * 10^5

        System.out.println("PASS " + cases + " cases");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    /** Independent reference for small inputs: every subarray, summed from scratch. */
    static long byTripleLoop(int[] a, long x) {
        long count = 0;
        for (int l = 0; l < a.length; l++) {
            for (int r = l; r < a.length; r++) {
                long s = 0;
                for (int k = l; k <= r; k++) s += a[k];
                if (s == x) count++;
            }
        }
        return count;
    }

    /** Independent reference for large inputs: prefix counts in a TreeMap (no hashing, no window). */
    static long byTreeMap(int[] a, long x) {
        TreeMap<Long, Integer> seen = new TreeMap<>();
        seen.put(0L, 1);
        long prefix = 0;
        long count = 0;
        for (int v : a) {
            prefix += v;
            count += seen.getOrDefault(prefix - x, 0);
            seen.merge(prefix, 1, Integer::sum);
        }
        return count;
    }

    static int[] repeat(int value, int n) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    /** Null when (x, a) is a valid input, otherwise the reason it is not. */
    static String invalid(long x, int[] a) {
        if (a.length < 1 || a.length > 200_000) return "n must be in 1..2*10^5";
        if (x < 1 || x > 1_000_000_000L) return "x outside 1..10^9";
        for (int v : a) {
            if (v < 1 || v > 1_000_000_000) return "value " + v + " outside 1..10^9";
        }
        return null;
    }

    static void expectInvalid(long x, int[] a) {
        if (invalid(x, a) == null) throw new AssertionError("the input guard accepted an invalid input");
    }

    static String input(long x, int[] a) {
        String problem = invalid(x, a);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        StringBuilder sb = new StringBuilder();
        sb.append(a.length).append(' ').append(x).append('\n');
        for (int i = 0; i < a.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(a[i]);
        }
        return sb.append('\n').toString();
    }

    static void check(String input, long expected) throws Exception {
        String output = run(input);
        String got = output.trim();
        if (!got.equals(String.valueOf(expected)) || got.split("\\s+").length != 1) {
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
