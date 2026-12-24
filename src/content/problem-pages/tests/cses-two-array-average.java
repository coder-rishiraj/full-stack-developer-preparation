import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Two Array Average page (run by `npm run problems:verify`).
 * Any two prefixes are accepted if their average is within 10^-6 (absolute or relative) of the largest one.
 * The printed sizes are checked with whole numbers only: for a pair with the average N / D, the test looks for a
 * prefix in each array that makes sum - size * N / D as large as possible. If both together are not above 0,
 * no pair is better. Otherwise the better pair takes its place, until the best average is known.
 * For small inputs, all pairs are compared as well.
 * Slow rung: the program with all pairs (method "allPairs") only gets arrays with at most 1,500 numbers.
 */
class Tests {
    static int cases = 0;
    static int largest = Integer.MAX_VALUE;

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

    static long[] sums(int[] v) {
        long[] sum = new long[v.length + 1];
        for (int i = 0; i < v.length; i++) sum[i + 1] = sum[i] + v[i];
        return sum;
    }

    /** {i, floor-like whole part, rest} of the largest sum[i] - i * N / D = whole - rest / D with 0 <= rest < D. */
    static long[] top(long[] sum, long n, long d) {
        long[] best = null;
        for (int i = 1; i < sum.length; i++) {
            long part = n % d * i;                              // below 2 * 10^5 * 10^5
            long whole = sum[i] - n / d * i - part / d, rest = part % d;
            if (best == null || whole > best[1] || whole == best[1] && rest < best[2]) best = new long[] {i, whole, rest};
        }
        return best;
    }

    /** A pair with the largest average, starting from any pair. */
    static int[] improve(long[] a, long[] b, int i, int j) {
        while (true) {
            long n = a[i] + b[j], d = i + j;
            long[] p = top(a, n, d), q = top(b, n, d);
            if ((p[1] + q[1]) * d - p[2] - q[2] <= 0) return new int[] {i, j};
            i = (int) p[0];
            j = (int) q[0];
        }
    }

    static double average(long[] a, long[] b, int i, int j) {
        return (double) (a[i] + b[j]) / (i + j);
    }

