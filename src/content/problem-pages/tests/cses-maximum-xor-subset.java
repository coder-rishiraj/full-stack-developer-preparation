import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.TreeMap;

/**
 * Tests for every "public class Main" on the Maximum Xor Subset page (run by `npm run problems:verify`).
 * The reference builds the answer bit by bit and asks each time whether the bits so far can be reached; it works with
 * the lowest bits, the page with the highest ones. For n up to 12 it is itself compared with all subsets.
 * Slow rungs: the program that tries all subsets (method "takeOrSkip") gets inputs up to n = 20, the one that keeps all
 * values (method "reachable") gets inputs with n * 2^(number of used bits) up to 3 million. All others get every
 * input, also n = 200,000.
 */
class Tests {
    static int cases = 0;
    static boolean allSubsets, allValues;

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

    static TreeMap<Integer, Integer> plain(int[] x) {
        TreeMap<Integer, Integer> counts = new TreeMap<>();
        for (int mask = 0; mask < 1 << x.length; mask++) {
            int xor = 0;
            for (int i = 0; i < x.length; i++) if ((mask >> i & 1) == 1) xor ^= x[i];
            counts.merge(xor, 1, Integer::sum);
        }
        return counts;
    }

    /** low[b] spans all numbers x >> b. Its numbers have different LOWEST bits; the page uses the highest ones. */
    static int[][] lowBases(int[] x) {
        int[][] low = new int[30][32];
        for (int b = 0; b < 30; b++) {
            for (int v : x) {
                int rest = v >> b;
                while (rest != 0) {
                    int place = Integer.numberOfTrailingZeros(rest);
                    if (low[b][place] == 0) {
                        low[b][place] = rest;
                        break;
                    }
                    rest ^= low[b][place];
                }
            }
        }
        return low;
    }

    static boolean reachable(int[] low, int value) {
        while (value != 0) {
            int place = Integer.numberOfTrailingZeros(value);
            if (low[place] == 0) return false;
            value ^= low[place];
        }
        return true;
    }

    static int reference(int[] x) {
        int[][] low = lowBases(x);
        int best = 0;
        for (int b = 29; b >= 0; b--) best = reachable(low[b], 2 * best + 1) ? 2 * best + 1 : 2 * best;
        return best;
    }

    static void check(int[] x) throws Exception {
        validate(x);
        int want = reference(x), all = 0;
        for (int v : x) all |= v;
        if (x.length <= 12 && plain(x).lastKey() != want) throw new IllegalStateException("the reference is wrong");
        if (allSubsets && x.length > 20) return;
        if (allValues && Math.min(x.length, 30) > 20) return;
        if (allValues && (long) x.length << Math.min(x.length, Integer.bitCount(all)) > 3_000_000) return;
        compare(text("" + x.length, x), new long[] {want});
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

    /** n random subset xors of a few seeds below 2^29, so the rank is at most seeds. */
    static int[] spanned(Random random, int n, int seeds) {
        int[] seed = random(random, seeds, (1 << 29) - 1), x = new int[n];
        for (int i = 0; i < n; i++) for (int s : seed) if (random.nextBoolean()) x[i] ^= s;
        return x;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("takeOrSkip")) allSubsets = true;
            if (m.getName().equals("reachable")) allValues = true;
        }
        refuse();
        refuse(-1);
        refuse(1_000_000_001);
        refuse(new int[200_001]);

        // Examples, dry runs and edge cases of the page
        expect(13, 1, 6, 12, 6);
        expect(14, 9, 14, 7);
        expect(7, 5, 1, 2);
        expect(5, 5);
        expect(0, 0);
        expect(0, 0, 0);
        expect(9, 9, 9, 9);
        expect(7, 7, 6, 4);
        expect(1_000_000_000, 1_000_000_000);
        expect(1_073_741_823, 536_870_912, 536_870_911);

        Random random = new Random(3191);
        for (int round = 0; round < 1500; round++) {
            int bits = 1 + random.nextInt(30), n = 1 + random.nextInt(11);
            check(random(random, n, Math.min(1_000_000_000, (1 << bits) - 1)));
            check(spanned(random, n, 1 + random.nextInt(5)));
        }
        check(random(random, 20, 1_000_000_000));

        int n = 200_000;
        check(random(random, n, 1_000_000_000));
        check(spanned(random, n, 12));
        check(new int[n]);
        int[] single = new int[n], late = new int[n];
        for (int i = 0; i < n; i++) {
            single[i] = 1 << i % 30;
            late[i] = i < n - 30 ? 536_870_911 : 1 << n - 1 - i;    // the useful numbers come last
        }
        check(single);
        check(late);
        System.out.println("PASS " + cases + " cases");
    }
}
