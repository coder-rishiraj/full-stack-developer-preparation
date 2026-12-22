import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Sliding Window Median page (run by `npm run problems:verify`).
 *
 * Expected answers come from the statement's example, the official CSES tests, and an independent
 * reference (see `reference`): counting for small inputs, buckets over sorted places for large ones.
 *
 * Slow rungs, recognised by a helper method they declare:
 *  - `medianBySorting` (sort every window, O(n*k*log k)) needs minutes at n = 2*10^5 with k = 10^5. It gets
 *    n = 4,000 instead, and the full n only with k = 1 and k = n, where it is fast.
 *  - `replace` (one sorted array, O(n*k)) needs about a second for each input with n = 2*10^5 and k = 10^5.
 *    It gets one such input, and n = 40,000 for the other shapes.
 */
class Tests {
    static int cases = 0;
    static final boolean SORTS = declares("medianBySorting");
    static final boolean SHIFTS = declares("replace");
    static final int MAX_N = 200_000;
    static final int MAX_V = 1_000_000_000;

    public static void main(String[] args) throws Exception {
        // The CSES example, the page's second example, and the inputs traced or quoted on the page.
        expect(3, new int[] {2, 4, 3, 5, 8, 1, 2, 1}, 3, 4, 5, 5, 2, 1);
        expect(4, new int[] {1, 9, 5, 3, 5}, 3, 5);
        expect(1, new int[] {7, 3, 9}, 7, 3, 9);                    // k = 1
        expect(4, new int[] {4, 1, 3, 2}, 2);                       // k = n, even
        expect(3, new int[] {6, 6, 6, 6, 6}, 6, 6, 6);              // all equal
        expect(3, new int[] {5, 5, 1, 5, 1, 1}, 5, 5, 1, 1);        // equal values in both halves
        expect(2, new int[] {1_000_000_000, 1, 1_000_000_000}, 1, 1);
        expect(1, new int[] {42}, 42);

        // The official CSES tests stored with the site (public/tests/cses/cses-sliding-window-median.json).
        expect(5, new int[] {1, 1, 1, 1, 1, 1, 1, 1, 1, 1}, 1, 1, 1, 1, 1, 1);
        expect(9, new int[] {1, 1, 1, 1, 1, 1, 1, 1, 1, 1}, 1, 1);
        expect(10, new int[] {1, 1, 1, 1, 1, 1, 1, 1, 1, 1}, 1);
        expect(9, new int[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10}, 5, 6);
        expect(10, new int[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10}, 5);
        expect(5, new int[] {9, 3, 4, 6, 8, 7, 6, 7, 7, 9}, 6, 6, 6, 7, 7, 7);
        expect(9, new int[] {8, 10, 6, 1, 5, 10, 1, 3, 4, 2}, 5, 4);
        expect(10, new int[] {8, 3, 2, 3, 5, 7, 6, 3, 2, 7}, 3);
        expect(3, new int[] {2, 4, 3, 5, 8, 1, 2, 1}, 3, 4, 5, 5, 2, 1);
        expect(3, new int[] {8, 4, 2, 4, 1, 6}, 4, 4, 2, 4);
        expect(3, new int[] {6, 6, 6, 5, 6, 6, 6}, 6, 6, 6, 6, 6);
        expect(6, new int[] {5, 2, 2, 3, 4, 1, 1}, 2, 2);

        // Random small inputs against the definition; small value ranges give many ties.
        Random random = new Random(1076);
        int[] ranges = {2, 5, 30, MAX_V};
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(24);
            check(1 + random.nextInt(n), random(random, n, ranges[t % 4]));
        }
        // The two references must agree with each other, too.
        for (int t = 0; t < 50; t++) {
            int[] a = random(random, 61 + random.nextInt(60), ranges[t % 4]);
            int k = 1 + random.nextInt(a.length);
            long[] fast = reference(k, a);
            for (int s = 0; s + k <= a.length; s++) {
                if (fast[s] != byDefinition(a, s, k)) throw new AssertionError("the references disagree");
            }
            check(k, a, fast);
        }

        // Every k around a small n, on ordered and block inputs.
        for (int k = 1; k <= 17; k++) {
            check(k, increasing(17));
            check(k, decreasing(17));
            check(k, blocks(17, 3));
        }

        // The largest n. k = 1 and k = n are fast for every program.
        check(1, random(random, MAX_N, MAX_V));
        check(MAX_N, random(random, MAX_N, MAX_V));
        int n = SORTS ? 4_000 : SHIFTS ? 40_000 : MAX_N;
        check(n / 2, random(random, n, MAX_V));
        check(n / 2 + 1, random(random, n, 3));
        check(n / 2, increasing(n));
        check(n / 2, decreasing(n));
        check(n / 2, equal(n, MAX_V));
        check(n / 2, blocks(n, n / 4));
        check(SORTS ? 100 : 1_000, random(random, n, MAX_V));
        if (SHIFTS) check(MAX_N / 2, random(random, MAX_N, MAX_V));

