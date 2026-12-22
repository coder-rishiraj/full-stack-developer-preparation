import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Stick Divisions page (run by `npm run problems:verify`).
 * Expected costs come from the page, from a search over every order of merging (n up to 7), from a
 * plain "scan for the two smallest" loop (n up to 2,000) and, for n equal sticks, from a formula.
 * Slow rungs get smaller inputs: the search over all splits (method "cheapest") takes 3^n steps and
 * stops at n = 12; the sorted list (method "insert") takes n^2 / 3 moves on equal sticks and stops
 * at n = 20,000. The other programs run up to n = 200,000.
 */
class Tests {
    static int cases = 0;
    static int limit;        // largest n this program gets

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

    static void check(int[] d, long expected) throws Exception {
        long x = 0;
        for (int v : d) {
            if (v < 1) throw new IllegalStateException("bad test case: a stick of length " + v);
            x += v;
        }
        if (d.length < 1 || d.length > 200_000 || x > 1_000_000_000L) {
            throw new IllegalStateException("bad test case: n = " + d.length + ", x = " + x);
        }
        if (d.length > limit) return;
        StringBuilder in = new StringBuilder().append(x).append(' ').append(d.length).append('\n');
        for (int v : d) in.append(v).append(' ');
        String got = run(in.append('\n').toString()).trim();
        if (!got.equals(Long.toString(expected))) {
            String shown = d.length <= 20 ? Arrays.toString(d) : d.length + " sticks";
            throw new AssertionError(shown + ": expected " + expected + ", got " + got);
        }
        cases++;
    }

    /** Independent brute force: every order of merging two sticks. */
    static long allOrders(long[] sticks) {
        if (sticks.length == 1) return 0;
        long best = Long.MAX_VALUE;
        for (int i = 0; i < sticks.length; i++) {
            for (int j = i + 1; j < sticks.length; j++) {
                long[] next = new long[sticks.length - 1];
                int at = 0;
                for (int t = 0; t < sticks.length; t++) {
                    if (t != i && t != j) next[at++] = sticks[t];
                }
                next[at] = sticks[i] + sticks[j];
                best = Math.min(best, next[at] + allOrders(next));
            }
        }
        return best;
    }

    /** Independent reference for medium n: find the two smallest by scanning, O(n^2). */
    static long scanning(int[] d) {
        long[] a = Arrays.stream(d).asLongStream().toArray();
        long cost = 0;
        for (int size = a.length; size > 1; size--) {
            for (int slot = 0; slot < 2; slot++) {
                int min = slot;
                for (int i = slot + 1; i < size; i++) if (a[i] < a[min]) min = i;
                long t = a[slot];
                a[slot] = a[min];
                a[min] = t;
            }
            a[0] += a[1];
            cost += a[0];
            a[1] = a[size - 1];
        }
        return cost;
    }

    /** n equal sticks: every depth is floor(log2 n) or one more. */
    static long equalSticks(int n, int length) {
        int floor = 31 - Integer.numberOfLeadingZeros(n);
        return length * ((long) n * floor + 2L * (n - (1 << floor)));
    }

    static int[] equal(int n, int length) {
        int[] d = new int[n];
        Arrays.fill(d, length);
        return d;
    }

    static void rejects(int... d) throws Exception {
        try {
            check(d, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    public static void main(String[] args) throws Exception {
        limit = has("cheapest") ? 12 : has("insert") ? 20_000 : 200_000;
        rejects();
        rejects(3, 0);
        rejects(1_000_000_000, 1);
        rejects(new int[200_001]);

        // The examples, the official tests stored with the site and the inputs traced on the page
        check(new int[] {2, 3, 3}, 13);
        check(new int[] {4, 1, 5, 2, 3}, 33);
        check(equal(10, 1), 34);
        check(new int[] {1, 2, 3, 4}, 19);
        check(new int[] {1, 1, 4, 4}, 18);
        check(new int[] {1, 1, 1, 1}, 8);
        check(new int[] {1, 2, 4, 8}, 25);
        // Edge cases: nothing to cut, one cut, above the int range
        check(new int[] {7}, 0);
        check(new int[] {1}, 0);
        check(new int[] {1_000_000_000}, 0);
        check(new int[] {4, 9}, 13);
        check(new int[] {999_999_999, 1}, 1_000_000_000L);
        check(equal(5, 200_000_000), 2_400_000_000L);

        Random random = new Random(7);
        for (int t = 0; t < 400; t++) {
            int[] d = new int[1 + random.nextInt(t < 40 ? 7 : 6)];
            int max = 1 + random.nextInt(12);
            for (int i = 0; i < d.length; i++) d[i] = 1 + random.nextInt(max);
            long brute = allOrders(Arrays.stream(d).asLongStream().toArray());
            if (brute != scanning(d)) throw new IllegalStateException("the two references disagree");
            check(d, brute);
        }
        for (int t = 0; t < 40; t++) {
            int[] d = new int[1 + random.nextInt(t < 20 ? 12 : 2_000)];
            for (int i = 0; i < d.length; i++) d[i] = 1 + random.nextInt(t % 2 == 0 ? 500_000 : 5);
            if (d.length <= limit) check(d, scanning(d));
        }

        // Large: equal sticks (the worst case for the sorted list), and a very uneven set
        for (int n : new int[] {1024, 20_000, 131_072, 199_999, 200_000}) {
            check(equal(n, 1), equalSticks(n, 1));
            check(equal(n, 1_000_000_000 / n), equalSticks(n, 1_000_000_000 / n));
        }
        int[] doubling = new int[29];
        long sum = 0, cost = 0;
        for (int i = 0; i < 29; i++) {
            doubling[i] = 1 << i;
            sum += doubling[i];
            if (i > 0) cost += sum;
        }
        check(doubling, cost);
        int[] oneBig = equal(200_000, 1);
        oneBig[77] = 999_800_001;
        check(oneBig, equalSticks(199_999, 1) + 1_000_000_000L);
        System.out.println("PASS " + cases + " cases");
    }
}
