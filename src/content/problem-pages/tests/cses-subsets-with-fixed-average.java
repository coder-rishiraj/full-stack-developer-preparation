import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Subsets with Fixed Average page (run by `npm run problems:verify`).
 * Up to 14 elements are compared with a loop over all subsets. Larger cases are compared with a count that
 * takes all elements with the same value in one step, with binomial coefficients (method "byValue").
 * Slow rungs: trying every subset (method "choose") only gets up to 18 elements. The table of counts and
 * sums (method "fillTable") only gets inputs with n * n * (sum of all values) up to 20 million.
 */
class Tests {
    static final long MOD = 1_000_000_007L;
    static int cases = 0;
    static int most = 500;
    static double mostSteps = Double.MAX_VALUE;
    static final long[][] CHOOSE = new long[501][501];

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
        return buf.toString("US-ASCII").trim();
    }

    static boolean fits(int[] v, int a, int mask) {
        int sum = 0;
        for (int i = 0; i < v.length; i++) if ((mask >> i & 1) == 1) sum += v[i];
        return sum == a * Integer.bitCount(mask);
    }

    static long everySubset(int[] v, int a) {
        long found = 0;
        for (int mask = 1; mask < 1 << v.length; mask++) if (fits(v, a, mask)) found++;
        return found;
    }

    /** Counts the subsets by the sum of (value - a), one distinct value at a time. */
    static long byValue(int[] v, int a) {
        int[] times = new int[501];
        int low = 0, high = 0;
        for (int w : v) {
            times[w]++;
            if (w < a) low += w - a;
            else high += w - a;
        }
        long[] ways = new long[high - low + 1];
        ways[-low] = 1;
        for (int w = 1; w <= 500; w++) {
            if (times[w] == 0) continue;
            long[] next = new long[ways.length];
            for (int s = 0; s < ways.length; s++) {
                if (ways[s] == 0) continue;
                for (int k = 0; k <= times[w]; k++) {
                    int to = s + k * (w - a);
                    next[to] = (next[to] + ways[s] * CHOOSE[times[w]][k]) % MOD;
                }
            }
            ways = next;
        }
        return (ways[-low] + MOD - 1) % MOD;
    }

    static String text(int a, int[] v) {
        StringBuilder sb = new StringBuilder().append(v.length).append(' ').append(a).append('\n');
        for (int w : v) sb.append(w).append(' ');
        return sb.append('\n').toString();
    }

    static void check(int a, int... v) throws Exception {
        if (v.length < 1 || v.length > 500 || a < 1 || a > 500) throw new IllegalStateException("bad n or a");
        double sum = 0;
        for (int w : v) {
            if (w < 1 || w > 500) throw new IllegalStateException("bad value " + w);
            sum += w;
        }
        if (v.length > most || sum * v.length * v.length > mostSteps) return;
        long want = byValue(v, a);
        if (v.length <= 14 && everySubset(v, a) != want) throw new IllegalStateException("references differ: " + text(a, v));
        String got = run(text(a, v));
        if (!got.equals("" + want)) throw new AssertionError(text(a, v) + "expected " + want + " but got " + got);
        cases++;
    }

    static void expect(long want, int a, int... v) throws Exception {
        if (byValue(v, a) != want) throw new IllegalStateException("bad expected value: " + text(a, v));
        check(a, v);
    }

    static void refuse(int a, int... v) throws Exception {
        try {
            check(a, v);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + text(a, v));
    }

    static int[] same(int n, int v) {
        int[] all = new int[n];
        Arrays.fill(all, v);
        return all;
    }

    public static void main(String[] args) throws Exception {
        for (int n = 0; n <= 500; n++) {
            CHOOSE[n][0] = 1;
            for (int k = 1; k <= n; k++) CHOOSE[n][k] = (CHOOSE[n - 1][k - 1] + CHOOSE[n - 1][k]) % MOD;
        }
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("choose")) most = 18;
            if (m.getName().equals("fillTable")) mostSteps = 20_000_000;
        }
        refuse(3);
        refuse(0, 1);
        refuse(501, 1);
        refuse(1, 0);
        refuse(1, 501);
        refuse(1, same(501, 1));

        // Examples, dry runs, edge cases
        expect(7, 2, 1, 1, 2, 3, 4);
        expect(1, 4, 1, 3, 6, 8);
        expect(3, 3, 1, 3, 5);
        expect(1, 5, 5);
        expect(0, 5, 4);
        expect(0, 3, 4, 5, 9);
        expect(0, 9, 4, 5, 8);
        expect(7, 3, 3, 3, 3);
        expect(0, 2, 1, 4);
        expect(1, 2, 1, 1, 4);
        expect(1, 9, 6, 8, 5, 5, 2, 8, 9, 2, 2, 7);
        expect(0, 430, 330, 476, 44, 135, 250, 301, 317, 220, 359, 37);
        // 2^n - 1 for equal values, around the modulus
        expect(536870911, 7, same(29, 7));
        expect(73741816, 7, same(30, 7));
        expect(390483006, 500, same(500, 500));
        expect(390483006, 1, same(500, 1));
        // The count with the empty subset is a multiple of the modulus here (an official test)
        int[] zero = new int[72];
        Arrays.fill(zero, 0, 32, 1);
        int[] rest = {18, 21, 25, 26, 26, 28, 28, 29, 29, 29, 30, 31, 32, 32, 32, 32, 32, 32, 33, 33, 33, 33, 33, 33,
            34, 34, 34, 34, 34, 34, 34, 34, 34, 34, 34, 34, 34, 34, 34, 34};
        System.arraycopy(rest, 0, zero, 32, 40);
        expect(MOD - 1, 2, zero);

        Random random = new Random(3302);
        for (int r = 0; r < 500; r++) {
            int n = 1 + random.nextInt(12), top = r % 2 == 0 ? 6 : r % 4 == 1 ? 40 : 500;
            check(1 + random.nextInt(top), random.ints(n, 1, top + 1).toArray());
        }
        for (int r = 0; r < 30; r++) {
            int n = 15 + random.nextInt(40), top = 5 + random.nextInt(40);
            check(1 + random.nextInt(top), random.ints(n, 1, top + 1).toArray());
        }
        // The largest inputs, among them the ones with the largest useful sums
        for (int a : new int[] {1, 2, 100, 250, 251, 499, 500}) {
            check(a, random.ints(500, 1, 501).toArray());
            int[] ends = same(500, 500);
            Arrays.fill(ends, 0, (int) Math.round(500 * (500 - a) / 499.0), 1);
            check(a, ends);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