        // The test inputs themselves must be valid.
        expectInvalid(1);
        expectInvalid(0, 1, 2);
        expectInvalid(3, 1, 2);
        expectInvalid(1, 0);
        expectInvalid(1, 5, -3);
        expectInvalid(1, MAX_V + 1);
        expectInvalid(1, equal(MAX_N + 1, 1));

        System.out.println("PASS " + cases + " cases");
    }

    /**
     * The lower median of every window.
     * Small inputs: count for each candidate how many elements are smaller and how many are equal.
     * Large inputs: every element gets its place in the sorted order of the whole array, and the
     * places are grouped into buckets of 512 with a count each. A query walks over the buckets.
     */
    static long[] reference(int k, int[] a) {
        int n = a.length;
        long[] answer = new long[n - k + 1];
        if (n <= 60) {
            for (int s = 0; s + k <= n; s++) answer[s] = byDefinition(a, s, k);
            return answer;
        }
        long[] keys = new long[n];
        for (int i = 0; i < n; i++) keys[i] = ((long) a[i] << 20) | i;
        Arrays.sort(keys);
        int[] place = new int[n];
        for (int p = 0; p < n; p++) place[(int) (keys[p] & ((1 << 20) - 1))] = p;
        boolean[] inWindow = new boolean[n];
        int[] bucketCount = new int[n / 512 + 1];
        for (int i = 0; i < n; i++) {
            inWindow[place[i]] = true;
            bucketCount[place[i] / 512]++;
            if (i >= k) {
                inWindow[place[i - k]] = false;
                bucketCount[place[i - k] / 512]--;
            }
            if (i < k - 1) continue;
            int left = (k + 1) / 2;                          // the median is element number `left`
            int b = 0;
            while (bucketCount[b] < left) left -= bucketCount[b++];
            int p = b * 512 - 1;
            while (left > 0) {
                if (inWindow[++p]) left--;
            }
            answer[i - k + 1] = keys[p] >> 20;
        }
        return answer;
    }

    static long byDefinition(int[] a, int s, int k) {
        for (int c = s; c < s + k; c++) {
            int smaller = 0, equal = 0;
            for (int i = s; i < s + k; i++) {
                if (a[i] < a[c]) smaller++;
                if (a[i] == a[c]) equal++;
            }
            if (smaller < (k + 1) / 2 && smaller + equal >= (k + 1) / 2) return a[c];
        }
        throw new AssertionError("no median");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    /** Null when the input is within the statement's limits, otherwise the reason. */
    static String invalid(int k, int[] a) {
        if (a.length < 1 || a.length > MAX_N) return "n must be in 1..2*10^5";
        if (k < 1 || k > a.length) return "k must be in 1..n";
        for (int v : a) {
            if (v < 1 || v > MAX_V) return "values must be in 1..10^9";
        }
        return null;
    }

    static void expectInvalid(int k, int... a) {
        if (invalid(k, a) == null) throw new AssertionError("the input guard accepted an invalid input");
    }

    static int[] random(Random random, int n, int maxValue) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = 1 + random.nextInt(maxValue);
        return a;
    }

    static int[] increasing(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = i + 1;
        return a;
    }

    static int[] decreasing(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = n - i;
        return a;
    }

    static int[] equal(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    /** Blocks of 1s and blocks of 10^9s: the window is full of ties, and the median jumps. */
    static int[] blocks(int n, int length) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = i / length % 2 == 0 ? 1 : MAX_V;
        return a;
    }

    static void check(int k, int[] a, long[] expected) throws Exception {
        String problem = invalid(k, a);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        StringBuilder input = new StringBuilder().append(a.length).append(' ').append(k).append('\n');
        for (int v : a) input.append(v).append(' ');
        input.setCharAt(input.length() - 1, '\n');
        StringTokenizer output = new StringTokenizer(run(input.toString()));
        String shown = a.length <= 50 ? input.toString().replace('\n', ' ') : "n = " + a.length + ", k = " + k;
        if (output.countTokens() != expected.length) {
            throw new AssertionError(shown + ": expected " + expected.length + " values, got " + output.countTokens());
        }
        for (int s = 0; s < expected.length; s++) {
            String token = output.nextToken();
            if (!token.equals(Long.toString(expected[s]))) {
                throw new AssertionError(shown + ": window " + s + ": expected " + expected[s] + ", got " + token);
            }
        }
        cases++;
    }

    static void expect(int k, int[] a, long... expected) throws Exception {
        if (!Arrays.equals(reference(k, a), expected)) throw new AssertionError("the reference disagrees with the page");
        check(k, a, expected);
    }

    static void check(int k, int... a) throws Exception {
        check(k, a, reference(k, a));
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
