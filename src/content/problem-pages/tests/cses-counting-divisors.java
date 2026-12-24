import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Counting Divisors page (run by `npm run problems:verify`).
 * The reference adds every product a * b <= 10^6 to a table of ordered pairs; small values are checked again by
 * testing every divisor. Slow rung: the program that tests all numbers up to x (method "tryAll") only gets inputs
 * whose values add up to at most 300 million. All other programs get every input, also 100,000 times the slowest value.
 */
class Tests {
    static int cases = 0;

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

    /** Compares token by token, so spaces and line ends do not matter. */
    static void compare(String input, String want) throws Exception {
        String[] got = run(input).trim().split("\\s+"), expected = want.trim().split("\\s+");
        if (got.length != expected.length) {
            throw new AssertionError("expected " + expected.length + " tokens, got " + got.length);
        }
        for (int i = 0; i < got.length; i++) {
            if (!got[i].equals(expected[i])) {
                throw new AssertionError("token " + (i + 1) + ": expected " + expected[i] + " but got " + got[i]
                        + (input.length() < 500 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    interface Case {
        void run() throws Exception;
    }

    /** The guard must refuse this case. */
    static void refuse(Case invalid) throws Exception {
        try {
            invalid.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static final int MAX = 1_000_000;
    static final int[] PAIRS = new int[MAX + 1];
    static boolean slow;

    static void check(int... x) throws Exception {
        if (x.length < 1 || x.length > 100_000) throw new IllegalStateException("bad size: " + x.length);
        long steps = 0;
        StringBuilder in = new StringBuilder().append(x.length).append('\n'), want = new StringBuilder();
        for (int v : x) {
            if (v < 1 || v > MAX) throw new IllegalStateException("bad value: " + v);
            steps += v;
            in.append(v).append('\n');
            want.append(PAIRS[v]).append('\n');
        }
        if (slow && steps > 300_000_000) return;
        compare(in.toString(), want.toString());
    }

    static void expect(int x, int divisors) throws Exception {
        if (PAIRS[x] != divisors) throw new IllegalStateException("bad expected value for " + x);
        check(x);
    }

    static int[] filled(int n, int value) {
        int[] x = new int[n];
        java.util.Arrays.fill(x, value);
        return x;
    }

    public static void main(String[] args) throws Exception {
        slow = has("tryAll");
        for (int a = 1; a <= 1000; a++) {
            PAIRS[a * a]++;
            for (int b = a + 1; a * b <= MAX; b++) PAIRS[a * b] += 2;
        }
        for (int v = 1; v <= 3000; v++) {
            int count = 0;
            for (int d = 1; d <= v; d++) if (v % d == 0) count++;
            if (count != PAIRS[v]) throw new IllegalStateException("the reference is wrong for " + v);
        }
        refuse(() -> check());
        refuse(() -> check(0));
        refuse(() -> check(MAX + 1));
        refuse(() -> check(5, -1));

        // Examples, dry runs and edge cases of the page
        check(16, 17, 18);
        check(1, 36, 97, 360);
        expect(18, 6);
        expect(60, 12);
        expect(1, 1);
        expect(2, 2);
        expect(4, 3);
        expect(36, 9);
        expect(999_983, 2);
        expect(1_000_000, 49);
        expect(998_001, 21);
        expect(994_009, 3);
        expect(524_288, 20);
        expect(720_720, 240);
        expect(999_958, 4);
        check(7, 7, 7);

        // Every value up to 3000, all large values near the limit, random values
        int[] all = new int[3000];
        for (int i = 0; i < all.length; i++) all[i] = i + 1;
        check(all);
        int[] last = new int[250];
        for (int i = 0; i < last.length; i++) last[i] = MAX - i;
        check(last);
        Random random = new Random(1713);
        for (int round = 0; round < 40; round++) {
            int[] x = new int[1 + random.nextInt(50)];
            int most = round % 2 == 0 ? 100 : MAX;
            for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(most);
            check(x);
        }
        // Largest inputs: the largest prime again and again, the most divisors, random, every value above 900,000
        check(filled(100_000, 999_983));
        check(filled(100_000, 720_720));
        check(filled(100_000, 1_000_000));
        check(filled(100_000, 1));
        int[] x = new int[100_000], high = new int[100_000];
        for (int i = 0; i < x.length; i++) {
            x[i] = 1 + random.nextInt(MAX);
            high[i] = MAX - i;
        }
        check(x);
        check(high);
        System.out.println("PASS " + cases + " cases");
    }
}
