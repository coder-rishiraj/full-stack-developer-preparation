import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Distinct Values Splits page (run by `npm run problems:verify`).
 * Short arrays are compared with a program that tries every set of cuts. Longer arrays are compared with a plain
 * quadratic table that marks values in an array of booleans. Large arrays have a known answer.
 * Slow rungs: the recursive program (method "ways") only gets arrays with n up to 14, and the program with the
 * quadratic table (method "fillTable") only arrays with n up to 2,000.
 */
class Tests {
    static int cases = 0;
    static final long MOD = 1_000_000_007;
    static int longest = 200_000;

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

    static boolean has(String name) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(name)) return true;
        return false;
    }

    static void guard(int[] a) {
        if (a.length < 1 || a.length > 200_000) throw new IllegalStateException("bad size: " + a.length);
        for (int v : a) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
    }

    /** Tries all 2^(n-1) sets of cuts. */
    static long plain(int[] x) {
        long count = 0;
        for (int cuts = 0; cuts < 1 << (x.length - 1); cuts++) {
            boolean good = true;
            int start = 0;                                      // start of the current segment
            for (int i = 0; i < x.length && good; i++) {
                for (int k = start; k < i; k++) if (x[k] == x[i]) good = false;
                if ((cuts >> i & 1) == 1) start = i + 1;
            }
            if (good) count++;
        }
        return count % MOD;
    }

    /** Values must be below 5,000. */
    static long table(int[] x) {
        long[] ways = new long[x.length + 1];
        ways[0] = 1;
        for (int i = 1; i <= x.length; i++) {
            boolean[] used = new boolean[5000];
            for (int j = i - 1; j >= 0 && !used[x[j]]; j--) {
                used[x[j]] = true;
                ways[i] += ways[j];
            }
            ways[i] %= MOD;
        }
        return ways[x.length];
    }

    static long power(long base, long exponent) {
        long result = 1;
        for (; exponent > 0; exponent--) result = result * base % MOD;
        return result;
    }

    static void check(int[] x, long want) throws Exception {
        guard(x);
        if (x.length > longest) return;
        StringBuilder in = new StringBuilder().append(x.length).append('\n');
        for (int v : x) in.append(v).append(' ');
        String got = run(in.append('\n').toString()).trim();
        if (!got.equals("" + want)) {
            String shown = x.length > 30 ? "n = " + x.length : Arrays.toString(x);
            throw new AssertionError(shown + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void example(long want, int... x) throws Exception {
        guard(x);
        if (plain(x) != want) throw new IllegalStateException("bad expected value");
        check(x, want);
    }

    public static void main(String[] args) throws Exception {
        if (has("ways")) longest = 14;
        if (has("fillTable")) longest = 2_000;
        try {
            check(new int[0], 1);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[] {0}, 1);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[] {1_000_000_001}, 1);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            example(5, 1, 2);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[200_001], 0);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }

        // Examples, dry runs and edge cases of the page
        example(6, 1, 2, 1, 3);
        example(12, 2, 5, 2, 2, 7, 5);
        example(1, 8);
        example(1, 5, 5, 5, 5);
        example(16, 1, 2, 3, 4, 5);
        example(4, 1, 2, 2, 1);
        example(2, 1_000_000_000, 1);
        // The second stored official test
        example(192, 3, 6, 8, 8, 7, 4, 1, 3, 10, 3);
        // A difference of remainders that is negative
        int[] twice = new int[80];
        for (int i = 0; i < 80; i++) twice[i] = 1 + i % 40;
        if (table(twice) != 254_214_756) throw new IllegalStateException("bad expected value");
        check(twice, 254_214_756);

        Random random = new Random(3190);
        for (int round = 0; round < 1500; round++) {
            int n = 1 + random.nextInt(12);
            int most = new int[] {2, 4, 12, 1_000_000_000}[round % 4];
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = most - random.nextInt(Math.min(most, 1000));
            check(x, plain(x));
        }
        for (int n : new int[] {33, 64, 300, 2000, 6000}) {
            for (int most : new int[] {3, 60, 700, 4999}) {
                int[] x = new int[n];
                for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
                check(x, table(x));
            }
        }
        // Large arrays with a known answer
        int n = 200_000;
        int[] different = new int[n], same = new int[n], blocks = new int[n];
        for (int i = 0; i < n; i++) {
            different[i] = 1_000_000_000 - i;
            same[i] = 1_000_000_000;
            // Blocks of 100: 1..100, then 100..1, and so on. Between two blocks the same value stands on both
            // sides, so there must be a cut, and each block can be cut in 2^99 ways.
            int k = i % 100;
            blocks[i] = 65_536 * (i / 100 % 2 == 0 ? k + 1 : 100 - k);
        }
        check(different, power(2, n - 1));
        check(same, 1);
        check(blocks, power(2, 99L * (n / 100)));
        System.out.println("PASS " + cases + " cases");
    }
}
