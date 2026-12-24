import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Maximum Xor Subarray page (run by `npm run problems:verify`).
 * The reference sorts the prefix xors and splits the sorted ranges by bits; for n up to 300 it is itself compared
 * with a plain loop over all subarrays. It shares no code with the page.
 * Slow rungs: the program that starts each subarray anew (method "xorOf") gets inputs up to n = 300, the one with a
 * running xor (method "extendEachStart") up to n = 20,000. All others get every input, also n = 200,000.
 */
class Tests {
    static int cases = 0;
    static int largest = 200_000;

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

    static void compare(String input, long[] want) throws Exception {
        String printed = run(input).trim();
        String[] got = printed.isEmpty() ? new String[0] : printed.split("\\s+");
        if (got.length != want.length) {
            throw new AssertionError("expected " + want.length + " numbers, got " + got.length
                    + (input.length() < 500 ? " for\n" + input : ""));
        }
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("number " + (i + 1) + ": expected " + want[i] + " but got " + got[i]
                        + (input.length() < 500 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    static String text(String firstLine, int[] x) {
        StringBuilder in = new StringBuilder(firstLine).append('\n');
        for (int v : x) in.append(v).append(' ');
        return in.append('\n').toString();
    }

    static int[] random(Random random, int n, int most) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = random.nextInt(most + 1);
        return x;
    }
    static void validate(int[] x) {
        if (x.length < 1 || x.length > 200_000) throw new IllegalStateException("bad size: " + x.length);
        for (int v : x) if (v < 0 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
    }

    static int plain(int[] x) {
        int best = 0;
        for (int end = 0; end < x.length; end++) {
            int xor = 0;
            for (int i = end; i >= 0; i--) best = Math.max(best, xor ^= x[i]);
        }
        return best;
    }

    static int reference(int[] x) {
        int[] p = new int[x.length + 1];
        for (int i = 0; i < x.length; i++) p[i + 1] = p[i] ^ x[i];
        Arrays.sort(p);
        return pairs(p, 0, p.length, 0, p.length, 29);
    }

    /** Largest xor of one value of a..b-1 and one of c..d-1; inside each range all bits above bit are equal. */
    static int pairs(int[] p, int a, int b, int c, int d, int bit) {
        if (bit < 0) return p[a] ^ p[c];
        int m = split(p, a, b, bit), k = split(p, c, d, bit), best = -1;
        if (m > a && k < d) best = Math.max(best, pairs(p, a, m, k, d, bit - 1));
        if (m < b && k > c && a != c) best = Math.max(best, pairs(p, m, b, c, k, bit - 1));
        if (best >= 0) return best;
        return m > a ? pairs(p, a, m, c, k, bit - 1) : pairs(p, m, b, k, d, bit - 1);
    }

    static int split(int[] p, int a, int b, int bit) {
        while (a < b) {
            int m = (a + b) / 2;
            if ((p[m] >> bit & 1) == 1) b = m; else a = m + 1;
        }
        return a;
    }

    static void check(int[] x) throws Exception {
        validate(x);
        int want = reference(x);
        if (x.length <= 300 && plain(x) != want) throw new IllegalStateException("the reference is wrong");
        if (x.length <= largest) compare(text("" + x.length, x), new long[] {want});
    }

    static void refuse(int... x) throws Exception {
        try {
            check(x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void expect(long want, int... x) throws Exception {
        if (reference(x) != want) throw new IllegalStateException("the reference is wrong");
        int before = cases;
        check(x);
        if (cases == before) throw new IllegalStateException("a page case was skipped");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("xorOf")) largest = 300;
            if (m.getName().equals("extendEachStart")) largest = 20_000;
        }
        refuse();
        refuse(-1);
        refuse(1_000_000_001);
        refuse(new int[200_001]);

        // Examples, dry runs and edge cases of the page
        expect(13, 5, 1, 5, 9);
        expect(14, 8, 6, 14);
        expect(7, 7);
        expect(0, 0);
        expect(0, 0, 0, 0);
        expect(6, 6, 6, 6);
        expect(15, 3, 12, 0);
        expect(1_000_000_000, 1_000_000_000, 1_000_000_000);
        expect(1_073_741_823, 536_870_912, 536_870_911);

        Random random = new Random(1655);
        for (int round = 0; round < 1500; round++) {
            int bits = 1 + random.nextInt(30);
            check(random(random, 1 + random.nextInt(12), Math.min(1_000_000_000, (1 << bits) - 1)));
        }
        for (int n : new int[] {100, 300, 2000}) for (int most : new int[] {1, 1000, 1_000_000_000}) check(random(random, n, most));

        int n = 200_000;
        check(random(random, n, 1_000_000_000));
        check(random(random, n, 1000));
        check(new int[n]);
        int[] same = new int[n], gray = new int[n], falling = new int[n];
        for (int i = 0; i < n; i++) {
            same[i] = 1_000_000_000;
            gray[i] = Integer.lowestOneBit(i + 1) << 12;    // the prefix xors are all different
            falling[i] = 1 << (n - 1 - i) % 30;
        }
        check(same);
        check(gray);
        check(falling);
        System.out.println("PASS " + cases + " cases");
    }
}
