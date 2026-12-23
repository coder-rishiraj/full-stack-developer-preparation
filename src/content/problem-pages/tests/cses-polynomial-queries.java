import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Polynomial Queries page (run by `npm run problems:verify`).
 * Small cases are compared with a plain array. Large ones are compared with a batch method: 400 queries at a time,
 * with prefix sums of the array before the batch, and each raise of the batch is intersected with each question.
 * It shares no code with the page.
 * Slow rung: the program that visits every value (method "sumEach") only gets inputs for which this takes at most
 * 100 million steps. All others get every input, also n = q = 200,000 with the longest ranges.
 */
class Tests {
    static final int MAX = 200_000;
    static int cases = 0;
    static boolean slow;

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
        long[] t = new long[start.length + 1];
        for (int i = 0; i < start.length; i++) t[i + 1] = start[i];
        long[] answers = new long[queries.length];
        int size = 0;
        for (int[] g : queries) {
            long sum = 0, more = 0;
            for (int i = g[1]; i <= g[2]; i++) {
                if (g[0] == 1) t[i] += ++more;
                sum += t[i];
            }
            if (g[0] == 2) answers[size++] = sum;
        }
        return Arrays.copyOf(answers, size);
    }

    static long[] batches(int[] start, int[][] queries) {
        int n = start.length, size = 0;
        long[] t = new long[n + 1], prefix = new long[n + 1], answers = new long[queries.length];
        for (int i = 0; i < n; i++) t[i + 1] = start[i];
        for (int lo = 0; lo < queries.length; lo += 400) {
            int hi = Math.min(queries.length, lo + 400);
            for (int i = 1; i <= n; i++) prefix[i] = prefix[i - 1] + t[i];
            long[] open = new long[n + 2], owed = new long[n + 2];
            for (int j = lo; j < hi; j++) {
                int[] g = queries[j];
                if (g[0] == 1) {
                    open[g[1]]++;
                    open[g[2] + 1]--;
                    owed[g[2] + 1] += g[2] - g[1] + 1;
                    continue;
                }
                long total = prefix[g[2]] - prefix[g[1] - 1];
                for (int i = lo; i < j; i++) {
                    long l = Math.max(g[1], queries[i][1]), r = Math.min(g[2], queries[i][2]);
                    if (queries[i][0] == 1 && l <= r) total += (l + r - 2L * queries[i][1] + 2) * (r - l + 1) / 2;
                }
                answers[size++] = total;
            }
            long running = 0, count = 0;
            for (int i = 1; i <= n; i++) {                  // every open raise gives one more than at the place before
                count += open[i];
                running += count - owed[i];
                t[i] += running;
            }
        }
        return Arrays.copyOf(answers, size);
    }

    /** queries = {1, a, b} or {2, a, b}. */
    static void check(int[] t, int[][] queries) throws Exception {
        int n = t.length, q = queries.length;
        if (n < 1 || n > MAX || q < 1 || q > MAX) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : t) if (v < 1 || v > 1_000_000) throw new IllegalStateException("bad value: " + v);
        long steps = 0;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int v : t) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : queries) {
            boolean good = g.length == 3 && (g[0] == 1 || g[0] == 2) && g[1] >= 1 && g[1] <= g[2] && g[2] <= n;
            if (!good) throw new IllegalStateException("bad query: " + Arrays.toString(g));
            steps += g[2] - g[1] + 1;
            in.append(g[0]).append(' ').append(g[1]).append(' ').append(g[2]).append('\n');
        }
        if (slow && steps > 100_000_000) return;
        long[] want = batches(t, queries);
        if (n <= 200 && !Arrays.equals(want, plain(t, queries))) throw new IllegalStateException("the reference is wrong");
        compare(in.toString(), want);
    }

    static void check(int[] t, int[][] queries, long... expected) throws Exception {
        if (!Arrays.equals(plain(t, queries), expected)) throw new IllegalStateException("bad expected values");
        check(t, queries);
    }

    static void refuse(int[] t, int[][] queries) throws Exception {
        try {
            check(t, queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] randomValues(Random random, int n, int most) {
        int[] t = new int[n];
        for (int i = 0; i < n; i++) t[i] = 1 + random.nextInt(most);
        return t;
    }

    /** sumsOfTen: how many of ten queries are questions; far: ranges reach nearly from end to end. */
    static int[][] randomQueries(Random random, int n, int q, int sumsOfTen, boolean far) {
        int[][] g = new int[q][];
        for (int k = 0; k < q; k++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            if (far) {
                a = 1 + random.nextInt(Math.min(n, 3));
                b = n - random.nextInt(Math.min(n, 3));
            }
            g[k] = new int[] {random.nextInt(10) < sumsOfTen ? 2 : 1, Math.min(a, b), Math.max(a, b)};
        }
        return g;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("sumEach")) slow = true;
        int big = 1_000_000;
        refuse(new int[] {1, 2}, new int[][] {{2, 2, 1}});
        refuse(new int[] {1, 2}, new int[][] {{2, 0, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1, 3}});
        refuse(new int[] {1, 2}, new int[][] {{3, 1, 2}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1, 2, 5}});
        refuse(new int[] {0}, new int[][] {{2, 1, 1}});
        refuse(new int[] {big + 1}, new int[][] {{2, 1, 1}});
        refuse(new int[] {1}, new int[0][]);

        // Examples, dry runs and edge cases of the page
        check(new int[] {4, 2, 3, 1, 7}, new int[][] {{2, 1, 5}, {1, 1, 5}, {2, 1, 5}}, 17, 32);
        check(new int[] {3, 2, 4, 5, 1, 1, 5, 3}, new int[][] {{1, 2, 8}, {1, 4, 7}, {2, 3, 6}, {2, 8, 8}}, 31, 10);
        check(new int[] {7}, new int[][] {{2, 1, 1}, {1, 1, 1}, {1, 1, 1}, {2, 1, 1}}, 7, 9);
        check(new int[] {1, 1, 1, 1}, new int[][] {{1, 3, 3}, {2, 1, 4}, {2, 3, 3}, {2, 4, 4}}, 5, 2, 1);
        check(new int[] {1, 1, 1, 1}, new int[][] {{1, 1, 4}, {1, 1, 4}, {2, 3, 4}, {2, 4, 4}}, 16, 9);
        check(new int[] {1, 1, 1, 1}, new int[][] {{1, 1, 4}, {1, 2, 3}, {2, 1, 4}, {2, 2, 2}}, 17, 4);
        check(new int[] {1, 2}, new int[][] {{1, 1, 2}});

        Random random = new Random(1736);
        // Every range of small arrays after a few raises
        for (int n = 1; n <= 33; n++) {
            for (int round = 0; round < 6; round++) {
                int raises = 1 + random.nextInt(6), size = raises;
                int[][] g = new int[raises + n * (n + 1) / 2][];
                System.arraycopy(randomQueries(random, n, raises, 0, false), 0, g, 0, raises);
                for (int a = 1; a <= n; a++) for (int b = a; b <= n; b++) g[size++] = new int[] {2, a, b};
                check(randomValues(random, n, 9), g);
            }
            check(randomValues(random, n, big), randomQueries(random, n, 300, 4, false));
        }
        for (int n : new int[] {200, 1000, 1023, 1024, 1025}) {
            check(randomValues(random, n, big), randomQueries(random, n, 2000, 4, false));
        }
        // Largest inputs: random, nearly the whole array, only questions, only raises and one question
        for (int n : new int[] {131_072, MAX}) {
            check(randomValues(random, n, big), randomQueries(random, n, MAX, 5, false));
        }
        check(randomValues(random, MAX, big), randomQueries(random, MAX, MAX, 5, true));
        check(randomValues(random, MAX, big), randomQueries(random, MAX, MAX, 10, true));
        int[] t = new int[MAX];
        Arrays.fill(t, big);
        int[][] raises = new int[MAX][];
        for (int k = 0; k < MAX; k++) raises[k] = new int[] {k < MAX - 1 ? 1 : 2, 1, MAX};
        check(t, raises);                                   // about 4 * 10^15
        System.out.println("PASS " + cases + " cases");
    }
}
