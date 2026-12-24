import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.BitSet;
import java.util.Random;
import java.util.TreeMap;

/**
 * Tests for every "public class Main" on the Number of Subset Xors page (run by `npm run problems:verify`).
 * The reference computes the rank with columns instead of rows. For n up to 12 it is itself compared with the set of
 * all subset xors.
 * Slow rungs: the program that tries all subsets (method "takeOrSkip") gets inputs up to n = 18, the one that keeps all
 * values (method "doubleTheSet") gets inputs with at most 2^18 different values. All others get every input, also
 * n = 200,000 with 2^30 values.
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

    /** The rank, computed with columns instead of rows: one long bit list per bit position. */
    static int columnRank(int[] x) {
        BitSet[] column = new BitSet[30];
        for (int b = 0; b < 30; b++) {
            column[b] = new BitSet(x.length);
            for (int i = 0; i < x.length; i++) if ((x[i] >> b & 1) == 1) column[b].set(i);
        }
        int rank = 0;
        for (int b = 0; b < 30; b++) {
            int first = column[b].nextSetBit(0);
            if (first < 0) continue;
            rank++;
            for (int c = b + 1; c < 30; c++) if (column[c].get(first)) column[c].xor(column[b]);
        }
        return rank;
    }

    static int reference(int[] x) {
        return 1 << columnRank(x);
    }

    static void check(int[] x) throws Exception {
        validate(x);
        int want = reference(x);
        if (x.length <= 12 && plain(x).size() != want) throw new IllegalStateException("the reference is wrong");
        if (allSubsets && x.length > 18) return;
        if (allValues && want > 1 << 18) return;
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
            if (m.getName().equals("doubleTheSet")) allValues = true;
        }
        refuse();
        refuse(-1);
        refuse(1_000_000_001);
        refuse(new int[200_001]);

        // Examples, dry runs and edge cases of the page
        expect(4, 3, 6, 5);
        expect(8, 6, 3, 5, 9);
        expect(8, 1, 2, 4);
        expect(2, 5);
        expect(1, 0);
        expect(1, 0, 0, 0);
        expect(2, 5, 5, 5, 0);
        expect(4, 1_000_000_000, 999_999_999, 1_000_000_000 ^ 999_999_999);

        Random random = new Random(3211);
        for (int round = 0; round < 1500; round++) {
            int bits = 1 + random.nextInt(30), n = 1 + random.nextInt(11);
            check(random(random, n, Math.min(1_000_000_000, (1 << bits) - 1)));
            check(spanned(random, n, 1 + random.nextInt(5)));
        }
        check(random(random, 18, 1_000_000_000));
        check(random(random, 5000, 65_535));

        int n = 200_000;
        check(random(random, n, 1_000_000_000));
        check(spanned(random, n, 12));
        check(new int[n]);
        int[] single = new int[n];
        for (int i = 0; i < n; i++) single[i] = 1 << i % 30;
        if (reference(single) != 1_073_741_824) throw new IllegalStateException("the reference is wrong");
        check(single);
        System.out.println("PASS " + cases + " cases");
    }
}
