import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Visible Buildings Queries page (run by `npm run problems:verify`).
 * Small cases are compared with a definition check (a building is visible if none before it is as tall or taller).
 * Large ones are compared with a reference that splits the street in the middle and answers all queries across the
 * middle at once; it shares no code with the page and is itself checked against the definition.
 * Slow rungs: the programs that walk over a range (method "look") or follow the arrows one by one (method "follow")
 * skip inputs whose ranges have more than 20 million buildings together. All others also get n = 100,000 and
 * q = 200,000 with the longest ranges, in rising, falling, equal and random order.
 */
class Tests {
    static final int MOST = 1_000_000_000;
    static int cases = 0;
    static boolean slow = false;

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
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("answer " + (i + 1) + ": expected " + want[i] + " but got " + got[i]
                        + (input.length() < 500 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    /** The definition: compare with the tallest building before. */
    static long plain(int[] h, int a, int b) {
        long visible = 0;
        for (int i = a - 1, tallest = 0; i < b; i++) {
            if (h[i] > tallest) visible++;
            tallest = Math.max(tallest, h[i]);
        }
        return visible;
    }

    static long[] fast(int[] h, int[][] queries) {
        Integer[] all = new Integer[queries.length];
        for (int k = 0; k < all.length; k++) all[k] = k;
        long[] answers = new long[all.length];
        split(h, queries, all, answers, 1, h.length);
        return answers;
    }

    /** All these queries lie in from..to. */
    static void split(int[] h, int[][] queries, Integer[] some, long[] answers, int from, int to) {
        if (some.length == 0) return;
        if (from == to) {
            for (int k : some) answers[k] = 1;
            return;
        }
        int mid = (from + to) / 2;
        int[] seen = new int[to - mid + 1], heights = new int[to - mid + 1];    // the view from mid + 1
        for (int i = mid + 1; i <= to; i++) {
            int j = i - mid, before = j == 1 ? 0 : heights[seen[j - 1] - 1];
            seen[j] = seen[j - 1];
            if (h[i - 1] > before) heights[seen[j]++] = h[i - 1];
        }
        int[] left = new int[mid - from + 1], tallest = new int[mid - from + 1], seenFrom = new int[mid - from + 1];
        for (int i = mid, size = 0; i >= from; i--) {
            int at = Arrays.binarySearch(left, 0, size, -h[i - 1]);             // falling heights, stored negated
            size = (at >= 0 ? at : -at - 1);
            left[size++] = -h[i - 1];
            tallest[i - from] = -left[0];
            seenFrom[i - from] = size;
        }
        List<Integer> lower = new ArrayList<>(), upper = new ArrayList<>();
        for (int k : some) {
            int a = queries[k][0], b = queries[k][1];
            if (b <= mid) lower.add(k);
            else if (a > mid) upper.add(k);
            else {
                int at = Arrays.binarySearch(heights, 0, seen[b - mid], tallest[a - from]);
                answers[k] = seenFrom[a - from] + seen[b - mid] - (at >= 0 ? at + 1 : -at - 1);
            }
        }
        split(h, queries, lower.toArray(new Integer[0]), answers, from, mid);
        split(h, queries, upper.toArray(new Integer[0]), answers, mid + 1, to);
    }

    /** Checks the limits of the statement, then compares the program with the reference (or with expected). */
    static void check(int[] x, int[][] queries, long... expected) throws Exception {
        int n = x.length, q = queries.length;
        if (n < 1 || n > 100_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : x) if (v < 1 || v > MOST) throw new IllegalStateException("bad value: " + v);
        long steps = 0;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int v : x) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : queries) {
            if (g.length != 2 || g[0] < 1 || g[0] > g[1] || g[1] > n) {
                throw new IllegalStateException("bad query: " + Arrays.toString(g));
            }
            steps += g[1] - g[0] + 1;
            in.append(g[0]).append(' ').append(g[1]).append('\n');
        }
        long[] want = expected;
        if (steps <= 2_000_000) {
            long[] plain = new long[q];
            for (int k = 0; k < q; k++) plain[k] = plain(x, queries[k][0], queries[k][1]);
            if (expected.length > 0 && !Arrays.equals(plain, expected)) throw new IllegalStateException("bad expected values");
            if (n <= 300 && !Arrays.equals(plain, fast(x, queries))) throw new IllegalStateException("the reference is wrong");
            want = plain;
        } else if (expected.length == 0) {
            want = fast(x, queries);
        }
        if (slow && steps > 20_000_000) return;
        compare(in.toString(), want);
    }

