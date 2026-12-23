import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Maximum Subarray Sum page (run by `npm run problems:verify`).
 * The expected answer comes from a table of all sums, built by length (sum of a piece = the piece without its
 * last value, plus this value), and from formulas for the large arrays.
 * Slow rungs: adding up every piece again (method "addUp") gets at most 300 values, one running sum per start
 * (method "growFromEachStart") at most 20,000. The two loops of these rungs do not depend on the values.
 */
class Tests {
    static int cases = 0;
    static int largest = 200_000;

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

    static void validate(long[] x) {
        if (x.length < 1 || x.length > 200_000) throw new IllegalStateException("bad n: " + x.length);
        for (long v : x) if (v < -1_000_000_000L || v > 1_000_000_000L) throw new IllegalStateException("bad value: " + v);
    }

    static long brute(long[] x) {
        long[] sum = new long[x.length];                    // sum[i]: the piece of the current length that starts at i
        long best = Long.MIN_VALUE;
        for (int length = 1; length <= x.length; length++) {
            for (int i = 0; i + length <= x.length; i++) {
                sum[i] += x[i + length - 1];
                best = Math.max(best, sum[i]);
            }
        }
        return best;
    }

    static void small(long... x) throws Exception {
        validate(x);
        check(x, brute(x));
    }

    static void example(long want, long... x) throws Exception {
        validate(x);
        if (brute(x) != want) throw new IllegalStateException("wrong expected value for " + Arrays.toString(x));
        check(x, want);
    }

    static void check(long[] x, long want) throws Exception {
        validate(x);
        if (x.length > largest) return;
        StringBuilder sb = new StringBuilder().append(x.length).append('\n');
        for (int i = 0; i < x.length; i++) sb.append(i == 0 ? "" : " ").append(x[i]);
        String got = run(sb.append('\n').toString()).trim();
        if (!got.equals("" + want)) {
            String shown = x.length <= 20 ? Arrays.toString(x) : x.length + " values";
            throw new AssertionError(shown + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void refuse(long... x) throws Exception {
        try {
            small(x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static long[] fill(int n, long value) {
        long[] x = new long[n];
        Arrays.fill(x, value);
        return x;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("addUp")) largest = 300;
            if (m.getName().equals("growFromEachStart")) largest = 20_000;
        }
        refuse();
        refuse(1, 1_000_000_001L);
        refuse(-1_000_000_001L);

        // Examples, dry runs and edge cases on the page
        example(9, -1, 3, -2, 5, 3, -5, 2, 2);
        example(5, 2, -3, 4, -1, 2);
        example(-5, -5);
        example(-1, -3, -1, -2);
        example(6, 1, 2, 3);
        example(0, -2, 0, -1);
        example(5, 5, -9, 2);
        example(4, 3, -3, 4);
        example(3_000_000_000L, 1_000_000_000L, 1_000_000_000L, 1_000_000_000L);

        Random random = new Random(1643);
        for (int t = 0; t < 1500; t++) {
            int n = 1 + random.nextInt(12), width = 1 + random.nextInt(10), shift = random.nextInt(2 * width + 1);
            long[] x = new long[n];
            for (int i = 0; i < n; i++) x[i] = random.nextInt(2 * width + 1) - shift;
            small(x);
        }
        for (int n : new int[] {300, 2_000}) {
            long[] x = new long[n];
            for (int i = 0; i < n; i++) x[i] = random.nextInt(2_000_000_001) - 1_000_000_000L;
            small(x);
        }

        for (int n : new int[] {300, 20_000, 200_000}) {
            check(fill(n, 1_000_000_000L), n * 1_000_000_000L);
            check(fill(n, -1_000_000_000L), -1_000_000_000L);
            // A block of positive values between two very negative halves
            long[] middle = fill(n, -1_000_000_000L);
            for (int i = n / 2 - 5; i < n / 2 + 5; i++) middle[i] = 999_999_999L;
            check(middle, 9_999_999_990L);
            // 3, -2, 3, -2, ...: every dip is worth crossing
            long[] waves = new long[n];
            for (int i = 0; i < n; i++) waves[i] = i % 2 == 0 ? 3 : -2;
            check(waves, n / 2 - 1 + 3);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
