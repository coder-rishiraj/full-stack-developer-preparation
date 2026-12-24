import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Counting Coprime Pairs page (run by `npm run problems:verify`).
 * Small lists are compared with a count that looks for a common divisor by trying 2, 3, 4, ... for each pair.
 * Large lists have an answer that follows from how they are built, or from a separate count over small values.
 * Slow rung: the program that computes the gcd of all pairs (method "gcd") only gets lists with at most
 * 3,000 numbers. All other programs also get n = 100,000.
 * The programs with a fixed table of 1,000,001 places need some milliseconds per run, so there are 60 random lists,
 * and each list is long enough to contain many different pairs.
 */
class Tests {
    static int cases = 0;
    static int mostNumbers = 100_000;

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
        if (x.length < 1 || x.length > 100_000) throw new IllegalStateException("bad n: " + x.length);
        for (int v : x) if (v < 1 || v > 1_000_000) throw new IllegalStateException("bad number: " + v);
    }

    /** Tries the common divisors 2, 3, 4, ... of each pair. */
    static long plain(int[] x) {
        long pairs = 0;
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < i; j++) {
                boolean coprime = true;
                for (int d = 2; d <= Math.min(x[i], x[j]) && coprime; d++) coprime = x[i] % d != 0 || x[j] % d != 0;
                if (coprime) pairs++;
            }
        }
        return pairs;
    }

    static void compare(int[] x, long want) throws Exception {
        guard(x);
        if (x.length > mostNumbers) return;
        StringBuilder in = new StringBuilder().append(x.length).append('\n');
        for (int v : x) in.append(v).append(' ');
        String got = run(in.append('\n').toString()).trim();
        if (!got.equals("" + want)) throw new AssertionError("n = " + x.length + ": expected " + want + " but got " + got);
        cases++;
    }

    static void check(long want, int... x) throws Exception {
        guard(x);
        if (plain(x) != want) throw new IllegalStateException("bad expected value: " + want);
        compare(x, want);
    }

    static void refuse(int... x) throws Exception {
        try {
            compare(x, 0);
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

    public static void main(String[] args) throws Exception {
        if (has("gcd")) mostNumbers = 3_000;
        refuse();
        refuse(1, 0);
        refuse(1, 1_000_001);
        refuse(new int[100_001]);

        // Examples, dry runs and edge cases of the page
        check(19, 5, 4, 20, 1, 16, 17, 5, 15);
        check(4, 6, 12, 10, 15, 7);
        check(0, 7);
        check(0, 1);
        check(1, 1, 1);
        check(6, 1, 1, 1, 1);
        check(0, 5, 5, 5);
        check(0, 2, 4, 6, 8);
        check(1, 4, 9);
        check(1, 1_000_000, 999_999);
        check(0, 1_000_000, 1_000_000);
        check(2, 1_000_000, 999_983, 999_983);
        check(0, 510_510, 510_510 / 17 * 19, 30);
        // The first stored official test: 1..100
        int[] first = new int[100];
        for (int i = 0; i < 100; i++) first[i] = i + 1;
        check(3043, first);

        Random random = new Random(2417);
        for (int round = 0; round < 60; round++) {
            int n = 1 + random.nextInt(round % 3 == 0 ? 12 : 120), most = new int[] {6, 30, 400, 1500}[round % 4];
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
            compare(x, plain(x));
        }

        // Large lists
        int n = 100_000;
        compare(filled(n, 1), 4_999_950_000L);
        compare(filled(n, 1_000_000), 0);
        compare(filled(3_000, 1), 4_498_500);
        compare(filled(3_000, 30_030), 0);
        int[] half = filled(n, 510_510);                    // 7 different primes; the other half has none of them
        for (int i = 0; i < n / 2; i++) half[i] = 361;      // 19 * 19
        compare(half, 2_500_000_000L);
        int[] small = new int[n];                           // values 1..60 with a factor that adds no new prime
        long[] table = new long[61];
        for (int i = 0; i < n; i++) {
            int v = 1 + random.nextInt(60);
            table[v]++;
            small[i] = v;
            while (v > 1 && (long) small[i] * v <= 1_000_000 && random.nextBoolean()) small[i] *= v;
        }
        long want = table[1] * (table[1] - 1) / 2;
        for (int a = 1; a <= 60; a++) for (int b = a + 1; b <= 60; b++) if (plain(new int[] {a, b}) == 1) want += table[a] * table[b];
        compare(small, want);
        System.out.println("PASS " + cases + " cases");
    }
}