    static void refuse(int[] x, int[][] queries) throws Exception {
        try {
            check(x, queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] values(Random random, int n, int most) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
        return x;
    }

    static int[][] ranges(Random random, int n, int q) {
        int[][] g = new int[q][];
        for (int k = 0; k < q; k++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            g[k] = new int[] {Math.min(a, b), Math.max(a, b)};
        }
        return g;
    }

    /** Ranges that leave out at most 100 places at each end. */
    static int[][] longRanges(Random random, int n, int q) {
        int[][] g = new int[q][];
        for (int k = 0; k < q; k++) g[k] = new int[] {1 + random.nextInt(100), n - random.nextInt(100)};
        return g;
    }

    static int[][] allRanges(int n) {
        int[][] g = new int[n * (n + 1) / 2][];
        int size = 0;
        for (int a = 1; a <= n; a++) for (int b = a; b <= n; b++) g[size++] = new int[] {a, b};
        return g;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("look") || m.getName().equals("follow")) slow = true;
        }
        refuse(new int[] {1, 2}, new int[][] {{2, 1}});
        refuse(new int[] {1, 2}, new int[][] {{0, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 3}});
        refuse(new int[] {0}, new int[][] {{1, 1}});
        refuse(new int[] {MOST + 1}, new int[][] {{1, 1}});
        refuse(new int[] {1}, new int[0][]);
        refuse(new int[100_000 + 1], new int[][] {{1, 1}});
        // Examples, dry runs and edge cases of the page
        check(new int[] {4, 1, 2, 2, 3}, new int[][] {{1, 5}, {2, 5}, {3, 4}}, 1, 3, 1);
        check(new int[] {2, 5, 3, 5, 4, 6, 1}, new int[][] {{1, 7}, {3, 5}, {2, 5}, {7, 7}}, 3, 2, 1, 1);
        check(new int[] {1}, new int[][] {{1, 1}}, 1);
        check(new int[] {1, 2, 3, 4}, new int[][] {{1, 4}, {2, 3}}, 4, 2);
        check(new int[] {4, 3, 2, 1}, new int[][] {{1, 4}, {3, 4}}, 1, 1);
        check(new int[] {5, 5, 5}, new int[][] {{1, 3}, {2, 3}}, 1, 1);
        check(new int[] {2, 5, 3, 5, 4, 6, 1}, new int[][] {{3, 7}, {3, 7}, {3, 3}}, 3, 3, 1);
        check(new int[] {1, MOST, MOST}, new int[][] {{1, 3}, {2, 3}}, 2, 1);

        Random random = new Random(3304);
        for (int n = 1; n <= 40; n++) {
            for (int most : new int[] {2, 5, n + 3, MOST}) check(values(random, n, most), allRanges(n));
        }
        for (int n : new int[] {63, 64, 65, 300}) {
            int[] x = values(random, n, 50), up = x.clone(), down = new int[n];
            Arrays.sort(up);
            for (int i = 0; i < n; i++) down[i] = up[n - 1 - i];
            for (int[] y : new int[][] {x, up, down}) check(y, ranges(random, n, 5000));
        }
        // Largest inputs
        for (int n : new int[] {65_535, 65_536, 100_000}) check(values(random, n, MOST), ranges(random, n, 200_000));
        int n = 100_000;
        int[] up = new int[n], down = new int[n], same = new int[n];
        for (int i = 0; i < n; i++) {
            up[i] = i + 1;
            down[i] = n - i;
        }
        Arrays.fill(same, MOST);
        for (int[] x : new int[][] {up, down, same}) check(x, longRanges(random, n, 200_000));
        check(up, ranges(random, n, 200_000));
        check(up, new int[][] {{1, n}, {n, n}}, n, 1);
        System.out.println("PASS " + cases + " cases");
    }
}
