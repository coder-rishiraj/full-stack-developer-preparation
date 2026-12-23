import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Increasing Array Queries page (run by `npm run problems:verify`).
 * Small cases are compared with a plain loop over the range. Large ones are compared with the place of the largest
 * value in the range (sparse table) and sums of whole suffixes; this reference is itself checked against the loop.
 * Slow rungs: the programs that walk over a range (method "scan") or go from leader to leader (method "jump") skip
 * inputs whose ranges have more than 20 million places together. All others also get n = q = 200,000 with the
 * longest ranges, in rising, falling, equal and random order.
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

    /** Raises the values one after another. */
    static long plain(int[] x, int a, int b) {
        long sum = 0;
        int before = 0;
        for (int i = a - 1; i < b; i++) {
            int now = Math.max(before, x[i]);
            sum += now - x[i];
            before = now;
        }
        return sum;
    }

    static long[] fast(int[] x, int[][] queries) {
        int n = x.length;
        long[] sum = new long[n + 1], suffix = new long[n + 1];
        int[] next = new int[n];
        for (int i = 0; i < n; i++) sum[i + 1] = sum[i] + x[i];
        for (int i = n - 1; i >= 0; i--) {
            int j = i + 1;
            while (j < n && x[j] <= x[i]) j = next[j];
            next[i] = j;
            suffix[i] = (long) x[i] * (j - i) - sum[j] + sum[i] + suffix[j];
        }
        int[][] best = new int[18][n];                      // the first place of the largest value
        for (int i = 0; i < n; i++) best[0][i] = i;
        for (int r = 1; 1 << r <= n; r++) {
            for (int i = 0; i + (1 << r) <= n; i++) {
                int l = best[r - 1][i], m = best[r - 1][i + (1 << (r - 1))];
                best[r][i] = x[m] > x[l] ? m : l;
            }
        }
        long[] answers = new long[queries.length];
        for (int k = 0; k < answers.length; k++) {
            int a = queries[k][0] - 1, b = queries[k][1], r = 31 - Integer.numberOfLeadingZeros(b - a);
            int l = best[r][a], m = best[r][b - (1 << r)], p = x[m] > x[l] ? m : l;
            answers[k] = suffix[a] - suffix[p] + (long) x[p] * (b - p) - sum[b] + sum[p];
        }
        return answers;
    }

    /** Checks the limits of the statement, then compares the program with the reference (or with expected). */
    static void check(int[] x, int[][] queries, long... expected) throws Exception {
        int n = x.length, q = queries.length;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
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
            if (m.getName().equals("scan") || m.getName().equals("jump")) slow = true;
        }
        refuse(new int[] {1, 2}, new int[][] {{2, 1}});
        refuse(new int[] {1, 2}, new int[][] {{0, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 3}});
        refuse(new int[] {0}, new int[][] {{1, 1}});
        refuse(new int[] {MOST + 1}, new int[][] {{1, 1}});
        refuse(new int[] {1}, new int[0][]);
        refuse(new int[200_000 + 1], new int[][] {{1, 1}});
        // Examples, dry runs and edge cases of the page
        check(new int[] {2, 10, 4, 2, 5}, new int[][] {{3, 5}, {2, 2}, {1, 4}}, 2, 0, 14);
        check(new int[] {4, 2, 6, 3, 3, 7, 5}, new int[][] {{1, 7}, {2, 5}, {4, 6}, {3, 3}}, 10, 6, 0, 0);
        check(new int[] {7}, new int[][] {{1, 1}}, 0);
        check(new int[] {1, 2, 2, 5}, new int[][] {{1, 4}, {2, 3}}, 0, 0);
        check(new int[] {9, 4, 4, 1}, new int[][] {{1, 4}, {2, 4}, {1, 2}}, 18, 3, 5);
        check(new int[] {5, 3, 5, 4}, new int[][] {{1, 4}, {2, 4}}, 3, 1);
        check(new int[] {4, 2, 6, 3, 3, 7, 5}, new int[][] {{2, 5}, {2, 5}, {2, 3}}, 6, 6, 0);
        check(new int[] {MOST, 1, 1, 1}, new int[][] {{1, 4}}, 2_999_999_997L);

        Random random = new Random(2416);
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
        for (int n : new int[] {131_071, 131_072, 200_000}) check(values(random, n, MOST), ranges(random, n, 200_000));
        int n = 200_000;
        int[] up = new int[n], down = new int[n], first = new int[n], same = new int[n];
        for (int i = 0; i < n; i++) {
            up[i] = i + 1;
            down[i] = n - i;
        }
        Arrays.fill(first, 1);
        first[0] = MOST;
        Arrays.fill(same, MOST);
        for (int[] x : new int[][] {up, down, first, same}) check(x, longRanges(random, n, n));
        check(first, new int[][] {{1, n}}, 199_999L * 999_999_999L);
        System.out.println("PASS " + cases + " cases");
    }
}
