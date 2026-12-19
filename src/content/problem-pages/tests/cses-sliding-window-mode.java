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
 * Tests for every "public class Main" on the Sliding Window Mode page (run by `npm run problems:verify`).
 *
 * The page's two slow alternatives (methods `modeByRecounting` and `modeByScanningCounts`, O(n * k))
 * get inputs with n * k up to a few million; every other program also gets the inputs at n = 2 * 10^5.
 * Most random inputs use few distinct values, so that windows often have several tied values and the
 * smallest-value rule is exercised.
 */
class Tests {
    static int cases = 0;
    static final boolean SLOW = declares("modeByRecounting") || declares("modeByScanningCounts");
    /** The official CSES test stored with the site: n = 100, k = 10. */
    static final String OFFICIAL_VALUES = "10 9 6 10 10 3 6 7 6 5 7 4 6 2 7 7 2 9 6 7 7 5 1 6 10 2 8 4 3 6 10 8 10 5 4 9 2 9 10 10 1 2 7 10 1 1 4 4 2 5 4 8 10 6 1 10 6 7 10 4 9 1 9 5 4 10 3 9 9 9 3 1 8 10 8 1 9 8 9 6 9 10 5 5 2 3 1 3 6 2 4 8 9 5 1 9 3 7 6 10";
    static final String OFFICIAL_OUTPUT = "6 6 6 6 6 6 7 7 7 7 7 7 7 7 7 7 2 6 6 7 6 6 6 10 10 4 4 4 9 10 10 10 10 2 10 10 1 1 1 1 1 4 4 4 4 4 4 4 6 10 10 10 10 1 1 4 4 4 9 9 9 9 9 9 9 9 9 9 8 8 8 8 8 9 9 9 9 5 3 3 2 2 2 2 2 1 1 3 9 9 9";

