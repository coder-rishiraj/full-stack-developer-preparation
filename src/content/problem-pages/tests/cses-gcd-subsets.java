import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the GCD Subsets page (run by `npm run problems:verify`).
 * Small arrays are compared with a recursion that builds every subset. Middle and large arrays are checked by rules that
 * share no code with the page: the answers add up to 2^n - 1, and arrays with a known answer are built on purpose.
 * Slow rungs: the program that tries every subset (method "everySubset") only gets n up to 14 (and one n = 20). The
 * program with one table per number (method "join") only gets n up to 2,000.
 */
class Tests {
    static final long MOD = 1_000_000_007;
    static int cases = 0;
    static int mostNumbers = 200_000;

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
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    static void guard(int[] x) {
        int n = x.length;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad n: " + n);
        for (int v : x) if (v < 1 || v > n) throw new IllegalStateException("bad number: " + v);
    }

    static long power(long base, long e) {
        long r = 1;
        for (; e > 0; e /= 2, base = base * base % MOD) if (e % 2 == 1) r = r * base % MOD;
        return r;
    }

    /** Takes or leaves the number at place i; g is the greatest common divisor so far, by trying divisors. */
    static void build(int[] x, int i, int g, long[] found) {
        if (i == x.length) {
            found[g]++;
            return;
        }
        build(x, i + 1, g, found);
        int h = g == 0 ? x[i] : Math.min(g, x[i]);
        while (x[i] % h != 0 || g % h != 0) h--;
        build(x, i + 1, h, found);
    }

    static long[] plain(int[] x) {
        long[] found = new long[x.length + 1];
        build(x, 0, 0, found);
        return found;
    }

    /** Returns the answers for k = 1..n at the places 1..n, or null if this program doesn't get such a large input. */
    static long[] answers(int[] x) throws Exception {
        guard(x);
        int n = x.length;
        if (n > mostNumbers) return null;
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int v : x) in.append(v).append(' ');
        String[] got = run(in.append('\n').toString()).trim().split("\\s+");
        if (got.length != n) throw new AssertionError("expected " + n + " numbers, got " + got.length);
        long[] a = new long[n + 1];
        long sum = 0;
        for (int k = 1; k <= n; k++) {
            a[k] = Long.parseLong(got[k - 1]);
            if (a[k] < 0 || a[k] >= MOD) throw new AssertionError("not a remainder: " + a[k]);
            sum += a[k];
        }
        if (sum % MOD != (power(2, n) + MOD - 1) % MOD) throw new AssertionError("the answers don't add up to 2^n - 1, n = " + n);
        cases++;
        return a;
    }

    static void compare(int[] x, long[] want) throws Exception {
        long[] got = answers(x);
        if (got == null) return;
        for (int k = 1; k <= x.length; k++) {
            if (got[k] != want[k] % MOD) {
                throw new AssertionError("n = " + x.length + ", k = " + k + ": expected " + want[k] + " but got " + got[k]);
            }
        }
    }

    static void check(int[] x, long... want) throws Exception {
        guard(x);
        long[] found = plain(x);
        for (int k = 1; k <= x.length; k++) if (found[k] != want[k - 1]) throw new IllegalStateException("bad expected value for k = " + k);
        compare(x, found);
    }

    static void refuse(int... x) throws Exception {
        try {
            check(x, new long[x.length]);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] filled(int n, int value) {
        int[] x = new int[n];
        java.util.Arrays.fill(x, value);
        return x;
    }

    /** n equal numbers v: every non-empty subset has the greatest common divisor v. */
    static void equal(int n, int v) throws Exception {
        long[] want = new long[n + 1];
        want[v] = (power(2, n) + MOD - 1) % MOD;
        compare(filled(n, v), want);
    }

    public static void main(String[] args) throws Exception {
        if (has("everySubset")) mostNumbers = 20;
        if (has("join")) mostNumbers = 2_000;
        refuse();
        refuse(0);
        refuse(2);
        refuse(1, 3);

        // Examples, dry runs and edge cases of the page
        check(new int[] {5, 4, 4, 2, 3}, 22, 4, 1, 3, 1);
        check(new int[] {6, 6, 4, 3, 2, 1}, 44, 11, 4, 1, 0, 3);
        check(new int[] {1}, 1);
        check(new int[] {2, 2, 2}, 0, 7, 0);
        check(new int[] {1, 1, 1}, 7, 0, 0);
        check(new int[] {1, 2, 3, 4}, 11, 2, 1, 1);
        check(new int[] {8, 8, 1, 1, 1, 2, 7, 7, 8, 4}, 989, 16, 0, 8, 0, 0, 3, 7, 0, 0);

        Random random = new Random(3161);
        for (int round = 0; round < 400; round++) {
            int n = 1 + random.nextInt(round % 20 == 0 ? 14 : 9), step = 1 + random.nextInt(3);
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = Math.max(1, (1 + random.nextInt(n)) / step * step);
            compare(x, plain(x));
        }
        equal(20, 12);

        // Larger arrays: known answers, and the sum of all answers
        equal(30, 30);                                      // 2^30 - 1 is larger than the modulus
        equal(2_000, 7);
        equal(200_000, 1);
        equal(200_000, 200_000);
        for (int n : new int[] {2_000, 200_000}) {
            int[] all = new int[n], two = new int[n], some = new int[n];
            for (int i = 0; i < n; i++) {
                all[i] = i + 1;
                two[i] = i % 2 == 0 ? n : n / 2;            // all numbers are n/2 or n
                some[i] = 1 + random.nextInt(n);
            }
            answers(some);
            long[] a = answers(all);
            if (a != null) {
                for (int k = n / 2 + 1; k <= n; k++) if (a[k] != 1) throw new AssertionError("only the number k itself: " + k);
                for (int k = n / 3 + 1; k <= n / 2; k++) if (a[k] != 2) throw new AssertionError("k alone, or k with 2k: " + k);
            }
            long[] want = new long[n + 1];
            want[n] = (power(2, n / 2) + MOD - 1) % MOD;
            want[n / 2] = (power(2, n) + MOD - 1 + MOD - want[n]) % MOD;
            compare(two, want);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
