import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Dynamic Range Sum Queries page (run by `npm run problems:verify`).
 * Small cases are compared with a plain loop over an array. Large ones are compared with prefix sums that are
 * rebuilt after every 500 changes, plus a list of the changes since then; this shares no code with the page.
 * Slow rungs: the programs that walk over a range (method "walk") or correct all later prefix sums (method
 * "repair") only get inputs for which this takes at most 100 million steps. All others get every input,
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
            if (g[0] == 1) {
                x[g[1] - 1] = g[2];
            } else {
                long sum = 0;
                for (int i = g[1]; i <= g[2]; i++) sum += x[i - 1];
                answers[size++] = sum;
            }
        }
        return Arrays.copyOf(answers, size);
    }

    static long[] batches(int[] start, int[][] queries) {
        int[] x = start.clone();
        long[] sum = new long[x.length + 1], answers = new long[queries.length];
        int[] place = new int[500], change = new int[500];
        int size = 0, open = 0;
        for (int i = 0; i < x.length; i++) sum[i + 1] = sum[i] + x[i];
        for (int[] g : queries) {
            if (g[0] == 1) {
                if (open == 500) {
                    for (int i = 0; i < x.length; i++) sum[i + 1] = sum[i] + x[i];
                    open = 0;
                }
                place[open] = g[1];
                change[open++] = g[2] - x[g[1] - 1];
                x[g[1] - 1] = g[2];
            } else {
                long total = sum[g[2]] - sum[g[1] - 1];
                for (int c = 0; c < open; c++) if (g[1] <= place[c] && place[c] <= g[2]) total += change[c];
                answers[size++] = total;
            }
        }
        return Arrays.copyOf(answers, size);
    }

    /** queries = {1, k, u} or {2, a, b}. */
    static void check(int[] x, int[][] queries) throws Exception {
        int n = x.length, q = queries.length;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        long steps = 0;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int v : x) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : queries) {
            boolean good = g.length == 3 && (g[0] == 1 && g[1] >= 1 && g[1] <= n && g[2] >= 1 && g[2] <= 1_000_000_000
                    || g[0] == 2 && g[1] >= 1 && g[1] <= g[2] && g[2] <= n);
            if (!good) throw new IllegalStateException("bad query: " + Arrays.toString(g));
            steps += g[0] == 1 ? n - g[1] : g[2] - g[1];
            in.append(g[0]).append(' ').append(g[1]).append(' ').append(g[2]).append('\n');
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

    static int[][] randomQueries(Random random, int n, int q, int most, int changesOfTen) {
        int[][] g = new int[q][];
        for (int k = 0; k < q; k++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            g[k] = random.nextInt(10) < changesOfTen
                    ? new int[] {1, a, 1 + random.nextInt(most)} : new int[] {2, Math.min(a, b), Math.max(a, b)};
        }
        return g;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("walk") || m.getName().equals("repair")) mostSteps = 100_000_000;
        }
        int max = 1_000_000_000;
        refuse(new int[] {1, 2}, new int[][] {{2, 2, 1}});
        refuse(new int[] {1, 2}, new int[][] {{2, 0, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 3, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1, 0}});
        refuse(new int[] {1, 2}, new int[][] {{3, 1, 1}});
        refuse(new int[] {max + 1}, new int[][] {{2, 1, 1}});
        refuse(new int[] {1}, new int[0][]);

        // Examples, dry runs and edge cases of the page
        int[] cses = {3, 2, 4, 5, 1, 1, 5, 3};
        check(cses, new int[][] {{2, 1, 4}, {2, 5, 6}, {1, 3, 1}, {2, 1, 4}}, 14, 2, 11);
        check(new int[] {2, 7, 1, 8, 2}, new int[][] {{2, 2, 5}, {1, 5, 9}, {2, 2, 5}, {1, 2, 3}, {2, 1, 5}}, 18, 25, 23);
        check(cses, new int[][] {{2, 2, 7}, {2, 1, 7}, {1, 5, 9}, {2, 1, 7}, {2, 1, 8}}, 18, 21, 29, 32);
        check(new int[] {7}, new int[][] {{2, 1, 1}, {1, 1, 4}, {2, 1, 1}}, 7, 4);
        check(new int[] {5, 5, 5}, new int[][] {{1, 2, 9}, {1, 2, 1}, {2, 1, 3}, {2, 2, 2}}, 11, 1);
        check(new int[] {4, 6}, new int[][] {{1, 1, 4}, {2, 1, 2}}, 10);
        check(new int[] {max, max, max}, new int[][] {{2, 1, 3}, {1, 2, 1}, {2, 1, 3}}, 3_000_000_000L, 2_000_000_001L);
        check(new int[] {1, 2}, new int[][] {{1, 1, 5}});

        // Every range of small arrays, before and after a change of every place
        Random random = new Random(1648);
        for (int n = 1; n <= 40; n++) {
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(n % 2 == 0 ? 9 : max);
            for (int k = 1; k <= n; k += 1 + n / 8) {
                int[][] g = new int[1 + n * (n + 1) / 2][];
                g[0] = new int[] {1, k, 1 + random.nextInt(max)};
                int size = 1;
                for (int a = 1; a <= n; a++) for (int b = a; b <= n; b++) g[size++] = new int[] {2, a, b};
                check(x, g);
            }
            check(x, randomQueries(random, n, 200, 20, 5));
        }
        // Medium inputs that every program can finish
        for (int n : new int[] {200, 1000, 1023, 1024, 1025}) {
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(max);
            check(x, randomQueries(random, n, 2000, max, 5));
        }
        // Largest inputs: random, only questions about nearly everything, changes at place 1, largest sum
        for (int n : new int[] {131_071, 131_072, 200_000}) {
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(max);
            check(x, randomQueries(random, n, 200_000, max, 5));
        }
        int n = 200_000;
        int[] x = new int[n];
        Arrays.fill(x, max);
        int[][] longOnes = new int[n][], first = new int[n][];
        for (int k = 0; k < n; k++) {
            longOnes[k] = new int[] {2, 1 + random.nextInt(3), n - random.nextInt(3)};
            first[k] = k % 2 == 0 ? new int[] {1, 1, 1 + random.nextInt(max)} : new int[] {2, 1, n};
        }
        check(x, longOnes);
        check(x, first);
        System.out.println("PASS " + cases + " cases");
    }
}