    static void check(int[] x, int[] y) throws Exception {
        int n = x.length;
        if (n < 1 || n > 100_000 || y.length != n) throw new IllegalStateException("bad size: " + n + " " + y.length);
        for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        for (int v : y) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        if (n > largest) return;
        long[] a = sums(x), b = sums(y);
        int[] top = improve(a, b, 1, 1);
        double best = average(a, b, top[0], top[1]);
        if (n <= 40) {
            double plain = 0;
            for (int i = 1; i <= n; i++) for (int j = 1; j <= n; j++) plain = Math.max(plain, average(a, b, i, j));
            if (Math.abs(plain - best) > 1e-9 * plain) throw new IllegalStateException("the reference is wrong");
        }
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int v : x) in.append(v).append(' ');
        in.append('\n');
        for (int v : y) in.append(v).append(' ');
        String[] got = run(in.append('\n').toString()).trim().split("\\s+");
        if (got.length != 2) throw new AssertionError("expected two numbers, got " + got.length);
        int i = Integer.parseInt(got[0]), j = Integer.parseInt(got[1]);
        if (i < 1 || i > n || j < 1 || j > n) throw new AssertionError("bad prefix sizes " + i + " " + j);
        double average = average(a, b, i, j);
        if (best - average > 1e-6 * Math.max(1, best)) {
            throw new AssertionError("n = " + n + ": sizes " + i + " " + j + " have the average " + average + ", but " + best
                    + " is possible" + (n <= 20 ? " for " + Arrays.toString(x) + " " + Arrays.toString(y) : ""));
        }
        cases++;
    }

    static void check(int[] x, int[] y, double expected) throws Exception {
        long[] a = sums(x), b = sums(y);
        int[] top = improve(a, b, 1, 1);
        if (Math.abs(average(a, b, top[0], top[1]) - expected) > 1e-9 * expected) throw new IllegalStateException("bad expected value");
        check(x, y);
    }

    static void refuse(int[] x, int[] y) throws Exception {
        try {
            check(x, y);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** n numbers: the first one is head, then body, and the last `count` numbers are tail. */
    static int[] list(int n, int head, int body, int count, int tail) {
        int[] v = new int[n];
        Arrays.fill(v, body);
        v[0] = head;
        for (int i = n - count; i < n; i++) v[i] = tail;
        return v;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("allPairs")) largest = 1_500;
        refuse(new int[] {}, new int[] {});
        refuse(new int[] {1, 2}, new int[] {1});
        refuse(new int[] {0}, new int[] {1});
        refuse(new int[] {1}, new int[] {1_000_000_001});

        // Examples, dry runs and edge cases of the page
        check(new int[] {1, 5, 5, 2}, new int[] {3, 1, 3, 1}, 3.5);
        check(new int[] {10, 9, 9, 9}, new int[] {1, 1, 1, 1}, 7.6);
        check(new int[] {7}, new int[] {2}, 4.5);
        check(new int[] {4, 4, 4}, new int[] {4, 4, 4}, 4);
        check(new int[] {1, 1, 1, 100}, new int[] {1, 1, 1, 100}, 25.75);
        check(new int[] {9, 5, 1}, new int[] {8, 4, 2}, 8.5);
        check(new int[] {1, 1_000_000_000}, new int[] {1_000_000_000, 1}, 2_000_000_001 / 3.0);
        check(new int[] {1_000_000_000, 1_000_000_000}, new int[] {1_000_000_000, 1_000_000_000}, 1e9);
        check(new int[] {1, 2, 1, 6, 3}, new int[] {2, 5, 1, 4, 1}, 20 / 7.0);
        // The stored official tests
        check(new int[] {1, 2, 3, 4, 100}, new int[] {1, 2, 3, 4, 100}, 22);
        check(new int[] {100, 89, 45, 35, 86, 61, 57, 67, 69, 35, 83, 98, 73, 66, 16, 35, 2, 86, 90, 26, 16, 92, 60, 31, 68, 16, 36, 21, 59, 99, 67, 57, 61, 68, 73, 55, 47, 33, 58, 23, 32, 44, 27, 5, 66, 43, 78, 39, 13, 83, 23, 40, 14, 66, 37, 79, 10, 94, 20, 60, 59, 32, 98, 68, 76, 3, 61, 7, 6, 65, 95, 49, 72, 99, 39, 65, 30, 22, 81, 77, 29, 10, 65, 66, 39, 39, 72, 60, 89, 88, 42, 48, 85, 75, 14, 20, 89, 15, 80, 4},
            new int[] {42, 87, 60, 48, 45, 56, 75, 26, 92, 54, 78, 49, 57, 84, 30, 74, 13, 34, 55, 8, 50, 53, 96, 45, 69, 42, 98, 83, 57, 84, 50, 84, 50, 81, 46, 41, 11, 79, 90, 91, 33, 76, 36, 40, 46, 21, 73, 27, 66, 37, 64, 40, 72, 82, 40, 59, 95, 26, 14, 77, 98, 6, 92, 96, 60, 88, 64, 80, 77, 8, 18, 66, 29, 16, 43, 81, 38, 12, 56, 49, 42, 77, 32, 99, 24, 99, 47, 74, 99, 85, 72, 4, 21, 94, 47, 31, 33, 34, 49, 24});
        Random random = new Random(3361);
        for (int round = 0; round < 3000; round++) {
            int n = 1 + random.nextInt(round % 5 == 0 ? 40 : 7);
            int most = new int[] {3, 10, 100, 1_000_000_000}[round % 4];
            int[] x = new int[n], y = new int[n];
            for (int i = 0; i < n; i++) {
                x[i] = 1 + random.nextInt(most);
                y[i] = 1 + random.nextInt(round % 3 == 0 ? Math.max(1, most / 4) : most);
            }
            check(x, y);
        }
        for (int n : new int[] {1_499, 1_500, 99_999, 100_000}) {
            int[] up = new int[n], down = new int[n], far = new int[n], near = new int[n];
            for (int i = 0; i < n; i++) {
                up[i] = 1 + (int) (999_999_999L * i / n);
                down[i] = n + 1 - i;
                far[i] = 1 + random.nextInt(1_000_000_000);
                near[i] = 1_000_000_000 - random.nextInt(3);
            }
            int top = 1_000_000_000;
            int[] full = list(n, top, top, 0, 0), ones = list(n, 1, 1, 0, 0);
            check(up, down);
            check(up, up);
            check(far, near);
            check(near, far);
            check(far, far.clone());
            check(full, full);
            check(full, ones);
            check(ones, full);
            check(ones, ones);
            check(list(n, 1, 1, 1, top), list(n, 1, 1, 1, top));
            check(list(n, 1, top, 1, 1), list(n, 1, top - 1, 0, 0));
            check(list(n, top, 1, n / 2, top), list(n, 1, top, n / 2, 1));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
