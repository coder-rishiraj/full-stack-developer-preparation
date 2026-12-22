import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.TreeMap;

/**
 * Tests for every "public class Main" on the Meet in the Middle page (run by `npm run problems:verify`).
 * Expected values come from an independent method: a map from sum to number of subsets, built
 * number by number (small n or small numbers only), and from binomial coefficients for equal numbers.
 * Slow rungs: the one that tries all masks (method "countMasks") gets n up to 16. The pruned search
 * (method "countPruned") visits at least one call per counted subset, so it gets n = 40 only when
 * the answer is small and the case is marked as easy for it.
 */
class Tests {
    static int cases = 0;
    static boolean masks = false, pruned = false;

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
        return buf.toString("US-ASCII").trim();
    }

    static long brute(long x, long[] t) {
        TreeMap<Long, Long> ways = new TreeMap<>();
        ways.put(0L, 1L);
        for (long v : t) {
            TreeMap<Long, Long> next = new TreeMap<>(ways);
            ways.forEach((sum, count) -> {
                if (sum + v <= x) next.merge(sum + v, count, Long::sum);
            });
            ways = next;
        }
        return ways.getOrDefault(x, 0L);
    }

    static long choose(int n, int k) {
        BigInteger c = BigInteger.ONE;
        for (int i = 1; i <= k; i++) c = c.multiply(BigInteger.valueOf(n - k + i)).divide(BigInteger.valueOf(i));
        return c.longValueExact();
    }

    static void check(long want, boolean easyToPrune, long x, long... t) throws Exception {
        boolean valid = t.length >= 1 && t.length <= 40 && x >= 1 && x <= 1_000_000_000;
        for (long v : t) valid &= v >= 1 && v <= 1_000_000_000;
        if (!valid) throw new IllegalStateException("bad test case: x = " + x + ", t = " + Arrays.toString(t));
        if (masks && t.length > 16) return;
        if (pruned && t.length > 20 && !easyToPrune) return;
        StringBuilder input = new StringBuilder().append(t.length).append(' ').append(x).append('\n');
        for (long v : t) input.append(v).append(' ');
        String got = run(input.append('\n').toString());
        if (!got.equals(Long.toString(want))) {
            throw new AssertionError("x = " + x + ", t = " + Arrays.toString(t) + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(long want, long x, long... t) throws Exception {
        if (brute(x, t) != want) throw new IllegalStateException("bad expected value " + want + " for x = " + x + ", t = " + Arrays.toString(t));
        check(want, false, x, t);
    }

    static void refuse(long x, long... t) throws Exception {
        try {
            check(0, true, x, t);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: x = " + x + ", t = " + Arrays.toString(t));
    }

    static long[] same(int n, long v) {
        long[] t = new long[n];
        Arrays.fill(t, v);
        return t;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("countMasks")) masks = true;
            if (m.getName().equals("countPruned")) pruned = true;
        }
        refuse(0, 1);
        refuse(1_000_000_001, 1);
        refuse(5);
        refuse(5, 0);
        refuse(5, 1_000_000_001);
        refuse(1, same(41, 1));

        // Examples, dry runs, edge cases and traces on the page
        expect(3, 5, 1, 2, 3, 2);
        expect(1, 1, 1);
        expect(0, 3, 5);
        expect(0, 100, 1, 2, 3, 2);
        expect(1, 8, 1, 2, 3, 2);
        expect(6, 2, 1, 1, 1, 1);
        expect(6, 4, 2, 2, 2, 2);
        expect(1, 1_000_000_000, 1_000_000_000);
        expect(3, 1_000_000_000, 1_000_000_000, 1_000_000_000, 1_000_000_000);
        expect(6, 1_000_000_000, 500_000_000, 500_000_000, 500_000_000, 500_000_000);
        // Sums far above the int range must not wrap around to x
        check(0, true, 705_032_704, 1_000_000_000, 1_000_000_000, 1_000_000_000, 1_000_000_000, 1_000_000_000);

        // n = 40
        check(choose(40, 20), false, 20, same(40, 1));
        check(choose(40, 20), false, 1_000_000_000, same(40, 50_000_000));
        check(choose(40, 6), false, 6, same(40, 1));
        check(1, true, 40, same(40, 1));
        check(40, true, 1_000_000_000, same(40, 1_000_000_000));
        long[] mixed = new long[40];
        for (int i = 0; i < 40; i++) mixed[i] = i + 1;
        check(brute(410, mixed), false, 410, mixed);
        long[] powers = new long[40];
        for (int i = 0; i < 40; i++) powers[i] = 1L << (i % 20);
        check(halves(1_000_000, powers), false, 1_000_000, powers);

        Random random = new Random(19);
        for (int t = 0; t < 400; t++) {
            int n = 1 + random.nextInt(12);
            int max = t % 3 == 0 ? 3 : t % 3 == 1 ? 20 : 1_000_000_000;
            long[] a = random.longs(n, 1, max + 1L).toArray();
            long x = 0;
            for (long v : a) if (random.nextBoolean()) x += v;
            if (x < 1 || x > 1_000_000_000 || t % 7 == 0) x = 1 + random.nextInt(max);
            check(brute(x, a), true, x, a);
        }
        // Large random numbers: a known subset gives x, and the halves have about 2^20 different sums
        long[] big = random.longs(40, 20_000_000, 60_000_000).toArray();
        long x = 0;
        for (int i = 0; i < 40; i += 2) x += big[i];
        if (halves(x, big) < 1) throw new IllegalStateException("the known subset was not found");
        check(halves(x, big), false, x, big);
        System.out.println("PASS " + cases + " cases");
    }

    /** For large sums: the first 20 numbers by binary search in the sorted sums of the last 20. */
    static long halves(long x, long[] t) {
        long[] first = {0}, second = {0};
        for (int i = 0; i < 20; i++) first = doubled(first, t[i]);
        for (int i = 20; i < 40; i++) second = doubled(second, t[i]);
        Arrays.sort(second);
        long ways = 0;
        for (long a : first) ways += below(second, x - a + 1) - below(second, x - a);
        return ways;
    }

    static long[] doubled(long[] s, long v) {
        long[] d = Arrays.copyOf(s, 2 * s.length);
        for (int i = 0; i < s.length; i++) d[s.length + i] = s[i] + v;
        return d;
    }

    static int below(long[] sorted, long v) {
        int low = 0, high = sorted.length;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (sorted[mid] < v) low = mid + 1;
            else high = mid;
        }
        return low;
    }
}
