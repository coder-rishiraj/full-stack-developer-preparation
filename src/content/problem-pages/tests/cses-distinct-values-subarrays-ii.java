import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * Tests for every "public class Main" on the Distinct Values Subarrays II page (run by
 * `npm run problems:verify`).
 *
 * The page's slow alternative runs these tests too. It is recognised by its method name:
 * `countByGrowingSets` (O(n^2) in the worst case) gets inputs up to n = 3,000. Every other program
 * also gets the inputs at n = 2 * 10^5.
 */
class Tests {
    static int cases = 0;
    static final boolean QUADRATIC = declares("countByGrowingSets");
    /** The 100 values of the official test "100 3" with expected answer 641. */
    static final String OFFICIAL_VALUES = "3 2 3 4 3 3 4 2 3 1 4 4 1 3 4 4 3 1 3 1 4 2 2 3 4 3 2 1 1 1 4 1 1 2 2 "
            + "1 3 2 4 3 1 3 4 2 1 3 2 2 2 1 4 4 1 4 3 3 3 1 2 1 2 3 1 2 4 3 1 2 4 3 1 4 3 2 1 4 3 4 1 2 3 3 2 2 "
            + "2 4 4 4 3 2 2 3 4 2 4 2 4 3 1 1";

    public static void main(String[] args) throws Exception {
        // Section 1 examples; Example 1 is also every dry-run input on the page.
        check("6 2\n4 7 4 1 1 7\n", 14);
        check("4 1\n5 5 5 5\n", 10);
        check("3 3\n1 2 3\n", 6);

        // The official CSES tests stored with the site (public/tests/cses/cses-distinct-values-subarrays-ii.json).
        check("100 3\n" + OFFICIAL_VALUES + "\n", 641);
        check("5 2\n1 2 3 1 1\n", 10);

        // Edge cases from section 3.
        check("1 1\n1000000000\n", 1);                 // n = 1
        check("4 1\n1 2 3 4\n", 4);                    // k = 1, all different: only single elements
        check("4 4\n1 2 3 4\n", 10);                   // k = n: every subarray
        check("4 2\n1 2 3 4\n", 7);                    // all different, k = 2: lengths 1 and 2
        check("5 1\n3 3 8 8 8\n", 9);                  // k = 1: runs of equal values, 3 + 6
        check("6 2\n1 1000000000 1 1000000000 999999999 1\n", 14); // values near the limit
        check("6 2\n4 7 4 1 1 7", 14);                 // no final newline
        check("6 2\n4 7 4\n1 1 7\n", 14);              // numbers over two lines

        // Random inputs against an independent brute force (every subarray, distinct values from scratch).
        Random random = new Random(20261219L);
        for (int t = 0; t < 1500; t++) {
            int n = 1 + random.nextInt(60);
            int k = 1 + random.nextInt(n);
            int bound = t % 3 == 0 ? 2 : t % 3 == 1 ? 6 : 1_000_000_000;
            int[] a = new int[n];
            for (int i = 0; i < n; i++) a[i] = 1 + random.nextInt(bound);
            check(input(k, a), byBruteForce(a, k));
        }

        // Medium sizes: every program, the slow one included.
        int medium = 3_000;
        int[] mediumValues = new int[medium];
        for (int i = 0; i < medium; i++) mediumValues[i] = 1 + random.nextInt(20);
        check(input(5, mediumValues), byLastOccurrences(mediumValues, 5));
        check(input(medium, distinctValues(medium)), (long) medium * (medium + 1) / 2);

        if (!QUADRATIC) {
            int max = 200_000;
            long all = (long) max * (max + 1) / 2;     // 20,000,100,000: beyond int
            // The largest answer, twice: every subarray qualifies.
            check(input(max, distinctValues(max)), all);
            check(input(1, repeat(1_000_000_000, max)), all);
            // All different with k = 1: only the n single elements.
            check(input(1, distinctValues(max)), max);
            // All different with k = 1000: lengths 1..1000 at every start that has room.
            long expected = 0;
            for (int len = 1; len <= 1000; len++) expected += max - len + 1;
            check(input(1000, distinctValues(max)), expected);
            // Random values, few and many different ones.
            int[] few = new int[max];
            for (int i = 0; i < max; i++) few[i] = 1 + random.nextInt(10);
            check(input(3, few), byLastOccurrences(few, 3));
            int[] wide = new int[max];
            for (int i = 0; i < max; i++) wide[i] = 1 + random.nextInt(1_000_000_000);
            check(input(500, wide), byLastOccurrences(wide, 500));
            int[] mid = new int[max];
            for (int i = 0; i < max; i++) mid[i] = 1 + random.nextInt(5_000);
            check(input(2_000, mid), byLastOccurrences(mid, 2_000));
        }

        // The test inputs themselves must be valid.
        expectInvalid(1, new int[] {});                         // n below 1
        expectInvalid(0, new int[] {1});                        // k below 1
        expectInvalid(2, new int[] {1});                        // k above n
        expectInvalid(1, new int[] {0});                        // a value below 1
        expectInvalid(1, new int[200_001]);                     // n above 2 * 10^5

        System.out.println("PASS " + cases + " cases");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    /** Independent reference for small inputs: every subarray, its distinct values counted from scratch. */
    static long byBruteForce(int[] a, int k) {
        long count = 0;
        for (int l = 0; l < a.length; l++) {
            for (int r = l; r < a.length; r++) {
                Set<Integer> values = new HashSet<>();
                for (int i = l; i <= r; i++) values.add(a[i]);
                if (values.size() <= k) count++;
            }
        }
        return count;
    }

    /**
     * Independent reference for large inputs, with no window: a Fenwick tree marks the positions that are
     * the last occurrence (so far) of their value. The subarray a[l..r] has as many distinct values as there
     * are marks in [l, r], so the smallest valid l lies just after the (marks - k)-th mark.
     */
    static long byLastOccurrences(int[] a, int k) {
        int n = a.length;
        int[] tree = new int[n + 1];
        TreeMap<Integer, Integer> last = new TreeMap<>();
        int marks = 0;
        long count = 0;
        for (int r = 0; r < n; r++) {
            Integer previous = last.put(a[r], r);
            if (previous != null) {
                add(tree, previous, -1);
                marks--;
            }
            add(tree, r, 1);
            marks++;
            int smallestLeft = marks <= k ? 0 : positionOfMark(tree, marks - k) + 1;
            count += r - smallestLeft + 1;
        }
        return count;
    }

    static void add(int[] tree, int position, int delta) {
        for (int i = position + 1; i < tree.length; i += i & -i) tree[i] += delta;
    }

    /** 0-based position of the t-th mark from the left (t >= 1). */
    static int positionOfMark(int[] tree, int t) {
        int position = 0;
        for (int step = Integer.highestOneBit(tree.length); step > 0; step >>= 1) {
            if (position + step < tree.length && tree[position + step] < t) {
                position += step;
                t -= tree[position];
            }
        }
        return position;                           // the mark sits at 1-based index position + 1
    }

    static int[] repeat(int value, int n) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    static int[] distinctValues(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = 1_000_000_000 - 3 * i;   // all different, all in range
        return a;
    }

    /** Null when (k, a) is a valid input, otherwise the reason it is not. */
    static String invalid(int k, int[] a) {
        if (a.length < 1 || a.length > 200_000) return "n must be in 1..2*10^5";
        if (k < 1 || k > a.length) return "k outside 1..n";
        for (int v : a) {
            if (v < 1 || v > 1_000_000_000) return "value " + v + " outside 1..10^9";
        }
        return null;
    }

    static void expectInvalid(int k, int[] a) {
        if (invalid(k, a) == null) throw new AssertionError("the input guard accepted an invalid input");
    }

    static String input(int k, int[] a) {
        String problem = invalid(k, a);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        StringBuilder sb = new StringBuilder();
        sb.append(a.length).append(' ').append(k).append('\n');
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
