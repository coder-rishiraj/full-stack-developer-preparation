import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * Tests for every "public class Main" on the K Subset Xors page (run by `npm run problems:verify`).
 * The reference walks through the bits from the highest to the lowest and asks before each step whether some subset xor
 * begins with these bits; the number of copies comes from a rank computed with columns. For n up to 12 it is itself
 * compared with the sorted list of all subsets.
 * Slow rungs: the program that lists all subsets (method "allSubsets") gets inputs up to n = 20, the one that counts all
 * different values (method "countSubsets") gets inputs with n * 2^rank up to 2 million. All others get every input,
 * also n = k = 200,000.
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

    static long[] reference(int[] x, int k) {
        long copies = 1L << Math.min(40, x.length - columnRank(x));
        long[] out = new long[k];
        walk(lowBases(x), 0, 30, out, 0, copies);
        return out;
    }

    /** Writes all subset xors that begin with prefix, in increasing order; returns the new fill level. */
    static int walk(int[][] low, int prefix, int b, long[] out, int size, long copies) {
        if (size == out.length) return size;
        if (b < 30 && !reachable(low[b], prefix)) return size;
        if (b == 0) {
            for (long c = 0; c < copies && size < out.length; c++) out[size++] = prefix;
            return size;
        }
        size = walk(low, 2 * prefix, b - 1, out, size, copies);
        return walk(low, 2 * prefix + 1, b - 1, out, size, copies);
    }

    static void check(int[] x, int k) throws Exception {
        int n = x.length;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad size: " + n);
        if (k < 1 || k > 200_000 || n < 18 && k > 1 << n) throw new IllegalStateException("bad k: " + k);
        for (int v : x) if (v < 0 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        long[] want = reference(x, k);
        if (n <= 12) {
            int size = 0;
            for (Map.Entry<Integer, Integer> e : plain(x).entrySet()) {
                for (int c = 0; c < e.getValue() && size < k; c++) {
                    if (want[size++] != e.getKey()) throw new IllegalStateException("the reference is wrong");
                }
            }
        }
        if (allSubsets && n > 20) return;
        if (allValues && (long) n << columnRank(x) > 2_000_000) return;
        compare(text(n + " " + k, x), want);
    }

    static void expect(int[] x, long... want) throws Exception {
        if (!Arrays.equals(reference(x, want.length), want)) throw new IllegalStateException("bad expected values");
        int before = cases;
        check(x, want.length);
        if (cases == before) throw new IllegalStateException("a page case was skipped");
    }

    static void refuse(int k, int... x) throws Exception {
        try {
            check(x, k);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** n random subset xors of a few seeds below 2^29, so the rank is at most seeds. */
    static int[] spanned(Random random, int n, int seeds) {
        int[] seed = random(random, seeds, (1 << 29) - 1), x = new int[n];
        for (int i = 0; i < n; i++) for (int s : seed) if (random.nextBoolean()) x[i] ^= s;
        return x;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("allSubsets")) allSubsets = true;
            if (m.getName().equals("countSubsets")) allValues = true;
        }
        refuse(1);
        refuse(5, 1, 2);                                    // only 4 subsets
        refuse(0, 1);
        refuse(1, -1);
        refuse(1, 1_000_000_001);
        refuse(200_001, new int[30]);

        // Examples, dry runs and edge cases of the page
        expect(new int[] {3, 5, 14, 8}, 0, 0, 3, 3, 5, 5, 6, 6, 8);
        expect(new int[] {3, 5, 14, 8}, 0, 0, 3, 3, 5, 5, 6, 6, 8, 8, 11, 11, 13, 13, 14, 14);
        expect(new int[] {6, 5}, 0, 3, 5, 6);
        expect(new int[] {7}, 0);
        expect(new int[] {7}, 0, 7);
        expect(new int[] {0}, 0, 0);
        expect(new int[] {4, 4, 4}, 0, 0, 0, 0, 4, 4, 4, 4);
        expect(new int[] {4, 4, 4}, 0, 0, 0, 0, 4, 4);
        expect(new int[] {1, 2, 4}, 0, 1, 2, 3, 4, 5, 6, 7);
        expect(new int[] {1_000_000_000, 999_999_999}, 0, 1023, 999_999_999, 1_000_000_000);

        Random random = new Random(3192);
        for (int round = 0; round < 700; round++) {
            int bits = 1 + random.nextInt(30), n = 1 + random.nextInt(11);
            check(random(random, n, Math.min(1_000_000_000, (1 << bits) - 1)), 1 + random.nextInt(1 << n));
            check(spanned(random, n, 1 + random.nextInt(5)), 1 << n);
        }
        check(random(random, 17, 1_000_000_000), 1 << 17);
        for (int extra = 15; extra <= 20; extra++) check(spanned(random, 5 + extra, 5), 200_000);
        check(new int[40], 200_000);

        int n = 200_000;
        check(random(random, n, 1_000_000_000), n);
        check(spanned(random, 26, 26), n);
        check(random(random, 30, 1_000_000_000), n);
        check(spanned(random, n, 12), n);
        int[] single = new int[30];
        for (int i = 0; i < 30; i++) single[i] = 1 << 29 - i;
        check(single, n);
        System.out.println("PASS " + cases + " cases");
    }
}
