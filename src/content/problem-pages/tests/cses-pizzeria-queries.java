import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Pizzeria Queries page (run by `npm run problems:verify`).
 * Small and medium cases are compared with the definition: a loop over all buildings. Large ones are compared with a
 * reference that takes 500 queries at a time: buildings that change in this group are looked at one by one, and all
 * others go into one table made by two passes. For n <= 1,200 this reference is itself compared with the definition.
 * Slow rungs: the programs that look at every building (method "walk") or compute all answers again after a change
 * (method "sweep") only get inputs for which this takes at most 100 million steps. All others get every input, also
 * n = q = 200,000.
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

    static void compare(String input, int[] want) throws Exception {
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

    static int[] plain(int[] start, int[][] queries) {
        int[] p = start.clone(), answers = new int[queries.length];
        int size = 0;
        for (int[] g : queries) {
            if (g[0] == 1) {
                p[g[1] - 1] = g[2];
            } else {
                long best = Long.MAX_VALUE;
                for (int a = 1; a <= p.length; a++) best = Math.min(best, p[a - 1] + (long) Math.max(a - g[1], g[1] - a));
                answers[size++] = (int) best;
            }
        }
        return Arrays.copyOf(answers, size);
    }

    static int[] groups(int[] start, int[][] queries) {
        int n = start.length, size = 0;
        int[] p = start.clone(), answers = new int[queries.length];
        for (int first = 0; first < queries.length; first += 500) {
            int last = Math.min(queries.length, first + 500), count = 0;
            int[] places = new int[500];
            boolean[] open = new boolean[n];
            for (int j = first; j < last; j++) {
                if (queries[j][0] == 1 && !open[queries[j][1] - 1]) {
                    open[queries[j][1] - 1] = true;
                    places[count++] = queries[j][1] - 1;
                }
            }
            long[] table = new long[n];
            long near = Long.MAX_VALUE / 2;
            for (int i = 0; i < n; i++) table[i] = near = Math.min(near + 1, open[i] ? Long.MAX_VALUE / 2 : p[i]);
            for (int i = n - 1; i >= 0; i--) table[i] = near = Math.min(near + 1, table[i]);
            for (int j = first; j < last; j++) {
                int[] g = queries[j];
                if (g[0] == 1) {
                    p[g[1] - 1] = g[2];
                } else {
                    long best = table[g[1] - 1];
                    for (int c = 0; c < count; c++) best = Math.min(best, p[places[c]] + (long) Math.abs(places[c] + 1 - g[1]));
                    answers[size++] = (int) best;
                }
            }
        }
        return Arrays.copyOf(answers, size);
    }

    /** queries = {1, k, x} or {2, k}. */
    static void check(int[] p, int[][] queries) throws Exception {
        int n = p.length, q = queries.length;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : p) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad price: " + v);
        long questions = 0;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int v : p) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : queries) {
            boolean good = g.length > 1 && g[1] >= 1 && g[1] <= n
                    && (g[0] == 1 && g.length == 3 && g[2] >= 1 && g[2] <= 1_000_000_000 || g[0] == 2 && g.length == 2);
            if (!good) throw new IllegalStateException("bad query: " + Arrays.toString(g));
            if (g[0] == 2) questions++;
            in.append(g[0]).append(' ').append(g[1]);
            if (g[0] == 1) in.append(' ').append(g[2]);
            in.append('\n');
        }
        if (2 * questions * n > mostSteps) return;
        int[] want = groups(p, queries);
        if (n <= 1200 && !Arrays.equals(want, plain(p, queries))) throw new IllegalStateException("the reference is wrong");
        compare(in.toString(), want);
    }

    static void check(int[] p, int[][] queries, int... expected) throws Exception {
        if (!Arrays.equals(plain(p, queries), expected)) throw new IllegalStateException("bad expected values");
        check(p, queries);
    }

    static void refuse(int[] p, int[][] queries) throws Exception {
        try {
            check(p, queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] randomQueries(Random random, int n, int q, int most, int changesOfTen) {
        int[][] g = new int[q][];
        for (int j = 0; j < q; j++) {
            int k = 1 + random.nextInt(n);
            g[j] = random.nextInt(10) < changesOfTen ? new int[] {1, k, 1 + random.nextInt(most)} : new int[] {2, k};
        }
        return g;
    }

    static int[] randomPrices(Random random, int n, int most) {
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = 1 + random.nextInt(most);
        return p;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("walk") || m.getName().equals("sweep")) mostSteps = 100_000_000;
        }
        int max = 1_000_000_000;
        refuse(new int[] {1, 2}, new int[][] {{2, 3}});
        refuse(new int[] {1, 2}, new int[][] {{2, 0}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1}});
        refuse(new int[] {1, 2}, new int[][] {{2, 1, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1, 0}});
        refuse(new int[] {0, 2}, new int[][] {{2, 1}});
        refuse(new int[] {max + 1}, new int[][] {{2, 1}});
        refuse(new int[] {1}, new int[0][]);

        // Examples, dry runs and edge cases of the page
        int[] cses = {8, 6, 4, 5, 7, 5};
        check(cses, new int[][] {{2, 2}, {1, 5, 1}, {2, 2}}, 5, 4);
        check(new int[] {9, 2, 9, 9, 9, 1, 9}, new int[][] {{2, 3}, {2, 5}, {1, 6, 9}, {2, 5}, {2, 7}}, 3, 2, 5, 7);
        check(new int[] {7}, new int[][] {{2, 1}, {1, 1, 3}, {2, 1}}, 7, 3);
        check(new int[] {1, 9, 9, 9, 9}, new int[][] {{2, 5}, {2, 1}}, 5, 1);
        check(new int[] {9, 9, 9, 9, 1}, new int[][] {{2, 1}, {2, 5}}, 5, 1);
        check(new int[] {5, 4, 5}, new int[][] {{2, 1}, {2, 2}, {2, 3}}, 5, 4, 5);
        check(new int[] {1, 9, 9}, new int[][] {{2, 3}, {1, 1, 20}, {2, 3}, {2, 1}}, 3, 9, 10);
        check(new int[] {max, max}, new int[][] {{2, 1}, {2, 2}, {1, 1, 1}}, max, max);

        // Every building of small streets, before and after a change
        Random random = new Random(2206);
        for (int n = 1; n <= 60; n++) {
            for (int most : new int[] {3, 20, 100, max}) {
                int[][] g = new int[3 * n][];
                for (int k = 1; k <= n; k++) {
                    g[k - 1] = g[2 * n + k - 1] = new int[] {2, k};
                    g[n + k - 1] = new int[] {1, 1 + random.nextInt(n), 1 + random.nextInt(most)};
                }
                check(randomPrices(random, n, most), g);
                check(randomPrices(random, n, most), randomQueries(random, n, 200, most, 5));
            }
        }
        for (int n : new int[] {1000, 1023, 1024, 1025}) {
            for (int most : new int[] {2000, max}) {
                check(randomPrices(random, n, most), randomQueries(random, n, 5000, most, 5));
            }
        }
        // Largest inputs: random prices, one cheap building at an end, all prices equal to the largest value
        int n = 200_000;
        for (int most : new int[] {1_000_000, max}) {
            check(randomPrices(random, n, most), randomQueries(random, n, n, most, 5));
        }
        check(randomPrices(random, 131_072, max), randomQueries(random, 131_072, n, max, 3));
        int[] p = new int[n];
        Arrays.fill(p, max);
        check(p, randomQueries(random, n, n, max, 0));
        int[][] ends = new int[n][];
        for (int j = 0; j < n; j++) {
            ends[j] = j % 4 < 2 ? new int[] {1, 1 + (j % 4) * (n - 1), j % 8 < 4 ? 1 : max} : new int[] {2, j % 4 == 2 ? n : 1};
        }
        check(p, ends);
        System.out.println("PASS " + cases + " cases");
    }
}
