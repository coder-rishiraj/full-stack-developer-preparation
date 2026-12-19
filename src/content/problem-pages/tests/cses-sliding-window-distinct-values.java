import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Tests for every "public class Main" on the Sliding Window Distinct Values page (run by
 * `npm run problems:verify`).
 *
 * The page's slow alternative (method `countByRebuildingSet`, O(n * k)) gets inputs with n * k up to
 * a few million; every other program also gets the inputs at n = 2 * 10^5.
 */
class Tests {
    static int cases = 0;
    static final boolean SLOW = declares("countByRebuildingSet");
    /** The official CSES test stored with the site: n = 100, k = 10. */
    static final String OFFICIAL_VALUES = "10 9 6 10 10 3 6 7 6 5 7 4 6 2 7 7 2 9 6 7 7 5 1 6 10 2 8 4 3 6 10 8 10 5 4 9 2 9 10 10 1 2 7 10 1 1 4 4 2 5 4 8 10 6 1 10 6 7 10 4 9 1 9 5 4 10 3 9 9 9 3 1 8 10 8 1 9 8 9 6 9 10 5 5 2 3 1 3 6 2 4 8 9 5 1 9 3 7 6 10";
    static final String OFFICIAL_OUTPUT = "6 6 6 6 7 6 5 5 6 6 5 5 5 6 6 7 7 8 8 9 9 8 7 6 7 7 7 8 8 7 6 7 6 7 6 5 5 6 5 5 6 6 7 6 7 7 7 7 8 7 6 7 6 6 7 7 7 7 6 6 6 6 6 7 6 5 5 5 5 5 6 5 5 6 6 7 7 8 7 7 7 7 7 8 8 8 8 8 9 9 9";

    public static void main(String[] args) throws Exception {
        // Section 1 examples; Example 1 is also the dry-run input of the hash map approach.
        check("7 3\n1 2 1 3 2 2 1\n", "2 3 3 2 2");
        check("5 5\n1000000000 3 1000000000 3 8\n", "3");
        // The dry-run input of the compression approach.
        check("7 3\n40 7 40 1000000000 7 7 40\n", "2 3 3 2 2");

        // The official CSES test (public/tests/cses/cses-sliding-window-distinct-values.json).
        check("100 10\n" + OFFICIAL_VALUES + "\n", OFFICIAL_OUTPUT);

        // Edge cases from section 3.
        check("1 1\n5\n", "1");                                  // n = 1
        check("4 1\n9 9 9 9\n", "1 1 1 1");                      // k = 1: every window has one value
        check("4 4\n9 9 9 9\n", "1");                            // k = n, all equal
        check("4 4\n1 2 3 4\n", "4");                            // k = n, all different
        check("6 2\n1 1000000000 1 1000000000 1 1000000000\n", "2 2 2 2 2"); // value limits
        check("5 3\n3 3 3 7 7\n", "1 2 2");                      // a value's last copy leaves
        check("7 3\n1 2 1 3 2 2 1", "2 3 3 2 2");                // no final newline
        check("7 3\n1 2 1\n3 2\n2 1\n", "2 3 3 2 2");            // numbers over several lines

        // Random inputs against an independent reference (a TreeSet per window).
        Random random = new Random(20261219L);
        for (int t = 0; t < 1500; t++) {
            int n = 1 + random.nextInt(60);
            int k = 1 + random.nextInt(n);
            int bound = t % 3 == 0 ? 3 : t % 3 == 1 ? 20 : 1_000_000_000;
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(bound);
            check(input(k, x), byTreeSetPerWindow(x, k));
        }

        // Medium sizes: every program, the slow one included.
        int[] medium = randomValues(random, 3_000, 50);
        check(input(1_500, medium), byTreeMap(medium, 1_500));
        check(input(1, medium), byTreeMap(medium, 1));
        check(input(3_000, medium), byTreeMap(medium, 3_000));

        if (!SLOW) {
            int max = 200_000;
            // All equal at the value limit, k = n: one window with one value.
            check(input(max, repeat(1_000_000_000, max)), "1");
            // All different: every window of size k has k distinct values.
            int[] increasing = new int[max];
            for (int i = 0; i < max; i++) increasing[i] = i + 1;
            check(input(100_000, increasing), byTreeMap(increasing, 100_000));
            check(input(1, increasing), byTreeMap(increasing, 1));
            // Random values: few distinct, many distinct, and k = 2.
            int[] small = randomValues(random, max, 10);
            check(input(100_000, small), byTreeMap(small, 100_000));
            int[] wide = randomValues(random, max, 1_000_000_000);
            check(input(100_000, wide), byTreeMap(wide, 100_000));
            check(input(2, wide), byTreeMap(wide, 2));
            int[] thousand = randomValues(random, max, 1_000);
            check(input(1_000, thousand), byTreeMap(thousand, 1_000));
            // Values built to share a few HashMap buckets (section 9).
            int[] colliding = collidingValues(max);
            check(input(50_000, colliding), byTreeMap(colliding, 50_000));
        }

        // The test inputs themselves must be valid.
        expectInvalid(1, new int[] {});                          // n below 1
        expectInvalid(0, new int[] {1});                         // k below 1
        expectInvalid(2, new int[] {1});                         // k above n
        expectInvalid(1, new int[] {0});                         // a value below 1
        expectInvalid(1, new int[] {1_000_000_001});             // a value above 10^9
        expectInvalid(1, new int[200_001]);                      // n above 2 * 10^5

        System.out.println("PASS " + cases + " cases");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    /** Independent reference for small inputs: a fresh TreeSet for every window. */
    static String byTreeSetPerWindow(int[] x, int k) {
        StringBuilder sb = new StringBuilder();
        for (int s = 0; s + k <= x.length; s++) {
            TreeSet<Integer> set = new TreeSet<>();
            for (int i = s; i < s + k; i++) set.add(x[i]);
            sb.append(set.size()).append(' ');
        }
        return sb.toString().trim();
    }

    /** Independent reference for large inputs: sliding counts in a TreeMap (no hashing, no sorting). */
    static String byTreeMap(int[] x, int k) {
        TreeMap<Integer, Integer> count = new TreeMap<>();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < x.length; i++) {
            count.merge(x[i], 1, Integer::sum);
            if (i >= k) {
                if (count.merge(x[i - k], -1, Integer::sum) == 0) count.remove(x[i - k]);
            }
            if (i >= k - 1) sb.append(count.size()).append(' ');
        }
        return sb.toString().trim();
    }

