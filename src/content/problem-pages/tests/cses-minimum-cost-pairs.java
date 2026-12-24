import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Minimum Cost Pairs page (run by `npm run problems:verify`).
 * Two references, both independent of the page: for n up to 14 every subset of 2k numbers is tried, where the
 * members of a subset are paired in sorted order; for all sizes a divide-and-conquer method cuts the sorted
 * line in the middle and joins convex cost lists. For small n the two are compared with each other.
 * Slow rungs: the program that tries all pairings (method "tryAll") only gets n up to 10, the table
 * (method "table") and the greedy method with a scan (method "smallest") get n up to 5,000.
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

    /** Every subset with an even number of members; the cheapest pairing of a subset pairs sorted neighbours. */
    static long[] everySubset(int[] sorted) {
        int n = sorted.length;
        long[] best = new long[n / 2];
        Arrays.fill(best, Long.MAX_VALUE);
        for (int set = 1; set < 1 << n; set++) {
            int size = Integer.bitCount(set);
            if (size % 2 == 1) continue;
            long cost = 0;
            int sign = -1;
            for (int i = 0; i < n; i++) {
                if ((set >> i & 1) == 1) {
                    cost += (long) sign * sorted[i];
                    sign = -sign;
                }
            }
            best[size / 2 - 1] = Math.min(best[size / 2 - 1], cost);
        }
        return best;
    }

    /** f[a][b][k] = cheapest k gaps from lo..hi, no two adjacent; a = 0 forbids the first gap, b = 0 the last. */
    static long[][][] join(int[] s, int lo, int hi) {
        if (lo == hi) {
            long[] none = {0}, one = {0, s[lo + 1] - s[lo]};
            return new long[][][] {{none, none}, {none, one}};
        }
        int mid = (lo + hi) / 2;
        long[][][] l = join(s, lo, mid), r = join(s, mid + 1, hi), f = new long[2][2][];
        for (int a = 0; a < 2; a++) {
            for (int b = 0; b < 2; b++) f[a][b] = lower(sum(l[a][0], r[1][b]), sum(l[a][1], r[0][b]));
        }
        return f;
    }

    static long[] lower(long[] p, long[] q) {
        if (p.length < q.length) return lower(q, p);
        for (int k = 0; k < q.length; k++) p[k] = Math.min(p[k], q[k]);
        return p;
    }

    /** Cheapest split of k into two convex lists: always take the smaller next step. */
    static long[] sum(long[] p, long[] q) {
        long[] f = new long[p.length + q.length - 1];
        for (int k = 1, i = 0, j = 0; k < f.length; k++) {
            if (j == q.length - 1 || i < p.length - 1 && p[i + 1] - p[i] <= q[j + 1] - q[j]) i++;
            else j++;
            f[k] = p[i] + q[j];
        }
        return f;
    }

    static long[] reference(int[] x) {
        int[] s = x.clone();
        Arrays.sort(s);
        long[] f = join(s, 0, s.length - 2)[1][1];
        if (f.length != s.length / 2 + 1) throw new IllegalStateException("the reference has a wrong length");
        long[] want = Arrays.copyOfRange(f, 1, f.length);
        if (s.length <= 14 && !Arrays.equals(want, everySubset(s))) throw new IllegalStateException("the reference is wrong");
        return want;
    }

    static void check(int... x) throws Exception {
        int n = x.length;
        if (n < 2 || n > 200_000) throw new IllegalStateException("bad size: " + n);
        for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        if (n > largest) return;
        long[] want = reference(x);
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int v : x) in.append(v).append(' ');
        String[] got = run(in.append('\n').toString()).trim().split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int k = 0; k < want.length; k++) {
            if (!got[k].equals("" + want[k])) {
                throw new AssertionError("n = " + n + ", k = " + (k + 1) + ": expected " + want[k] + ", got " + got[k]
                        + (n <= 20 ? " for " + Arrays.toString(x) : ""));
            }
        }
        cases++;
    }

    static void check(int[] x, long... expected) throws Exception {
        if (!Arrays.equals(reference(x), expected)) throw new IllegalStateException("bad expected values");
        check(x);
    }

    static void refuse(int... x) throws Exception {
        try {
            check(x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("tryAll")) largest = 10;
            if (m.getName().equals("table") || m.getName().equals("smallest")) largest = 5_000;
        }
        refuse(5);
        refuse(0, 1);
        refuse(1, 1_000_000_001);

        // Examples, dry runs and edge cases of the page
        check(new int[] {3, 1, 2, 7, 9, 3, 4, 7}, 0, 0, 1, 6);
        check(new int[] {5, 1, 8, 4}, 1, 6);
        check(new int[] {1, 2}, 1);
        check(new int[] {1, 4, 2}, 1);
        check(new int[] {5, 5, 5, 5, 5}, 0, 0);
        check(new int[] {1, 1_000_000_000}, 999_999_999);
        check(new int[] {1, 1_000_000_000, 1, 1_000_000_000}, 0, 0);
        check(new int[] {1, 1_000_000_000, 500_000_000, 500_000_001}, 1, 999_999_998);
        check(new int[] {30, 10, 20, 40}, 10, 20);
        check(new int[] {10, 13, 15, 16, 18, 21}, 1, 4, 7);
        // The stored official tests (the first two are above)
        check(new int[] {80, 69, 91, 47, 74, 75, 94, 22, 100, 43, 50, 82, 47, 40, 51, 90, 27, 98, 85, 47});

        Random random = new Random(3402);
        for (int round = 0; round < 2500; round++) {
            int n = 2 + random.nextInt(round % 5 == 0 ? 13 : 9);
            int most = new int[] {3, 10, 60, 1_000_000_000}[round % 4];
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
            check(x);
        }
        for (int round = 0; round < 60; round++) {
            int[] x = new int[2 + random.nextInt(600)];
            int most = round % 2 == 0 ? 1_000_000_000 : 2_000;
            for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(most);
            check(x);
        }
        for (int n : new int[] {4_999, 5_000, 199_999, 200_000}) {
            int[] far = new int[n], even = new int[n], hill = new int[n], twice = new int[n];
            for (int i = 0; i < n; i++) {
                far[i] = 1 + random.nextInt(1_000_000_000);
                even[i] = 5_000 * (n - i);                          // all gaps equal
                hill[i] = i < 2 ? 1 + i : hill[i - 1] + 1 + (i % 2 == 0 ? i % 5_000 : 5_000 - i % 5_000);
                twice[i] = 1 + random.nextInt(1_000);
            }
            check(far);
            check(even);
            check(hill);
            check(twice);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
