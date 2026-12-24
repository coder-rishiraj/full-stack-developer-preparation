import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Subarray Squares page (run by `npm run problems:verify`).
 * Small cases are compared with all ways to cut and with the plain definition, large ones with a program that narrows
 * each search by the cuts of two neighbouring table entries. That program is checked against the definition up to n = 60.
 * Slow rungs: the recursion (method "tryCuts") only gets arrays with at most 14 values, the program that tries all cuts
 * per layer (method "allCuts") only inputs with n * n * k up to 300 million. All others get every input, also
 * n = k = 3000 and the largest values.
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

    static void compare(String input, long want) throws Exception {
        String got = run(input).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("expected " + want + ", got " + got + " for "
                    + (input.length() < 300 ? input : input.substring(0, 300) + " ..."));
        }
        cases++;
    }
    static final int MOST = 100_000;
    static long mostSteps = Long.MAX_VALUE;

    /** All ways to cut, for small n. */
    static long everyCut(int k, int[] x) {
        int n = x.length;
        long best = Long.MAX_VALUE;
        for (int set = 0; set < 1 << (n - 1); set++) {          // bit i: a cut behind value i
            if (Integer.bitCount(set) != k - 1) continue;
            long total = 0, sum = 0;
            for (int i = 0; i < n; i++) {
                sum += x[i];
                if (i == n - 1 || (set >> i & 1) == 1) {
                    total += sum * sum;
                    sum = 0;
                }
            }
            best = Math.min(best, total);
        }
        return best;
    }

    /** best[p][i] straight from the definition. */
    static long plain(int k, int[] x) {
        int n = x.length;
        long[][] best = new long[k + 1][n + 1];
        for (long[] row : best) Arrays.fill(row, Long.MAX_VALUE / 2);
        best[0][0] = 0;
        for (int p = 1; p <= k; p++) {
            for (int i = 1; i <= n; i++) {
                long sum = 0;
                for (int m = i - 1; m >= 0; m--) {
                    sum += x[m];
                    best[p][i] = Math.min(best[p][i], best[p - 1][m] + sum * sum);
                }
            }
        }
        return best[k][n];
    }

    /** Layer by layer, places from right to left: the best cut lies between those of its two neighbours in the table. */
    static long neighbours(int k, int[] x) {
        int n = x.length;
        long[] sum = new long[n + 1], best = new long[n + 1];
        int[] cut = new int[n + 2];
        for (int i = 1; i <= n; i++) {
            sum[i] = sum[i - 1] + x[i - 1];
            best[i] = sum[i] * sum[i];
        }
        for (int p = 2; p <= k; p++) {
            cut[n + 1] = n - 1;
            for (int i = n; i >= p; i--) {                      // best[m] for m < i is still from the layer before
                long low = Long.MAX_VALUE;
                int at = 0;
                for (int m = Math.max(p - 1, cut[i]); m <= Math.min(i - 1, cut[i + 1]); m++) {
                    long cost = best[m] + (sum[i] - sum[m]) * (sum[i] - sum[m]);
                    if (cost < low) {
                        low = cost;
                        at = m;
                    }
                }
                best[i] = low;
                cut[i] = at;
            }
        }
        return best[n];
    }

    static void check(int k, int... x) throws Exception {
        int n = x.length;
        if (n < 1 || n > 3000 || k < 1 || k > n) throw new IllegalStateException("bad size: " + n + " " + k);
        for (int v : x) if (v < 1 || v > MOST) throw new IllegalStateException("bad value: " + v);
        if (n > largest || (long) n * n * k > mostSteps) return;
        long want = neighbours(k, x);
        if (n <= 14 && want != everyCut(k, x)) throw new IllegalStateException("the reference is wrong");
        if (n <= 60 && want != plain(k, x)) throw new IllegalStateException("the reference is wrong");
        StringBuilder in = new StringBuilder().append(n).append(' ').append(k).append('\n');
        for (int v : x) in.append(v).append(' ');
        compare(in.append('\n').toString(), want);
    }

    static void expect(long expected, int k, int... x) throws Exception {
        if (plain(k, x) != expected) throw new IllegalStateException("bad expected value " + expected);
        check(k, x);
    }

    static void refuse(int k, int... x) throws Exception {
        try {
            check(k, x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] random(Random random, int n, int most) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(random.nextInt(3) == 0 ? Math.min(3, most) : most);
        return x;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("tryCuts")) largest = 14;
            if (m.getName().equals("allCuts")) mostSteps = 300_000_000;
        }
        refuse(0, 1, 2);
        refuse(3, 1, 2);
        refuse(1, 0, 2);
        refuse(1, MOST + 1);
        refuse(1);

        // Examples, dry runs, edge cases and the counterexamples of section 11
        expect(110, 3, 2, 3, 1, 2, 2, 3, 4, 1);
        expect(36, 3, 3, 1, 4, 2);
        expect(49, 1, 7);
        expect(100, 1, 3, 1, 4, 2);
        expect(30, 4, 3, 1, 4, 2);
        expect(300, 3, 5, 5, 5, 5, 5, 5);
        expect(10_000_000_009L, 2, 1, 1, 1, 100_000);
        expect(491, 3, 1, 18, 1, 10, 3);
        // Small official CSES tests
        check(7, new int[] {4, 2, 3, 3, 2, 5, 2, 5, 5, 5, 5, 5});
        check(1, new int[] {5, 10});
        check(89, new int[] {20, 14, 22, 26, 5, 12, 30, 9, 8, 20, 19, 26, 17, 11, 23, 23, 4, 25, 13, 10, 1, 25, 26,
                19, 18, 2, 29, 22, 31, 8, 15, 2, 9, 2, 9, 23, 22, 14, 6, 15, 20, 24, 6, 5, 31, 30, 22, 20, 3, 31, 12,
                2, 5, 32, 7, 6, 21, 3, 29, 22, 24, 30, 21, 10, 1, 25, 23, 28, 12, 13, 13, 27, 1, 27, 26, 31, 32, 23,
                25, 32, 13, 8, 20, 28, 20, 16, 9, 18, 27, 28, 4, 14, 11, 9, 21, 28, 13, 30, 22, 27, 18, 10, 22, 32, 9,
                2, 2, 6, 1, 26, 7, 7, 30, 3, 27, 10, 1, 26, 31, 22, 11, 20, 23, 7, 13, 14, 2, 4, 11, 11, 18, 10, 28,
                9, 30, 16, 10, 31, 30, 17, 19, 12});

        Random random = new Random(2086);
        for (int t = 0; t < 1200; t++) {
            int n = 1 + random.nextInt(14);
            check(1 + random.nextInt(n), random(random, n, t % 3 == 0 ? 5 : t % 3 == 1 ? 40 : MOST));
        }
        for (int t = 0; t < 200; t++) {
            int n = 15 + random.nextInt(60);
            check(1 + random.nextInt(n), random(random, n, t % 2 == 0 ? 20 : MOST));
        }
        // Large inputs
        int n = 3000;
        int[] top = new int[n], steps = new int[n], rise = new int[n];
        Arrays.fill(top, MOST);
        for (int i = 0; i < n; i++) {
            steps[i] = i / 300 % 2 == 0 ? 1 : MOST;
            rise[i] = 1 + 33 * i;
        }
        for (int k : new int[] {1, 2, 10, 1500, 2999, 3000}) {
            check(k, top);
            check(k, steps);
            check(k, rise);
            check(k, random(random, n, MOST));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
