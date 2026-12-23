import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Increasing Subsequence II page (run by `npm run problems:verify`).
 * Expected answers: every subset of positions for up to 12 numbers, a segment tree over the sorted values for
 * more, and formulas for special large arrays (all rising: 2^n - 1; every value twice: 3^(n/2) - 1).
 * Slow rungs: the plain recursion (method "endingAt") gets at most 18 numbers, the table with all pairs (method
 * "waysBefore") at most 3,000.
 */
class Tests {
    static final int MOD = 1_000_000_007;
    static int cases = 0;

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
        return String.join(" ", buf.toString("US-ASCII").trim().split("\\s+"));
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static String cut(String s) {
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    static String text(String first, int[] x) {
        StringBuilder sb = new StringBuilder(first).append('\n');
        for (int v : x) sb.append(v).append(' ');
        return sb.append('\n').toString();
    }

    static void compare(String input, long want) throws Exception {
        String got = run(input);
        if (!got.equals(Long.toString(want))) {
            throw new AssertionError(cut(input) + "got " + cut(got) + ", expected " + want);
        }
        cases++;
    }

    interface ThrowingCheck {
        void run() throws Exception;
    }

    static void refuse(ThrowingCheck c) throws Exception {
        try {
            c.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void validate(int... x) {
        if (x.length < 1 || x.length > 200_000) throw new IllegalStateException("bad n: " + x.length);
        for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
    }

    static long brute(int[] x) {
        long count = 0;
        for (int set = 1; set < 1 << x.length; set++) {
            int last = 0;
            boolean rising = true;
            for (int i = 0; i < x.length; i++) {
                if ((set >> i & 1) == 0) continue;
                rising &= x[i] > last;
                last = x[i];
            }
            if (rising) count++;
        }
        return count;
    }

    static long withSegmentTree(int[] x) {
        int[] values = Arrays.stream(x).sorted().distinct().toArray();
        int size = 1;
        while (size < values.length) size *= 2;
        long[] sum = new long[2 * size];
        for (int v : x) {
            int leaf = size + Arrays.binarySearch(values, v);
            long ways = 1;
            for (int c = leaf; c > 1; c /= 2) if (c % 2 == 1) ways += sum[c - 1];
            ways %= MOD;
            for (int c = leaf; c >= 1; c /= 2) sum[c] = (sum[c] + ways) % MOD;
        }
        return sum[1];
    }

    static long power(long base, int times) {
        long result = 1;
        for (int i = 0; i < times; i++) result = result * base % MOD;
        return result;
    }

    static void check(long want, int... x) throws Exception {
        validate(x);
        if (withSegmentTree(x) != want) throw new IllegalStateException("bad expected value " + want);
        if (x.length <= 12 && brute(x) != want) throw new IllegalStateException("the references differ");
        if (has("endingAt") && x.length > 18) return;
        if (has("waysBefore") && x.length > 3_000) return;
        compare(text("" + x.length, x), want);
    }

    static int[] rising(int n, int copies) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = i / copies + 1;
        return x;
    }

    public static void main(String[] args) throws Exception {
        refuse(() -> check(0));
        refuse(() -> check(1, 0));
        refuse(() -> check(1, 1_000_000_001));
        refuse(() -> check(1, new int[200_001]));
        refuse(() -> check(4, 1, 2));

        // Examples, dry runs, edge cases and traces on the page
        check(5, 2, 1, 3);
        check(13, 3, 1, 2, 2, 4);
        check(1, 5);
        check(3, 4, 4, 4);
        check(3, 3, 2, 1);
        check(7, 1, 2, 3);
        check(4, 1_000_000_000, 1, 1_000_000_000);
        for (int n : new int[] {29, 30, 31, 48, 3000}) check((power(2, n) + MOD - 1) % MOD, rising(n, 1));

        Random random = new Random(1748);
        for (int t = 0; t < 1500; t++) {
            int[] x = new int[1 + random.nextInt(12)];
            int max = t % 3 == 0 ? 3 : t % 3 == 1 ? 12 : 1_000_000_000;
            for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(max);
            check(brute(x), x);
        }
        for (int t = 0; t < 30; t++) {
            int[] x = new int[1000 + random.nextInt(1000)];
            for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(t % 2 == 0 ? 50 : 1_000_000_000);
            check(withSegmentTree(x), x);
        }
        int n = 200_000;
        int[] down = new int[n], same = new int[n], wild = new int[n];
        for (int i = 0; i < n; i++) {
            down[i] = 1_000_000_000 - i;
            same[i] = 1_000_000_000;
            wild[i] = 1 + random.nextInt(1_000_000_000);
        }
        check(n, down);
        check(n, same);
        check((power(2, n) + MOD - 1) % MOD, rising(n, 1));
        check((power(3, n / 2) + MOD - 1) % MOD, rising(n, 2));
        check((power(1001, n / 1000) + MOD - 1) % MOD, rising(n, 1000));
        check(withSegmentTree(wild), wild);
        System.out.println("PASS " + cases + " cases");
    }
}
