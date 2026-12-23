import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Static Range Minimum Queries page (run by `npm run problems:verify`).
 * Small arrays are compared with a plain loop for every possible range. Larger ones are compared with a
 * segment tree, which shares no code with the page.
 * Slow rung: the program that scans every range (method "scan") only gets inputs whose ranges have at most
 * 50 million values together. All others also get n = q = 200,000 with ranges over nearly the whole array.
 */
class Tests {
    static int cases = 0;
    static long mostSteps = Long.MAX_VALUE;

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

    static int plain(int[] x, int a, int b) {
        int best = Integer.MAX_VALUE;
        for (int i = a; i <= b; i++) if (x[i - 1] < best) best = x[i - 1];
        return best;
    }

    static int[] tree(int[] x) {
        int n = x.length;
        int[] t = new int[2 * n];
        for (int i = 0; i < n; i++) t[n + i] = x[i];
        for (int v = n - 1; v > 0; v--) t[v] = Math.min(t[2 * v], t[2 * v + 1]);
        return t;
    }

    static int ask(int[] t, int a, int b) {
        int n = t.length / 2, best = Integer.MAX_VALUE;
        for (int l = a - 1 + n, r = b + n; l < r; l /= 2, r /= 2) {
            if (l % 2 == 1) best = Math.min(best, t[l++]);
            if (r % 2 == 1) best = Math.min(best, t[--r]);
        }
        return best;
    }

    /** ranges = {a, b} pairs. */
    static void check(int[] x, int[][] ranges) throws Exception {
        int n = x.length, q = ranges.length;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        long steps = 0;
        for (int[] g : ranges) {
            if (g[0] < 1 || g[0] > g[1] || g[1] > n) throw new IllegalStateException("bad range: " + Arrays.toString(g));
            steps += g[1] - g[0] + 1;
        }
        if (steps > mostSteps) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int v : x) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : ranges) in.append(g[0]).append(' ').append(g[1]).append('\n');
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != q) throw new AssertionError("expected " + q + " lines, got " + got.length);
        int[] t = tree(x);
        for (int k = 0; k < q; k++) {
            int a = ranges[k][0], b = ranges[k][1], want = ask(t, a, b);
            if (n <= 200 && want != plain(x, a, b)) throw new IllegalStateException("the reference is wrong");
            if (!got[k].equals("" + want)) {
                throw new AssertionError("n = " + n + ", range " + a + ".." + b + ": expected " + want + " but got " + got[k]);
            }
        }
        cases++;
    }

    static void check(int[] x, int[][] ranges, int... expected) throws Exception {
        for (int k = 0; k < ranges.length; k++) {
            if (plain(x, ranges[k][0], ranges[k][1]) != expected[k]) throw new IllegalStateException("bad expected value " + k);
        }
        check(x, ranges);
    }

    static int[][] allRanges(int n) {
        int[][] g = new int[n * (n + 1) / 2][];
        int k = 0;
        for (int a = 1; a <= n; a++) for (int b = a; b <= n; b++) g[k++] = new int[] {a, b};
        return g;
    }

    static void refuse(int[] x, int[][] ranges) throws Exception {
        try {
            check(x, ranges);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("scan")) mostSteps = 50_000_000;
        }
        refuse(new int[] {1, 2}, new int[][] {{2, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 3}});
        refuse(new int[] {1, 2}, new int[][] {{0, 1}});
        refuse(new int[] {0}, new int[][] {{1, 1}});
        refuse(new int[] {1_000_000_001}, new int[][] {{1, 1}});
        refuse(new int[] {1}, new int[0][]);

        // Examples, dry runs and edge cases of the page
        int[] cses = {3, 2, 4, 5, 1, 1, 5, 3};
        check(cses, new int[][] {{2, 4}, {5, 6}, {1, 8}, {3, 3}}, 2, 1, 1, 4);
        check(new int[] {4, 9, 2, 7, 6}, new int[][] {{1, 2}, {4, 5}, {2, 5}}, 4, 6, 2);
        check(new int[] {7}, new int[][] {{1, 1}}, 7);
        check(new int[] {5, 5, 5}, new int[][] {{1, 3}, {2, 3}}, 5, 5);
        check(new int[] {1, 8, 9, 2}, new int[][] {{1, 4}, {2, 4}, {2, 3}}, 1, 2, 8);
        check(new int[] {1_000_000_000, 1_000_000_000}, new int[][] {{1, 2}}, 1_000_000_000);
        // The official tests: every range of a small array, and of 1..31
        check(new int[] {7, 6, 4, 6, 2, 9, 4, 8}, allRanges(8));
        int[] rising = new int[31];
        for (int i = 0; i < 31; i++) rising[i] = i + 1;
        check(rising, allRanges(31));

        // Every range of random arrays of every small length
        Random random = new Random(1647);
        for (int n = 1; n <= 70; n++) {
            for (int most : new int[] {3, 1_000_000_000}) {
                int[] x = new int[n];
                for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
                check(x, allRanges(n));
            }
        }
        // Large inputs: random, rising, falling, all equal; short, random and very long ranges
        for (int n : new int[] {131_071, 131_072, 199_809, 200_000}) {
            int[] x = new int[n];
            int kind = n % 4;
            for (int i = 0; i < n; i++) {
                x[i] = n == 200_000 ? 1 + random.nextInt(1_000_000_000) : kind == 3 ? i + 1 : kind == 1 ? 7 : n - i;
            }
            int[][] shortOnes = new int[200_000][], any = new int[200_000][], longOnes = new int[200_000][];
            for (int k = 0; k < 200_000; k++) {
                int a = 1 + random.nextInt(n - 100);
                shortOnes[k] = new int[] {a, a + random.nextInt(100)};
                int b = 1 + random.nextInt(n), c = 1 + random.nextInt(n);
                any[k] = new int[] {Math.min(b, c), Math.max(b, c)};
                longOnes[k] = new int[] {1 + random.nextInt(500), n - random.nextInt(500)};
            }
            check(x, shortOnes);
            if (n == 200_000) {
                check(x, any);
                check(x, longOnes);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