    static int[] randomValues(Random random, int n, int bound) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(bound);
        return x;
    }

    static int[] repeat(int value, int n) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    /**
     * count / 4 distinct values in 1..10^9 whose spread hash codes share their low 16 bits in groups:
     * for 0 <= v < 2^31, Integer.hashCode(v) = v, and with v = (y << 16) | (b ^ y) the spread hash
     * (h ^ (h >>> 16)) has low 16 bits b. For count = 2 * 10^5 the 50,000 values use only b = 1..4, so
     * a HashMap with 2^16 buckets puts them all in 4 buckets. Each value appears four times, shuffled.
     */
    static int[] collidingValues(int count) {
        List<Integer> keys = new ArrayList<>();
        for (int b = 1; keys.size() < count / 4; b++) {
            for (int y = 0; y <= (1_000_000_000 >> 16) && keys.size() < count / 4; y++) {
                int v = (y << 16) | ((b ^ y) & 0xffff);
                if (v < 1 || v > 1_000_000_000) continue;
                int h = Integer.hashCode(v);
                if (((h ^ (h >>> 16)) & 0xffff) != b) throw new AssertionError("bad collision key");
                keys.add(v);
            }
        }
        int[] x = new int[count];
        for (int i = 0; i < count; i++) x[i] = keys.get(i % keys.size());
        Random random = new Random(1);
        for (int i = count - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int tmp = x[i];
            x[i] = x[j];
            x[j] = tmp;
        }
        return x;
    }

    /** Null when (k, x) is a valid input, otherwise the reason it is not. */
    static String invalid(int k, int[] x) {
        if (x.length < 1 || x.length > 200_000) return "n must be in 1..2*10^5";
        if (k < 1 || k > x.length) return "k must be in 1..n";
        for (int v : x) {
            if (v < 1 || v > 1_000_000_000) return "value " + v + " outside 1..10^9";
        }
        return null;
    }

    static void expectInvalid(int k, int[] x) {
        if (invalid(k, x) == null) throw new AssertionError("the input guard accepted an invalid input");
    }

    static String input(int k, int[] x) {
        String problem = invalid(k, x);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        StringBuilder sb = new StringBuilder();
        sb.append(x.length).append(' ').append(k).append('\n');
        for (int i = 0; i < x.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(x[i]);
        }
        return sb.append('\n').toString();
    }

    /** Compares token by token, so spaces and newlines at the ends do not matter. */
    static void check(String input, String expected) throws Exception {
        String output = run(input);
        String[] got = output.trim().split("\\s+");
        String[] want = expected.trim().split("\\s+");
        if (!Arrays.equals(got, want)) {
            String shownIn = input.length() > 60 ? input.substring(0, 60) + "..." : input;
            String shownOut = output.length() > 80 ? output.substring(0, 80) + "..." : output;
            String shownWant = expected.length() > 80 ? expected.substring(0, 80) + "..." : expected;
            throw new AssertionError("input " + shownIn + "\nexpected " + shownWant + "\ngot " + shownOut);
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
