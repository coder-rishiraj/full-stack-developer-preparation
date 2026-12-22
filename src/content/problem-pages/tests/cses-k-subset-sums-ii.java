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
 * Tests for every "public class Main" on the K Subset Sums II page (run by `npm run problems:verify`).
 * Small inputs are compared with a bitmask brute force. Large ones have answers known another way:
 * for the values 0, 1, 2, ... the sum "smallest + d" appears once for every partition of d.
 * Slow rungs get smaller inputs: all subsets (method "choose") stops at n = 20, the table (method
 * "mergeSmallest") at n * m * k = 40 million, and the heap that stores whole subsets (method
 * "addAllShifts") at k * m = 300,000, because it stores that many positions and more.
 */
class Tests {
    static int cases = 0;
    static boolean all, table, whole;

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

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    /** Compares token by token. */
    static void compare(String got, long[] expected, String shown) {
        StringTokenizer st = new StringTokenizer(got);
        if (st.countTokens() != expected.length) {
            throw new AssertionError(shown + ": expected " + expected.length + " numbers");
        }
        for (int i = 0; i < expected.length; i++) {
            long value = Long.parseLong(st.nextToken());
            if (value != expected[i]) {
                throw new AssertionError(shown + ": number " + (i + 1) + " should be " + expected[i] + ", got " + value);
            }
        }
        cases++;
    }

    static void check(int[] x, int m, long[] expected) throws Exception {
        int n = x.length, k = expected.length;
        if (m < 1 || m >= n || n > 200_000 || k < 1 || k > 200_000 || k > subsets(n, m)) {
            throw new IllegalStateException("bad test case: n = " + n + ", m = " + m + ", k = " + k);
        }
        for (int v : x) {
            if (Math.abs((long) v) > 1_000_000_000L) throw new IllegalStateException("bad test case: value " + v);
        }
        if (all && n > 20 || table && (long) n * m * k > 40_000_000 || whole && (long) m * k > 300_000) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append(' ').append(k).append('\n');
        for (int v : x) in.append(v).append(' ');
        String shown = (n <= 12 ? Arrays.toString(x) : "n = " + n) + ", m = " + m + ", k = " + k;
        compare(run(in.append('\n').toString()), expected, shown);
    }

    /** C(n, m), cut off once it passes the largest k. */
    static long subsets(int n, int m) {
        long c = 1;
        for (int i = 1; i <= Math.min(m, n - m); i++) {
            c = c * (n - i + 1) / i;
            if (c > 200_000) return c;
        }
        return c;
    }

    /** Independent brute force: the sum of every bitmask with m bits, sorted. */
    static long[] brute(int[] x, int m) {
        long[] sums = new long[1 << x.length];
        int size = 0;
        for (int set = 0; set < 1 << x.length; set++) {
            if (Integer.bitCount(set) != m) continue;
            long sum = 0;
            for (int i = 0; i < x.length; i++) if ((set >> i & 1) == 1) sum += x[i];
            sums[size++] = sum;
        }
        sums = Arrays.copyOf(sums, size);
        Arrays.sort(sums);
        return sums;
    }

    /** First k sums for 0, 1, ..., n - 1 when m and n - m are at least 100: base + d, once per partition of d. */
    static long[] byPartitions(long base, int k) {
        long[] ways = new long[101];
        ways[0] = 1;
        for (int part = 1; part <= 100; part++) {
            for (int d = part; d <= 100; d++) ways[d] += ways[d - part];
        }
        long[] out = new long[k];
        int at = 0;
        for (int d = 0; at < k; d++) {
            for (long w = 0; w < ways[d] && at < k; w++) out[at++] = base + d;
        }
        return out;
    }

    static long[] same(long value, int k) {
        long[] out = new long[k];
        Arrays.fill(out, value);
        return out;
    }

    static long[] of(long... values) {
        return values;
    }

    static void rejects(int[] x, int m, long[] expected) throws Exception {
        try {
            check(x, m, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    public static void main(String[] args) throws Exception {
        all = has("choose");
        table = has("mergeSmallest");
        whole = has("addAllShifts");
        rejects(new int[] {1, 2}, 2, of(3));             // m = n is not allowed by the statement
        rejects(new int[] {1, 2}, 0, of(0));
        rejects(new int[] {1, 2, 3}, 2, new long[4]);    // only 3 subsets
        rejects(new int[] {1, -1_000_000_001}, 1, of(1));

        // The examples and every input traced on the page
        check(new int[] {-3, 1, 5, 2, 0}, 3, of(-2, -1, 0, 2, 3, 3, 4, 6, 7));
        check(new int[] {-3, 1, 5, 2, 0}, 3, of(-2, -1, 0, 2, 3, 3, 4, 6, 7, 8));
        check(new int[] {4, 1, 3}, 2, of(4, 5, 7));
        check(new int[] {9, -4, 7}, 1, of(-4, 7, 9));
        check(new int[] {1, 2, 4, 8}, 3, of(7, 11, 13, 14));
        check(new int[] {5, 5, 5, 5}, 2, same(10, 6));
        check(new int[] {-1, -2, -3}, 2, of(-5, -4, -3));
        check(new int[] {3, 8}, 1, of(3));
        check(new int[] {1_000_000_000, 1_000_000_000, 1_000_000_000, 1_000_000_000}, 3, same(3_000_000_000L, 4));
        check(new int[] {-1_000_000_000, 1_000_000_000}, 1, of(-1_000_000_000, 1_000_000_000));

        Random random = new Random(13);
        for (int t = 0; t < 3_000; t++) {
            int n = 2 + random.nextInt(t % 10 == 0 ? 10 : 6);
            int m = 1 + random.nextInt(n - 1);
            int range = t % 7 == 0 ? 1_000_000_000 : 1 + random.nextInt(9);
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = random.nextInt(2 * range + 1) - range;
            long[] sums = brute(x, m);
            check(x, m, t % 3 == 0 ? sums : Arrays.copyOf(sums, 1 + random.nextInt(sums.length)));
        }
        int[] x = new int[18];
        for (int i = 0; i < x.length; i++) x[i] = random.nextInt(2_000_000_001) - 1_000_000_000;
        check(x, 9, Arrays.copyOf(brute(x, 9), 10_000));

        // 0, 1, 2, ... in decreasing order: medium, then the largest n and k
        for (int n : new int[] {200, 200_000}) {
            int m = n / 2;
            int[] line = new int[n];
            for (int i = 0; i < n; i++) line[i] = n - 1 - i;
            long base = (long) m * (m - 1) / 2;
            check(line, m, byPartitions(base, n == 200 ? 1_000 : 200_000));
        }
        int n = 200_000;
        int[] line = new int[n], high = new int[n], low = new int[n];
        long[] first = new long[n], withoutOne = new long[n];
        for (int i = 0; i < n; i++) {
            line[i] = i;
            high[i] = 1_000_000_000;
            low[i] = -1_000_000_000;
            first[i] = i;
            withoutOne[i] = (long) n * (n - 1) / 2 - (n - 1) + i;
        }
        check(line, 1, first);                           // m = 1: the values themselves
        check(line, n - 1, withoutOne);                  // m = n - 1: everything except one value
        check(line, 1, of(0));
        check(high, n - 1, same(199_999_000_000_000L, n));
        check(low, n - 1, same(-199_999_000_000_000L, n));
        check(low, n / 2, same(-100_000_000_000_000L, n));
        System.out.println("PASS " + cases + " cases");
    }
}
