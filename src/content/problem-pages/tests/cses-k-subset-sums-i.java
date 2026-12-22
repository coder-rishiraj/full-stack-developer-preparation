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
 * Tests for every "public class Main" on the K Subset Sums I page (run by `npm run problems:verify`).
 * Small inputs are compared with a bitmask brute force, large ones with inputs whose answer has a
 * known form, or with a table method on the 1,500 smallest absolute values (checked to be enough).
 * Slow rungs get smaller inputs: all subsets (method "allSums") stops at n = 18, the table (method
 * "withElement") at n * k = 40 million, and the heap that adds every later step (method
 * "addEveryLaterStep") at n * k = 2 million, because it stores up to that many entries.
 */
class Tests {
    static int cases = 0;
    static int maxN = 200_000;
    static long maxProduct = Long.MAX_VALUE;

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

    static void check(int[] x, long[] expected) throws Exception {
        int n = x.length, k = expected.length;
        if (n < 1 || n > 200_000 || k < 1 || k > 200_000 || n < 18 && k > 1 << n) {
            throw new IllegalStateException("bad test case: n = " + n + ", k = " + k);
        }
        for (int v : x) {
            if (Math.abs((long) v) > 1_000_000_000L) throw new IllegalStateException("bad test case: value " + v);
        }
        if (n > maxN || (long) n * k > maxProduct) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(k).append('\n');
        for (int v : x) in.append(v).append(' ');
        String shown = n <= 12 ? Arrays.toString(x) + ", k = " + k : "n = " + n + ", k = " + k;
        compare(run(in.append('\n').toString()), expected, shown);
    }

    /** Independent brute force: the sum of every bitmask, sorted. */
    static long[] brute(int[] x, int k) {
        long[] all = new long[1 << x.length];
        for (int set = 0; set < all.length; set++) {
            for (int i = 0; i < x.length; i++) if ((set >> i & 1) == 1) all[set] += x[i];
        }
        Arrays.sort(all);
        return Arrays.copyOf(all, k);
    }

    /** Independent reference for large n: a capped table over the 1,500 smallest absolute values. */
    static long[] table(int[] x, int k) {
        long base = 0;
        long[] steps = new long[x.length];
        for (int i = 0; i < x.length; i++) {
            if (x[i] < 0) base += x[i];
            steps[i] = Math.abs((long) x[i]);
        }
        Arrays.sort(steps);
        int used = Math.min(1_500, x.length);
        long[] sums = {base};
        for (int i = 0; i < used; i++) {
            if (sums.length == k && base + steps[i] >= sums[k - 1]) return sums;   // no later step can help
            long[] both = Arrays.copyOf(sums, 2 * sums.length);
            for (int j = 0; j < sums.length; j++) both[sums.length + j] = sums[j] + steps[i];
            Arrays.sort(both);
            sums = Arrays.copyOf(both, Math.min(k, both.length));
        }
        if (used < x.length) throw new IllegalStateException("the reference needs more than 1,500 steps");
        return sums;
    }

    static long[] of(long... values) {
        return values;
    }

    static void rejects(int[] x, long[] expected) throws Exception {
        try {
            check(x, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    public static void main(String[] args) throws Exception {
        if (has("allSums")) maxN = 18;
        if (has("withElement")) maxProduct = 40_000_000;
        if (has("addEveryLaterStep")) maxProduct = 2_000_000;
        rejects(new int[0], of(0));
        rejects(new int[] {1, 2}, new long[5]);
        rejects(new int[] {1_000_000_001}, of(0));
        rejects(new int[] {1}, new long[0]);

        // The examples and every input traced on the page
        check(new int[] {1, 6, 3, -3}, of(-3, -2, 0, 0, 1, 1, 3, 3, 4));
        check(new int[] {1, 3, 6}, of(0, 1, 3, 4, 6, 7, 9, 10));
        check(new int[] {-5}, of(-5, 0));
        check(new int[] {5}, of(0));
        check(new int[] {5}, of(0, 5));
        check(new int[] {0, 0}, of(0, 0, 0, 0));
        check(new int[] {-1, -2}, of(-3, -2, -1, 0));
        check(new int[] {2, 2, 2}, of(0, 2, 2, 2, 4));
        check(new int[] {1_000_000_000, 1_000_000_000, 1_000_000_000},
                of(0, 1_000_000_000L, 1_000_000_000L, 1_000_000_000L, 2_000_000_000L, 2_000_000_000L, 2_000_000_000L, 3_000_000_000L));
        check(new int[] {-1_000_000_000, -1_000_000_000, -1_000_000_000}, of(-3_000_000_000L, -2_000_000_000L));

        Random random = new Random(11);
        for (int t = 0; t < 3_000; t++) {
            int n = 1 + random.nextInt(t % 10 == 0 ? 11 : 7);
            int range = t % 7 == 0 ? 1_000_000_000 : 1 + random.nextInt(9);
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = random.nextInt(2 * range + 1) - range;
            check(x, brute(x, t % 3 == 0 ? 1 << n : 1 + random.nextInt(1 << n)));
        }

        // Every sum exactly once: powers of two give 0, 1, 2, ...
        int[] powers = new int[18];
        for (int i = 0; i < 18; i++) powers[i] = 1 << 17 - i;
        long[] counting = new long[200_000];
        for (int i = 0; i < counting.length; i++) counting[i] = i;
        check(powers, counting);

        // Medium sizes for the middle rungs
        int[] mixed = new int[1_000];
        for (int i = 0; i < mixed.length; i++) mixed[i] = random.nextInt(2_000_000_001) - 1_000_000_000;
        check(mixed, table(mixed, 2_000));

        // Largest n and k
        int n = 200_000;
        int[] ones = new int[n], lowest = new int[n], spread = new int[n];
        long[] onesOut = new long[n], lowestOut = new long[n];
        for (int i = 0; i < n; i++) {
            ones[i] = 1;
            lowest[i] = -1_000_000_000;
            spread[i] = random.nextInt(2_000_000_001) - 1_000_000_000;
            onesOut[i] = i == 0 ? 0 : 1;
            lowestOut[i] = -200_000_000_000_000L + (i == 0 ? 0 : 1_000_000_000);
        }
        check(ones, onesOut);
        check(ones, of(0));
        check(lowest, lowestOut);
        check(new int[n], new long[n]);
        if (maxN == n && maxProduct == Long.MAX_VALUE) check(spread, table(spread, n));
        System.out.println("PASS " + cases + " cases");
    }
}