    public static void main(String[] args) throws Exception {
        // Section 1 examples; Example 2 is also every dry-run input on the page.
        check("7 3\n1 2 1 3 2 2 1\n", "1 1 1 2 2");
        check("6 4\n5 3 5 3 9 9\n", "3 3 9");

        // The official CSES test (public/tests/cses/cses-sliding-window-mode.json).
        check("100 10\n" + OFFICIAL_VALUES + "\n", OFFICIAL_OUTPUT);

        // Edge cases from section 3.
        check("1 1\n5\n", "5");                                  // n = 1
        check("4 1\n9 2 9 4\n", "9 2 9 4");                      // k = 1: each value is its own mode
        check("4 4\n8 6 7 5\n", "5");                            // all tied: the smallest value
        check("4 4\n9 9 9 9\n", "9");                            // all equal
        check("4 2\n1000000000 1 1 1000000000\n", "1 1 1");      // ties at the value limits
        check("5 3\n7 2 7 2 2\n", "7 2 2");                      // the winner changes as it slides
        check("6 3\n4 4 1 1 1 4\n", "4 1 1 1");                  // the mode's last copy leaves
        check("6 4\n5 3 5 3 9 9", "3 3 9");                       // no final newline
        check("6 4\n5 3\n5 3\n9 9\n", "3 3 9");                // numbers over several lines

        // Random inputs against an independent reference (a TreeMap of counts per window).
        Random random = new Random(20261219L);
        for (int t = 0; t < 2000; t++) {
            int n = 1 + random.nextInt(60);
            int k = 1 + random.nextInt(n);
            int bound = t % 4 == 0 ? 2 : t % 4 == 1 ? 4 : t % 4 == 2 ? 15 : 1_000_000_000;
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(bound);
            if (t % 8 == 3) {
                for (int i = 0; i < n; i++) x[i] = 1_000_000_000 - random.nextInt(3); // near the top limit
            }
            check(input(k, x), byRecountingPerWindow(x, k));
        }

        // Medium sizes: every program, the slow ones included.
        int[] medium = randomValues(random, 3_000, 30);
        check(input(1_500, medium), byCountBuckets(medium, 1_500));
        check(input(1, medium), byCountBuckets(medium, 1));
        check(input(3_000, medium), byCountBuckets(medium, 3_000));

        if (!SLOW) {
            int max = 200_000;
            // All equal at the value limit, k = n.
            check(input(max, repeat(1_000_000_000, max)), "1000000000");
            // All different: every count is 1, so the mode is the window's minimum.
            int[] increasing = new int[max];
            int[] decreasing = new int[max];
            for (int i = 0; i < max; i++) {
                increasing[i] = i + 1;
                decreasing[i] = 1_000_000_000 - i;
            }
            check(input(100_000, increasing), byCountBuckets(increasing, 100_000));
            check(input(100_000, decreasing), byCountBuckets(decreasing, 100_000));
            check(input(1, increasing), byCountBuckets(increasing, 1));
            // Random values: two values (constant ties), few, many, and k = 2.
            int[] two = randomValues(random, max, 2);
            check(input(100_001, two), byCountBuckets(two, 100_001));
            int[] small = randomValues(random, max, 10);
            check(input(100_000, small), byCountBuckets(small, 100_000));
            int[] wide = randomValues(random, max, 1_000_000_000);
            check(input(100_000, wide), byCountBuckets(wide, 100_000));
            check(input(2, wide), byCountBuckets(wide, 2));
            int[] thousand = randomValues(random, max, 1_000);
            check(input(1_000, thousand), byCountBuckets(thousand, 1_000));
            // Many values tied at a large count: blocks of equal values.
            int[] blocks = new int[max];
            for (int i = 0; i < max; i++) blocks[i] = 1_000_000_000 - (i / 500) % 300;
            check(input(150_000, blocks), byCountBuckets(blocks, 150_000));
            // Values built to share a few buckets of the HashMap of counts (section 4, Approach 1).
            int[] colliding = collidingValues(max);
            check(input(50_000, colliding), byCountBuckets(colliding, 50_000));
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

    /** Independent reference for small inputs: counts every window from zero in a TreeMap. */
    static String byRecountingPerWindow(int[] x, int k) {
        StringBuilder sb = new StringBuilder();
        for (int s = 0; s + k <= x.length; s++) {
            TreeMap<Integer, Integer> count = new TreeMap<>();
            for (int i = s; i < s + k; i++) count.merge(x[i], 1, Integer::sum);
            int best = 0;
            int value = -1;
            for (var e : count.entrySet()) {          // increasing values: keep the first maximum
                if (e.getValue() > best) {
                    best = e.getValue();
                    value = e.getKey();
                }
            }
            sb.append(value).append(' ');
        }
        return sb.toString().trim();
    }

    /**
     * Independent reference for large inputs: counts in a TreeMap, and for every count c the set of
     * values that have it (TreeMap of TreeSets). The mode is the smallest value of the largest count.
     */
    static String byCountBuckets(int[] x, int k) {
        TreeMap<Integer, Integer> count = new TreeMap<>();
        TreeMap<Integer, TreeSet<Integer>> withCount = new TreeMap<>();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < x.length; i++) {
            move(count, withCount, x[i], +1);
            if (i >= k) move(count, withCount, x[i - k], -1);
            if (i >= k - 1) sb.append(withCount.lastEntry().getValue().first()).append(' ');
        }
        return sb.toString().trim();
    }

    static void move(TreeMap<Integer, Integer> count, TreeMap<Integer, TreeSet<Integer>> withCount, int v, int d) {
        int before = count.getOrDefault(v, 0);
        int after = before + d;
        if (before > 0) {
            TreeSet<Integer> set = withCount.get(before);
            set.remove(v);
            if (set.isEmpty()) withCount.remove(before);
        }
        if (after > 0) {
            count.put(v, after);
            withCount.computeIfAbsent(after, c -> new TreeSet<>()).add(v);
        } else {
            count.remove(v);
        }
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
