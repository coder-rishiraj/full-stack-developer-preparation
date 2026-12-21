import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Factory Machines page (run by `npm run problems:verify`).
 *
 * Small inputs are compared with an independent brute force that lists every completion time and
 * sorts them. Large answers are checked with a certificate computed in BigInteger-free arithmetic:
 * the machines finish at least t products by the answer and fewer than t one second earlier.
 *
 * Two rungs are too slow for the largest inputs. The time scan (method `scanTimes`) costs
 * n * answer divisions and the event simulation (method `simulateWithHeap`) costs t heap steps, so
 * each skips the inputs where that product passes 3 * 10^7 (scan) or t passes 3 * 10^6 (heap).
 */
class Tests {
    static int cases = 0;
    static final boolean SCAN = declares("scanTimes");
    static final boolean HEAP = declares("simulateWithHeap");

    public static void main(String[] args) throws Exception {
        // The examples and the dry runs of the page.
        check("3 7\n3 2 5\n", 8);
        check("2 5\n4 4\n", 12);

        // Official CSES tests stored with the site (public/tests/cses/cses-factory-machines.json).
        check("10 10\n6 5 1 2 1 5 10 4 6 6\n", 4L);
        check("10 10\n6 6 4 3 4 9 3 2 6 10\n", 6L);
        check("10 10\n5 4 10 7 8 4 1 8 9 2\n", 5L);
        check("1 1000000000\n1\n", 1000000000L);
        check("1 1000000000\n1000000000\n", 1000000000000000000L);
        check("25 1000000000\n1000000000 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1\n", 41666667L);
        check("12 1000000000\n1 1 1 1 1 1 1 1 1 1 1 1000000000\n", 90909091L);
        check("23 1000000000\n1000000000 1000000000 1000000000 1000000000 1000000000 1000000000 "
            + "1000000000 1000000000 1000000000 1000000000 1000000000 1000000000 1000000000 "
            + "1000000000 1000000000 1000000000 1000000000 1000000000 1000000000 1000000000 "
            + "1000000000 1000000000 1000000000\n", 43478261000000000L);
        check("3 3\n10 11 12\n", 12L);
        check("43 1000000000\n1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 "
            + "1 3 2 50 50 50 6460 65256431\n", 27105055L);
        check("1 1\n1\n", 1L);
        check("2 1000000000\n2 3\n", 1200000000L);

        // Edge cases from section 3.
        check("1 1\n1000000000\n", 1_000_000_000L);
        check("1 1000000000\n1000000000\n", 1_000_000_000_000_000_000L);
        check("3 1\n5 2 9\n", 2);
        check("4 4\n1 1 1 1\n", 1);
        check("2 3\n1 1000000000\n", 3);

        // Random small inputs against the sorted list of completion times.
        Random random = new Random(1620);
        for (int round = 0; round < 3000; round++) {
            int n = 1 + random.nextInt(6);
            int t = 1 + random.nextInt(25);
            long[] k = random(n, 1 + random.nextInt(round % 2 == 0 ? 6 : 40), random);
            check(input(k, t), bruteForce(k, t));
        }
        // Medium inputs, certified by counting.
        for (int round = 0; round < 60; round++) {
            certify(random(1 + random.nextInt(300), 1000, random), 1 + random.nextInt(20_000));
        }

        // The largest sizes and values.
        int max = 200_000;
        long bil = 1_000_000_000L;
        check(input(filled(max, 1), bil), 5_000);
        check(input(filled(max, bil), bil), 5_000 * bil);
        check(input(filled(max, bil), 1), bil);
        long[] oneSlow = filled(max, 1);
        oneSlow[0] = bil;                                        // an upper bound of max(k) * t overflows here
        certify(oneSlow, bil);
        long[] oneFast = filled(max, bil);
        oneFast[max - 1] = 1;
        certify(oneFast, bil);
        certify(random(max, bil, random), bil);
        certify(random(max, bil, random), 1);
        certify(random(max, 10, random), 1_000_000);
        long[] ramp = new long[max];
        for (int i = 0; i < max; i++) ramp[i] = i + 1;
        certify(ramp, bil);
        certify(ramp, 999_999_937L);

        // The test inputs themselves must be valid.
        expectInvalid("0 5\n\n");
        expectInvalid("2 5\n1\n");
        expectInvalid("1 0\n1\n");
        expectInvalid("1 1000000001\n1\n");
        expectInvalid("1 5\n0\n");
        expectInvalid("1 5\n1000000001\n");

        System.out.println("PASS " + cases + " cases");
    }

    static void check(String input, long want) throws Exception {
        long[] v = numbers(input);
        if (SCAN && (double) want * v[0] > 3e7) return;
        if (HEAP && v[1] > 3_000_000) return;
        expect(input, want);
    }

    /** Runs the program, then proves its answer is the smallest time that is enough. */
    static void certify(long[] k, long t) throws Exception {
        long lo = 0, hi = 1_000_000_000_000_000_000L;            // enough(lo) is false, enough(hi) is true
        while (hi - lo > 1) {
            long mid = lo + (hi - lo) / 2;
            if (enough(k, t, mid)) hi = mid; else lo = mid;
        }
        if (!enough(k, t, hi) || enough(k, t, hi - 1)) throw new AssertionError("bad certificate");
        check(input(k, t), hi);
    }

    /** Counts down from t, so nothing can overflow. */
    static boolean enough(long[] k, long t, long time) {
        long left = t;
        for (long s : k) {
            left -= Math.min(left, time / s);
            if (left == 0) return true;
        }
        return false;
    }

    /** The t-th smallest completion time among the first t completions of every machine. */
    static long bruteForce(long[] k, int t) {
        long[] times = new long[k.length * t];
        int next = 0;
        for (long s : k) {
            for (int c = 1; c <= t; c++) times[next++] = c * s;
        }
        Arrays.sort(times);
        return times[t - 1];
    }

    static void requireValid(String input) {
        long[] v = numbers(input);
        require(v.length >= 2 && v[0] >= 1 && v[0] <= 200_000 && v.length == 2 + v[0], "bad n");
        require(v[1] >= 1 && v[1] <= 1_000_000_000, "bad t");
        for (int i = 2; i < v.length; i++) require(v[i] >= 1 && v[i] <= 1_000_000_000, "bad k");
    }

    static String input(long[] values, long second) {
        StringBuilder sb = new StringBuilder();
        sb.append(values.length).append(' ').append(second).append('\n');
        for (int i = 0; i < values.length; i++) sb.append(i == 0 ? "" : " ").append(values[i]);
        return sb.append('\n').toString();
    }

    static long[] filled(int n, long value) {
        long[] a = new long[n];
        Arrays.fill(a, value);
        return a;
    }

    static long[] random(int n, long range, Random random) {
        long[] a = new long[n];
        for (int i = 0; i < n; i++) a[i] = 1 + (long) (random.nextDouble() * range);
        return a;
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    static void expect(String input, long want) throws Exception {
        requireValid(input);
        String got = run(input).trim();
        if (!got.equals(Long.toString(want))) {
            String shown = input.length() > 200 ? input.substring(0, 200) + "..." : input;
            throw new AssertionError("input:\n" + shown + "\nexpected " + want + ", got " + got);
        }
        cases++;
    }

    static void expectInvalid(String input) {
        try {
            requireValid(input);
        } catch (IllegalArgumentException e) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid test input: " + input);
    }

    static void require(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    static long[] numbers(String input) {
        String[] t = input.trim().split("\\s+");
        long[] v = new long[t.length];
        for (int i = 0; i < t.length; i++) v[i] = Long.parseLong(t[i]);
        return v;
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
