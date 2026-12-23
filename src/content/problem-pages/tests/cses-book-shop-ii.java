import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Book Shop II page (run by `npm run problems:verify`).
 * Small inputs are compared with an odometer over all numbers of copies, medium ones with a table of
 * the lowest price for exactly p pages. Large inputs with equal prices are compared with "most pages
 * first", which is right if all prices are equal.
 * Slow rungs: the plain recursion (method "buy") only gets inputs with at most 5,000 combinations of
 * copies. Single copies (method "addCopy") only get inputs with (all copies) * x up to 2 * 10^7.
 */
class Tests {
    static int cases = 0;
    static long maxCombinations = Long.MAX_VALUE, maxPasses = Long.MAX_VALUE;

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

    static long combinations(int[] copies) {
        long all = 1;
        for (int k : copies) all = Math.min(1L << 40, all * (k + 1));
        return all;
    }

    static int odometer(int x, int[] h, int[] s, int[] k) {
        int[] c = new int[h.length];
        int best = 0;
        while (true) {
            int cost = 0, sum = 0;
            for (int i = 0; i < c.length; i++) {
                cost += c[i] * h[i];
                sum += c[i] * s[i];
            }
            if (cost <= x) best = Math.max(best, sum);
            int i = 0;
            while (i < c.length && c[i] == k[i]) c[i++] = 0;
            if (i == c.length) return best;
            c[i]++;
        }
    }

    static int byPages(int x, int[] h, int[] s, int[] k) {
        int total = 0;
        for (int i = 0; i < h.length; i++) total += s[i] * k[i];
        int[] cheapest = new int[total + 1];
        Arrays.fill(cheapest, 1_000_000_000);
        cheapest[0] = 0;
        for (int i = 0; i < h.length; i++) {
            for (int p = total; p > 0; p--) {
                for (int c = 1; c <= k[i] && c * s[i] <= p; c++) {
                    cheapest[p] = Math.min(cheapest[p], cheapest[p - c * s[i]] + c * h[i]);
                }
            }
        }
        while (cheapest[total] > x) total--;
        return total;
    }

    static void check(int want, int x, int[] h, int[] s, int[] k) throws Exception {
        int n = h.length;
        boolean ok = n >= 1 && n <= 100 && s.length == n && k.length == n && x >= 1 && x <= 100_000;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(x).append('\n');
        for (int[] row : new int[][] {h, s, k}) {
            for (int v : row) {
                ok &= v >= 1 && v <= 1000;
                in.append(v).append(' ');
            }
            in.append('\n');
        }
        if (!ok) throw new IllegalStateException("invalid case");
        long all = Arrays.stream(k).asLongStream().sum();
        if (combinations(k) > maxCombinations || all * x > maxPasses) return;
        String got = run(in.toString()).trim();
        if (!got.equals("" + want)) {
            String shown = n > 20 ? "n = " + n + ", x = " + x : in.toString();
            throw new AssertionError(shown + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static int[] row(int... values) {
        return values;
    }

    static int[] filled(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    /** Checks an expected value that was written by hand with a reference, then runs the program. */
    static void expect(int want, int x, int[] h, int[] s, int[] k) throws Exception {
        int reference = combinations(k) <= 100_000 ? odometer(x, h, s, k) : byPages(x, h, s, k);
        if (reference != want) throw new IllegalStateException("bad expected value " + want + ", not " + reference);
        check(want, x, h, s, k);
    }

    static void refuse(int x, int[] h, int[] s, int[] k) throws Exception {
        try {
            check(0, x, h, s, k);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] random(Random random, int n, int max) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = 1 + random.nextInt(max);
        return a;
    }

    /** All prices are p: take the copies with the most pages first. */
    static int samePrice(int x, int p, int[] s, int[] k) {
        int[] all = new int[Arrays.stream(k).sum()];
        for (int i = 0, at = 0; i < s.length; i++) for (int c = 0; c < k[i]; c++) all[at++] = s[i];
        Arrays.sort(all);
        int sum = 0;
        for (int i = all.length - 1, room = x; i >= 0 && room >= p; i--, room -= p) sum += all[i];
        return sum;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("buy")) maxCombinations = 5_000;
            if (m.getName().equals("addCopy")) maxPasses = 20_000_000;
        }
        refuse(0, row(1), row(1), row(1));
        refuse(100_001, row(1), row(1), row(1));
        refuse(5, row(1), row(1), row(0));
        refuse(5, row(1001), row(1), row(1));
        refuse(5, row(1, 2), row(1), row(1));
        refuse(5, filled(101, 1), filled(101, 1), filled(101, 1));

        // Examples, dry runs, edge cases, claimed bugs
        expect(28, 10, row(2, 6, 3), row(8, 5, 4), row(3, 5, 2));
        expect(40, 20, row(2), row(8), row(5));
        expect(0, 1, row(892), row(1), row(646));
        expect(21, 10, row(3), row(7), row(1000));
        expect(9, 5, row(5), row(9), row(2));
        expect(13, 10, row(4, 8, 5, 3), row(5, 12, 8, 1), row(1, 1, 1, 1));
        expect(12, 6, row(4, 3), row(9, 6), row(1, 2));
        expect(1000, 1000, row(1000), row(1000), row(1000));
        expect(0, 999, row(1000), row(1000), row(1000));
        // Every number of copies from 1 to 70, with money for exactly k, fewer and more
        for (int k = 1; k <= 70; k++) {
            for (int c = Math.max(1, k - 3); c <= k + 3; c++) expect(7 * Math.min(c, k), 3 * c, row(3), row(7), row(k));
        }

        Random random = new Random(35);
        for (int t = 0; t < 2000; t++) {
            int n = 1 + random.nextInt(4), top = t % 2 == 0 ? 9 : 4;
            int[] h = random(random, n, top), s = random(random, n, 9), k = random(random, n, 6);
            int x = 1 + random.nextInt(40);
            check(odometer(x, h, s, k), x, h, s, k);
        }
        for (int t = 0; t < 40; t++) {
            int n = 5 + random.nextInt(15);
            int[] h = random(random, n, 60), s = random(random, n, 12), k = random(random, n, 25);
            int x = 1 + random.nextInt(4000);
            check(byPages(x, h, s, k), x, h, s, k);
        }
        // Largest sizes
        check(100_000_000, 100_000, filled(100, 1), filled(100, 1000), filled(100, 1000));
        check(100_000, 100_000, filled(100, 1000), filled(100, 1000), filled(100, 1000));
        for (int p : new int[] {1, 2, 7, 999}) {
            int[] s = random(random, 100, 1000), k = random(random, 100, 1000);
            check(samePrice(100_000, p, s, k), 100_000, filled(100, p), s, k);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
