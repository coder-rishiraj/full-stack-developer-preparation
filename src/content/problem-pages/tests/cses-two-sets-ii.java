import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

/**
 * Tests for every "public class Main" on the Two Sets II page (run by `npm run problems:verify`).
 * The expected values come from a table over the DIFFERENCE of the two sums (every number gets a plus or a
 * minus), computed modulo 2 * (10^9 + 7), so that halving is exact. Up to n = 18 this table is compared
 * with a check of all 2^n selections.
 * Slow rung: the plain recursion (method "count") only gets n up to 24, and larger n with an odd total.
 */
class Tests {
    static final long TWICE = 2 * 1_000_000_007L;
    static final long[] WANT = new long[501];
    static int cases = 0;
    static int limit = 500;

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

    /** ways[d] = plus/minus choices for 1..n with the difference d. By symmetry d >= 0 is enough. */
    static void fillWanted() {
        long[] ways = new long[500 * 501 / 2 + 502];
        ways[0] = 1;
        int sum = 0;
        for (int n = 1; n <= 500; n++) {
            long[] next = new long[ways.length];
            for (int d = 0; d <= sum + n; d++) {
                next[d] = (ways[Math.abs(d - n)] + (d + n <= sum ? ways[d + n] : 0)) % TWICE;
            }
            sum += n;
            ways = next;
            WANT[n] = ways[0] / 2;
        }
    }

    /** Checks every selection, and counts a division only for the selection that contains 1. */
    static long brute(int n) {
        long found = 0;
        int total = n * (n + 1) / 2;
        for (int mask = 1; mask < 1 << n; mask += 2) {
            int sum = 0;
            for (int i = 0; i < n; i++) if ((mask >> i & 1) == 1) sum += i + 1;
            if (2 * sum == total) found++;
        }
        return found;
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > 500) throw new IllegalStateException("bad n: " + n);
        if (n > limit && n * (n + 1) / 2 % 2 == 0) return;
        String want = "" + WANT[n], got = run(n + "\n").trim();
        if (!got.equals(want)) throw new AssertionError("n = " + n + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(int n, long want) throws Exception {
        if (WANT[n] != want) throw new IllegalStateException("bad expected value for " + n + ": " + WANT[n]);
        check(n);
    }

    static void refuse(int n) throws Exception {
        try {
            check(n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("count")) limit = 24;
        fillWanted();
        for (int n = 1; n <= 18; n++) {
            if (brute(n) != WANT[n]) throw new IllegalStateException("the reference is wrong for " + n);
        }
        refuse(0);
        refuse(-7);
        refuse(501);

        expect(7, 4);                                       // Example 1 and the dry runs
        expect(5, 0);                                       // Example 2
        expect(4, 1);                                       // the picture of the recursion
        expect(1, 0);
        expect(2, 0);
        expect(3, 1);
        expect(6, 0);
        expect(8, 7);
        expect(10, 0);                                      // the remaining official tests
        expect(69, 0);
        expect(114, 0);
        expect(36, 212681976);
        expect(39, 512776583);                              // first count above the modulus
        expect(40, 915017346);
        for (int n = 1; n <= 130; n++) check(n);
        for (int n = 131; n <= 490; n += 23) check(n);
        expect(498, 0);
        expect(499, 608650075);                             // exact values from big integers
        expect(500, 71857061);
        System.out.println("PASS " + cases + " cases");
    }
}
