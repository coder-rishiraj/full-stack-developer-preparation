import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Mountain Range page (run by `npm run problems:verify`).
 * The expected values come from another view of the problem: levels. Mountains from which no glide is possible
 * have level 1, and so on; the reference applies the definition of a glide directly and works from low to high.
 * For the large inputs, the answer is known from the way the row is built, or it comes from a recursive split
 * at the tallest mountains, which uses a table of range maxima.
 * Slow rungs: trying every route (method "glide") only gets up to 14 mountains; walking over all neighbours
 * with stored results (method "remember") only gets up to 1,000.
 */
class Tests {
    static final int MAX = 200_000;
    static int cases = 0;
    static int limit = MAX;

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

    /** May you glide from a to b? Straight from the statement. */
    static boolean legal(int[] h, int a, int b) {
        if (a == b || h[a] <= h[b]) return false;
        for (int c = Math.min(a, b) + 1; c < Math.max(a, b); c++) if (h[a] <= h[c]) return false;
        return true;
    }

    static int slowReference(int[] h) {
        int n = h.length, top = 0;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        Arrays.sort(order, (x, y) -> Integer.compare(h[x], h[y]));
        int[] level = new int[n];
        for (int a : order) {
            level[a] = 1;
            for (int b = 0; b < n; b++) if (legal(h, a, b)) level[a] = Math.max(level[a], level[b] + 1);
            top = Math.max(top, level[a]);
        }
        return top;
    }

    /** Depth of repeated splitting at the tallest mountains, with an explicit stack of (from, to, depth). */
    static int fastReference(int[] h) {
        int n = h.length, logs = 32 - Integer.numberOfLeadingZeros(n);
        int[][] best = new int[logs][n];                    // position of the leftmost maximum
        for (int i = 0; i < n; i++) best[0][i] = i;
        for (int j = 1; j < logs; j++) {
            for (int i = 0; i + (1 << j) <= n; i++) {
                int x = best[j - 1][i], y = best[j - 1][i + (1 << (j - 1))];
                best[j][i] = h[y] > h[x] ? y : x;
            }
        }
        long[] todo = new long[2 * n + 2];
        int[] depth = new int[2 * n + 2], above = new int[2 * n + 2];
        int size = 0, deepest = 0;
        todo[size++] = n;
        while (size > 0) {
            size--;
            int from = (int) (todo[size] >> 32), to = (int) todo[size];
            if (from >= to) continue;
            int j = 31 - Integer.numberOfLeadingZeros(to - from);
            int x = best[j][from], y = best[j][to - (1 << j)];
            int m = h[y] > h[x] ? y : x;
            int d = depth[size] + (h[m] == above[size] ? 0 : 1);    // same height: the same level again
            deepest = Math.max(deepest, d);
            todo[size] = (long) from << 32 | m;
            depth[size] = d;
            above[size++] = h[m];
            todo[size] = (long) (m + 1) << 32 | to;
            depth[size] = d;
            above[size++] = h[m];
        }
        return deepest;
    }

    static void check(int... h) throws Exception {
        if (h.length < 1 || h.length > MAX) throw new IllegalStateException("bad n: " + h.length);
        for (int x : h) if (x < 1 || x > 1_000_000_000) throw new IllegalStateException("bad height: " + x);
        if (h.length > limit) return;
        int want = fastReference(h);
        if (h.length <= 60 && slowReference(h) != want) throw new IllegalStateException("references differ: " + Arrays.toString(h));
        StringBuilder in = new StringBuilder().append(h.length).append('\n');
        for (int i = 0; i < h.length; i++) in.append(i == 0 ? "" : " ").append(h[i]);
        String got = run(in.append('\n').toString());
        if (!got.equals("" + want)) {
            String shown = h.length <= 20 ? Arrays.toString(h) : h.length + " mountains";
            throw new AssertionError(shown + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(int want, int... h) throws Exception {
        if (fastReference(h) != want) throw new IllegalStateException("bad expected value: " + want);
        check(h);
    }

    static void refuse(int... h) throws Exception {
        try {
            check(h);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("glide")) limit = 14;
            if (m.getName().equals("remember")) limit = 1000;
        }
        refuse();
        refuse(0);
        refuse(5, 1_000_000_001);
        refuse(new int[MAX + 1]);

        // Examples, dry runs, edge cases and rows named on the page; the last two are the official tests
        expect(5, 20, 15, 17, 35, 25, 40, 12, 19, 13, 12);
        expect(4, 3, 1, 2, 5, 2, 4);
        expect(1, 7);
        expect(1, 4, 4, 4);
        expect(5, 1, 2, 3, 4, 5);
        expect(5, 5, 4, 3, 2, 1);
        expect(3, 3, 1, 3, 2, 1);
        expect(2, 2, 1, 2);
        expect(2, 1, 5, 5, 1);
        expect(3, 5, 1, 4, 5);
        expect(2, 1, 1_000_000_000, 1);
        expect(7, 3, 46, 77, 16, 59, 32, 22, 41, 87, 89);
        expect(1, 1_000_000_000);

        for (int n = 1; n <= 6; n++) {
            int rows = (int) Math.pow(4, n);
            for (int code = 0; code < rows; code++) {
                int[] h = new int[n];
                for (int i = 0, c = code; i < n; i++, c /= 4) h[i] = c % 4 + 1;
                if (n < 6 || code % 8 == 0) check(h);
            }
        }
        Random random = new Random(3314);
        for (int t = 0; t < 400; t++) check(random.ints(7 + random.nextInt(8), 1, 3 + random.nextInt(20)).toArray());
        for (int t = 0; t < 200; t++) check(random.ints(15 + random.nextInt(46), 1, 3 + random.nextInt(60)).toArray());
        check(random.ints(1000, 1, 1_000_000_001).toArray());

        int[] h = new int[MAX];
        for (int i = 0; i < MAX; i++) h[i] = i + 1;
        expect(MAX, h);
        for (int i = 0; i < MAX; i++) h[i] = 1_000_000_000 - i;
        expect(MAX, h);
        for (int i = 0; i < MAX; i++) h[i] = Math.min(i, MAX - 1 - i) + 1;
        expect(MAX / 2, h);
        for (int i = 0; i < MAX; i++) h[i] = Math.max(i, MAX - 1 - i) + 1;
        check(h);
        Arrays.fill(h, 1_000_000_000);
        expect(1, h);
        for (int i = 0; i < MAX; i++) h[i] = i % 2 + 1;
        expect(2, h);
        check(random.ints(MAX, 1, 1_000_000_001).toArray());
        check(random.ints(MAX, 1, 500).toArray());
        System.out.println("PASS " + cases + " cases");
    }
}
