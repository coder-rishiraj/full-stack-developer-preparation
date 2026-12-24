import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Next Prime page (run by `npm run problems:verify`).
 * Small numbers are compared with a sieve. Large numbers are compared with BigInteger.nextProbablePrime, which shares
 * no code with the page, and with the stored official answers.
 * Slow rung: the program that tries every number below the candidate (method "hasNoDivisor") only gets n up to 100,000.
 */
class Tests {
    static int cases = 0;
    static long largest = 1_000_000_000_000L;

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

    static void guard(long... n) {
        if (n.length < 1 || n.length > 20) throw new IllegalStateException("bad t: " + n.length);
        for (long v : n) if (v < 1 || v > 1_000_000_000_000L) throw new IllegalStateException("bad n: " + v);
    }

    /** n and the expected answers. Numbers that are too large for a slow program are left out. */
    static void compare(long[] n, long[] want) throws Exception {
        guard(n);
        StringBuilder in = new StringBuilder();
        long[] asked = new long[n.length];
        int size = 0;
        for (int i = 0; i < n.length; i++) {
            if (n[i] > largest) continue;
            in.append(n[i]).append('\n');
            asked[size++] = i;
        }
        if (size == 0) return;
        String[] got = run(size + "\n" + in).trim().split("\\s+");
        if (got.length != size) throw new AssertionError("expected " + size + " lines, got " + got.length);
        for (int i = 0; i < size; i++) {
            int at = (int) asked[i];
            if (!got[i].equals("" + want[at])) {
                throw new AssertionError("n = " + n[at] + ": expected " + want[at] + " but got " + got[i]);
            }
        }
        cases++;
    }

    static void check(long... n) throws Exception {
        guard(n);
        long[] want = new long[n.length];
        for (int i = 0; i < n.length; i++) want[i] = java.math.BigInteger.valueOf(n[i]).nextProbablePrime().longValueExact();
        compare(n, want);
    }

    static void pair(long n, long want) throws Exception {
        if (java.math.BigInteger.valueOf(n).nextProbablePrime().longValueExact() != want) throw new IllegalStateException("bad expected value");
        compare(new long[] {n}, new long[] {want});
    }

    static void refuse(long... n) throws Exception {
        try {
            check(n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        if (has("hasNoDivisor")) largest = 100_000;
        refuse();
        refuse(0);
        refuse(1_000_000_000_001L);
        refuse(new long[21]);

        // Examples, dry runs and edge cases of the page
        compare(new long[] {1, 2, 3, 42, 1337}, new long[] {2, 3, 5, 43, 1361});
        compare(new long[] {23, 24, 48, 113, 168}, new long[] {29, 29, 53, 127, 173});
        pair(1, 2);
        pair(2, 3);
        pair(7, 11);
        pair(24, 29);
        pair(120, 127);
        pair(1_000_000_000_000L, 1_000_000_000_039L);
        pair(738_832_927_927L, 738_832_928_467L);           // the largest gap below 10^12
        pair(999_966_000_288L, 999_966_000_317L);           // the candidate 999983 * 999983 comes first
        pair(2_147_483_647L, 2_147_483_659L);
        pair(3_215_031_750L, 3_215_031_767L);               // 3215031751 fools the bases 2, 3, 5 and 7

        // All n up to 5,000 against a sieve
        boolean[] crossed = new boolean[6_000];
        for (int v = 2; v < 6_000; v++) for (int m = 2 * v; m < 6_000 && !crossed[v]; m += v) crossed[m] = true;
        for (int from = 1; from <= 5_000; from += 20) {
            long[] n = new long[20], want = new long[20];
            for (int i = 0; i < 20; i++) {
                n[i] = from + i;
                int c = from + i + 1;
                while (crossed[c]) c++;
                want[i] = c;
            }
            compare(n, want);
        }
        // Around the squares of primes
        for (int p : new int[] {31, 311, 997, 7919, 46_337, 46_349, 99_991, 999_979}) {
            long s = (long) p * p;
            check(s - 2, s - 1, s, s + 1);
        }
        Random random = new Random(3396);
        for (int round = 0; round < 12; round++) {
            long[] n = new long[20];
            for (int i = 0; i < 20; i++) n[i] = 1 + (random.nextLong() >>> 1) % (round < 4 ? 100_000 : round < 8 ? 20_000_000_000L : 1_000_000_000_000L);
            check(n);
        }
        long[] worst = new long[20];
        for (int i = 0; i < 20; i++) worst[i] = 738_832_927_927L + i;
        check(worst);
        for (int i = 0; i < 20; i++) worst[i] = 1_000_000_000_000L - i;
        check(worst);
        System.out.println("PASS " + cases + " cases");
    }
}
