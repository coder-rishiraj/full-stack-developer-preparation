import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Signal Processing page (run by `npm run problems:verify`).
 * If n * m is at most 4 million, the expected answer comes from the definition: for each pair of a signal place i
 * and a mask place j, the product belongs to the mask position i - j + m - 1. Larger answers are checked without
 * computing them: the output is read as a polynomial, and its value at three random places modulo 1,000,000,007
 * must be the product of the values of the signal and of the reversed mask. Each number must be between 0 and
 * 10,000 * min(n, m), and their sum must be (sum of the signal) * (sum of the mask).
 * Slow rungs: the method "slide" only gets inputs with n * m of at most 100 million, "karatsuba" only n and m up
 * to 65,536. All others also get n = m = 200,000.
 */
class Tests {
    static final long P = 1_000_000_007;
    static int cases = 0;
    static String slow = "";
    static final Random random = new Random(2113);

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

    /** The value of the polynomial with these coefficients, by Horner's rule. */
    static long value(long[] coefficients, long x) {
        long v = 0;
        for (int i = coefficients.length - 1; i >= 0; i--) v = (v * x + coefficients[i]) % P;
        return v;
    }

    static long[] direct(int[] a, int[] b) {
        long[] c = new long[a.length + b.length - 1];
        for (int i = 0; i < a.length; i++) for (int j = 0; j < b.length; j++) c[i - j + b.length - 1] += a[i] * b[j];
        return c;
    }

    static long value(int[] numbers, boolean reversed, long x) {
        long[] c = new long[numbers.length];
        for (int i = 0; i < c.length; i++) c[i] = numbers[reversed ? c.length - 1 - i : i];
        return value(c, x);
    }

    static void check(int[] a, int[] b) throws Exception {
        int n = a.length, m = b.length;
        if (n < 1 || n > 200_000 || m < 1 || m > 200_000) throw new IllegalStateException("bad size");
        long sumA = 0, sumB = 0;
        for (int v : a) {
            if (v < 1 || v > 100) throw new IllegalStateException("bad value: " + v);
            sumA += v;
        }
        for (int v : b) {
            if (v < 1 || v > 100) throw new IllegalStateException("bad value: " + v);
            sumB += v;
        }
        if (slow.equals("slide") && (long) n * m > 100_000_000) return;
        if (slow.equals("karatsuba") && Math.max(n, m) > 65_536) return;

        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int v : a) in.append(v).append(' ');
        in.append('\n');
        for (int v : b) in.append(v).append(' ');
        in.append('\n');
        String[] parts = run(in.toString()).trim().split("\\s+");
        if (parts.length != n + m - 1) throw new AssertionError("expected " + (n + m - 1) + " numbers, got " + parts.length);
        long[] got = new long[parts.length];
        long sum = 0;
        for (int s = 0; s < got.length; s++) {
            got[s] = Long.parseLong(parts[s]);
            if (got[s] < 1 || got[s] > 10_000L * Math.min(n, m)) throw new AssertionError("impossible number " + got[s]);
            sum += got[s];
        }
        if (sum != sumA * sumB) throw new AssertionError("the sum of the output is wrong");
        if ((long) n * m <= 4_000_000 && !Arrays.equals(direct(a, b), got)) {
            throw new AssertionError("wrong answer" + (in.length() < 300 ? " for\n" + in + Arrays.toString(got) : ""));
        }
        for (int round = 0; round < 3; round++) {
            long x = 2 + random.nextInt(1_000_000_000);
            if (value(got, x) != value(a, false, x) * value(b, true, x) % P) throw new AssertionError("wrong product");
        }
        cases++;
    }

    static void check(int[] a, int[] b, long... expected) throws Exception {
        if (!Arrays.equals(direct(a, b), expected)) throw new IllegalStateException("bad expected values");
        check(a, b);
    }

    static void refuse(int[] a, int[] b) throws Exception {
        try {
            check(a, b);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] values(int count, int from, int to) {
        int[] v = new int[count];
        for (int i = 0; i < count; i++) v[i] = from + random.nextInt(to - from + 1);
        return v;
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("slide") || method.getName().equals("karatsuba")) slow = method.getName();
        }
        refuse(new int[0], new int[] {1});
        refuse(new int[] {0}, new int[] {1});
        refuse(new int[] {1}, new int[] {101});
        refuse(new int[200_001], new int[] {1});

        // Examples, dry runs and edge cases of the page
        check(new int[] {1, 3, 2, 1, 4}, new int[] {1, 2, 3}, 3, 11, 13, 10, 16, 9, 4);
        check(new int[] {2, 5}, new int[] {1, 10, 3}, 6, 35, 52, 5);
        check(new int[] {7}, new int[] {9}, 63);
        check(new int[] {4, 6, 5}, new int[] {2}, 8, 12, 10);
        check(new int[] {3}, new int[] {1, 2, 5}, 15, 6, 3);
        check(new int[] {100, 100}, new int[] {100, 100}, 10_000, 20_000, 10_000);

        for (int round = 0; round < 400; round++) {
            int most = round < 200 ? 8 : 90;
            check(values(1 + random.nextInt(most), 1, 100), values(1 + random.nextInt(most), 1, 100));
        }
        for (int n : new int[] {63, 64, 65, 127, 128, 129, 1000, 1024, 1025}) {
            check(values(n, 1, 100), values(n, 1, 100));
            check(values(n, 1, 100), values(2000 - n, 1, 100));
        }
        check(values(10_000, 1, 100), values(10_000, 1, 100));
        check(values(65_536, 1, 100), values(1500, 1, 100));
        check(values(200_000, 1, 100), values(500, 1, 100));
        check(values(1, 1, 100), values(200_000, 1, 100));
        // The largest sizes, also around powers of two, and the largest possible answer 2,000,000,000
        int max = 200_000;
        check(values(max, 1, 100), values(max, 1, 100));
        check(values(131_072, 1, 100), values(131_072, 1, 100));
        check(values(131_072, 1, 100), values(131_073, 1, 100));
        check(values(max, 100, 100), values(max, 100, 100));
        check(values(max, 99, 100), values(max - 1, 99, 100));
        System.out.println("PASS " + cases + " cases");
    }
}
