import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Range Update Queries page (run by `npm run problems:verify`).
 * Small cases are compared with a plain loop over an array. Large ones are compared with values that are
 * recomputed after every 500 raises, plus a list of the raises since then; this shares no code with the page.
 * Slow rungs: the programs that raise value by value (method "addToEach") or add up all marks (method
 * "sumOfMarks") only get inputs for which this takes at most 100 million steps. All others get every input,
 * also n = q = 200,000 with the longest ranges.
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

    static long[] plain(int[] start, int[][] queries) {
        long[] x = new long[start.length];
        for (int i = 0; i < x.length; i++) x[i] = start[i];
        long[] answers = new long[queries.length];
        int size = 0;
        for (int[] g : queries) {
            if (g[0] == 2) answers[size++] = x[g[1] - 1];
            else for (int i = g[1]; i <= g[2]; i++) x[i - 1] += g[3];
        }
        return Arrays.copyOf(answers, size);
    }

    static long[] batches(int[] start, int[][] queries) {
        int n = start.length, size = 0, open = 0;
        long[] x = new long[n], answers = new long[queries.length];
        for (int i = 0; i < n; i++) x[i] = start[i];
        int[][] raises = new int[500][];
        for (int[] g : queries) {
            if (g[0] == 1) {
                if (open == 500) {
                    long[] step = new long[n + 1];
                    for (int[] o : raises) {
                        step[o[1] - 1] += o[3];
                        step[o[2]] -= o[3];
                    }
                    long more = 0;
                    for (int i = 0; i < n; i++) x[i] += more += step[i];
                    open = 0;
                }
                raises[open++] = g;
            } else {
                long value = x[g[1] - 1];
                for (int c = 0; c < open; c++) if (raises[c][1] <= g[1] && g[1] <= raises[c][2]) value += raises[c][3];
                answers[size++] = value;
            }
        }
        return Arrays.copyOf(answers, size);
    }

    /** queries = {1, a, b, u} or {2, k}. */
    static void check(int[] x, int[][] queries) throws Exception {
        int n = x.length, q = queries.length;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        long steps = 0;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int v : x) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : queries) {
            boolean good = g.length == 4 && g[0] == 1 && g[1] >= 1 && g[1] <= g[2] && g[2] <= n && g[3] >= 1 && g[3] <= 1_000_000_000
                    || g.length == 2 && g[0] == 2 && g[1] >= 1 && g[1] <= n;
            if (!good) throw new IllegalStateException("bad query: " + Arrays.toString(g));
            steps += g[0] == 1 ? g[2] - g[1] : g[1];
            for (int v : g) in.append(v).append(' ');
            in.append('\n');
        }
        if (steps > mostSteps) return;
        long[] want = batches(x, queries);
        if (n <= 200 && !Arrays.equals(want, plain(x, queries))) throw new IllegalStateException("the reference is wrong");
        compare(in.toString(), want);
    }

    static void check(int[] x, int[][] queries, long... expected) throws Exception {
        if (!Arrays.equals(plain(x, queries), expected)) throw new IllegalStateException("bad expected values");
        check(x, queries);
    }

    static void refuse(int[] x, int[][] queries) throws Exception {
        int before = cases;
        try {
            check(x, queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted, cases = " + before);
    }

    static int[][] randomQueries(Random random, int n, int q, int most) {
        int[][] g = new int[q][];
        for (int k = 0; k < q; k++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            g[k] = random.nextBoolean()
                    ? new int[] {1, Math.min(a, b), Math.max(a, b), 1 + random.nextInt(most)} : new int[] {2, a};
        }
        return g;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("addToEach") || m.getName().equals("sumOfMarks")) mostSteps = 100_000_000;
        }
        int max = 1_000_000_000;
        refuse(new int[] {1, 2}, new int[][] {{1, 2, 1, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1, 3, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1, 2, 0}});
        refuse(new int[] {1, 2}, new int[][] {{2, 3}});
        refuse(new int[] {1, 2}, new int[][] {{2, 0}});
        refuse(new int[] {max + 1}, new int[][] {{2, 1}});
        refuse(new int[] {1}, new int[0][]);

        // Examples, dry runs and edge cases of the page
        int[] cses = {3, 2, 4, 5, 1, 1, 5, 3};
        check(cses, new int[][] {{2, 4}, {1, 2, 5, 1}, {2, 4}}, 5, 6);
        check(cses, new int[][] {{1, 2, 5, 1}, {2, 5}, {1, 4, 8, 10}, {2, 4}, {2, 1}, {2, 8}}, 2, 16, 3, 13);
        check(new int[] {1}, new int[][] {{1, 1, 1, 1}, {2, 1}}, 2);
        check(new int[] {4, 4, 4}, new int[][] {{1, 2, 2, 5}, {2, 1}, {2, 2}, {2, 3}}, 4, 9, 4);
        check(new int[] {1, 2, 3}, new int[][] {{1, 1, 3, 7}, {2, 1}, {2, 3}}, 8, 10);
        check(new int[] {1, 2, 3}, new int[][] {{2, 1}, {2, 3}}, 1, 3);
        check(new int[] {max, max}, new int[][] {{1, 1, 2, max}, {1, 1, 2, max}, {2, 2}}, 3_000_000_000L);
        check(new int[] {1, 2}, new int[][] {{1, 1, 2, 5}});

        // Every range of small arrays, followed by a question for every place
        Random random = new Random(1651);
        for (int n = 1; n <= 40; n++) {
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(n % 2 == 0 ? 9 : max);
            int[][] g = new int[n * (n + 1) / 2 * (n + 1)][];
            int size = 0;
            for (int a = 1; a <= n; a++) {
                for (int b = a; b <= n; b++) {
                    g[size++] = new int[] {1, a, b, 1 + random.nextInt(max)};
                    for (int k = 1; k <= n; k++) g[size++] = new int[] {2, k};
                }
            }
            check(x, g);
            check(x, randomQueries(random, n, 200, 20));
        }
        // Medium inputs that every program can finish
        for (int n : new int[] {200, 1000, 1023, 1024, 1025}) {
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(max);
            check(x, randomQueries(random, n, 2000, max));
        }
        // Largest inputs: random, long raises, and the largest value that can occur
        for (int n : new int[] {131_071, 131_072, 200_000}) {
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(max);
            check(x, randomQueries(random, n, 200_000, max));
        }
        int n = 200_000;
        int[] x = new int[n];
        Arrays.fill(x, max);
        int[][] longOnes = new int[n][], all = new int[n][];
        for (int k = 0; k < n; k++) {
            longOnes[k] = k % 2 == 1 ? new int[] {2, n - random.nextInt(9)}
                    : new int[] {1, 1 + random.nextInt(3), n - random.nextInt(3), 1 + random.nextInt(max)};
            all[k] = k == n - 1 ? new int[] {2, n} : new int[] {1, 1, n, max};
        }
        check(x, longOnes);
        check(x, all);
        System.out.println("PASS " + cases + " cases");
    }
}
