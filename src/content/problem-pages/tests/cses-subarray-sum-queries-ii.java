import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Subarray Sum Queries II page (run by `npm run problems:verify`).
 * Small cases are compared with a loop over all pieces of the range. Large ones are compared with the largest
 * rise of the running total (highest later point minus lowest earlier point), kept in blocks of 512 values.
 * Slow rung: the program that reads the whole range (method "walk") only gets inputs for which this takes at
 * most 100 million steps. All others get every input, also n = q = 200,000 with the longest ranges.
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

    static long[] plain(int[] x, int[][] queries) {
        long[] answers = new long[queries.length];
        for (int k = 0; k < queries.length; k++) {
            for (int a = queries[k][0]; a <= queries[k][1]; a++) {
                long sum = 0;
                for (int b = a; b <= queries[k][1]; b++) {
                    sum += x[b - 1];
                    if (sum > answers[k]) answers[k] = sum;
                }
            }
        }
        return answers;
    }

    /** Blocks of 512 heights (sums from the start of the block): lowest, highest, largest rise, total. */
    static long[] rise(int[] x, int b) {
        long height = 0, low = 0, high = 0, rise = 0;
        for (int i = 512 * b; i < x.length && i < 512 * b + 512; i++) {
            height += x[i];
            if (height - low > rise) rise = height - low;
            if (height < low) low = height;
            if (height > high) high = height;
        }
        return new long[] {low, high, rise, height};
    }

    static long[] rises(int[] x, int[][] queries) {
        long[][] block = new long[(x.length + 511) / 512][];
        long[] answers = new long[queries.length];
        for (int b = 0; b < block.length; b++) block[b] = rise(x, b);
        for (int k = 0; k < queries.length; k++) {
            int i = queries[k][0] - 1, stop = queries[k][1];
            long height = 0, lowest = 0, best = 0;
            while (i < stop) {
                if (i % 512 == 0 && i + 512 <= stop) {
                    long[] b = block[i / 512];
                    best = Math.max(best, Math.max(b[2], height + b[1] - lowest));
                    lowest = Math.min(lowest, height + b[0]);
                    height += b[3];
                    i += 512;
                } else {
                    height += x[i++];
                    best = Math.max(best, height - lowest);
                    lowest = Math.min(lowest, height);
                }
            }
            answers[k] = best;
        }
        return answers;
    }

    /** queries = {a, b}. */
    static void check(int[] x, int[][] queries) throws Exception {
        int n = x.length, q = queries.length, max = 1_000_000_000;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : x) if (v < -max || v > max) throw new IllegalStateException("bad value: " + v);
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
        if (steps > mostSteps) return;
        long[] want = rises(x, queries);
        if (n <= 100 && !Arrays.equals(want, plain(x, queries))) throw new IllegalStateException("the reference is wrong");
        compare(in.toString(), want);
    }

    static void check(int[] x, int[][] queries, long... expected) throws Exception {
        if (!Arrays.equals(plain(x, queries), expected)) throw new IllegalStateException("bad expected values");
        check(x, queries);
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
        for (int i = 0; i < n; i++) x[i] = random.nextInt(2 * most + 1) - most;
        return x;
    }

    static int[][] everyRange(int n) {
        int[][] g = new int[n * (n + 1) / 2][];
        int size = 0;
        for (int a = 1; a <= n; a++) for (int b = a; b <= n; b++) g[size++] = new int[] {a, b};
        return g;
    }

    static int[][] ranges(Random random, int n, int q) {
        int[][] g = new int[q][];
        for (int k = 0; k < q; k++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            g[k] = new int[] {Math.min(a, b), Math.max(a, b)};
        }
        return g;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("walk")) mostSteps = 100_000_000;
        }
        int max = 1_000_000_000;
        refuse(new int[] {1, 2}, new int[][] {{2, 1}});
        refuse(new int[] {1, 2}, new int[][] {{0, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 3}});
        refuse(new int[] {max + 1}, new int[][] {{1, 1}});
        refuse(new int[] {1}, new int[0][]);

        // Examples, dry runs and edge cases of the page
        int[] cses = {2, 5, 1, -2, 3, -1, -7, 1};
        check(cses, new int[][] {{2, 4}, {2, 5}, {6, 7}, {4, 8}}, 6, 7, 0, 3);
        check(cses, new int[][] {{2, 7}, {1, 8}}, 7, 9);
        check(new int[] {4, -3, 5, -9, 6}, new int[][] {{1, 5}, {1, 3}, {2, 4}, {4, 4}}, 6, 6, 5, 0);
        check(new int[] {5}, new int[][] {{1, 1}}, 5);
        check(new int[] {-5}, new int[][] {{1, 1}}, 0);
        check(new int[] {-3, -1, -2}, new int[][] {{1, 3}}, 0);
        check(new int[] {9, -1, 9}, new int[][] {{2, 2}, {1, 2}, {1, 3}}, 0, 9, 17);
        check(new int[] {max, max, max}, new int[][] {{1, 3}, {2, 3}}, 3_000_000_000L, 2_000_000_000L);

        // Every range of small arrays
        Random random = new Random(3226);
        for (int n = 1; n <= 70; n++) {
            check(values(random, n, 3), everyRange(n));
            check(values(random, n, 10), everyRange(n));
            check(values(random, n, max), everyRange(n));
        }
        // Medium inputs that every program can finish
        for (int n : new int[] {500, 1023, 1024, 1025}) check(values(random, n, max), ranges(random, n, 5000));
        check(values(random, 200, 50), everyRange(200));
        // Largest inputs: random, nearly the whole array, largest sum
        check(values(random, 131_072, max), ranges(random, 131_072, 200_000));
        check(values(random, 200_000, max), ranges(random, 200_000, 200_000));
        int n = 200_000;
        int[] x = new int[n];
        Arrays.fill(x, max);
        int[][] g = new int[n][];
        for (int k = 0; k < n; k++) g[k] = new int[] {1 + random.nextInt(3), n - random.nextInt(3)};
        check(x, g);
        for (int i = 0; i < n; i++) x[i] = i % 2 == 0 ? max : -max;
        check(x, g);
        System.out.println("PASS " + cases + " cases");
    }
}
