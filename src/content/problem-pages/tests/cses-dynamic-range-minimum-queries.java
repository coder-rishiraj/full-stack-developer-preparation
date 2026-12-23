import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Dynamic Range Minimum Queries page (run by `npm run problems:verify`).
 * Small cases are compared with a plain loop over an array. Large ones are compared with a reference that takes 2,000
 * queries at a time: all positions that change in this group are left out of a table of static minimums and looked
 * at one by one. For n <= 1,200 the reference itself is compared with the plain loop.
 * Slow rungs: the programs that walk over a range (method "walk") or repair a table of all blocks (method "repair")
 * only get inputs for which this takes at most 100 million steps. All others get every input, also n = q = 200,000.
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
        int[] x = start.clone(), answers = new int[queries.length];
        int size = 0;
        for (int[] g : queries) {
            if (g[0] == 1) {
                x[g[1] - 1] = g[2];
            } else {
                int best = x[g[1] - 1];
                for (int i = g[1]; i < g[2]; i++) if (x[i] < best) best = x[i];
                answers[size++] = best;
            }
        }
        return Arrays.copyOf(answers, size);
    }

    static int[] groups(int[] start, int[][] queries) {
        int n = start.length, size = 0;
        int[] x = start.clone(), answers = new int[queries.length];
        for (int first = 0; first < queries.length; first += 2000) {
            int last = Math.min(queries.length, first + 2000);
            boolean[] open = new boolean[n];
            int[] places = new int[2000];
            int count = 0;
            for (int j = first; j < last; j++) {
                if (queries[j][0] == 1 && !open[queries[j][1] - 1]) {
                    open[queries[j][1] - 1] = true;
                    places[count++] = queries[j][1] - 1;
                }
            }
            int[][] table = new int[18][];
            table[0] = new int[n];
            for (int i = 0; i < n; i++) table[0][i] = open[i] ? Integer.MAX_VALUE : x[i];
            for (int h = 1; 1 << h <= n; h++) {
                table[h] = new int[n - (1 << h) + 1];
                for (int i = 0; i < table[h].length; i++) {
                    table[h][i] = Math.min(table[h - 1][i], table[h - 1][i + (1 << h - 1)]);
                }
            }
            for (int j = first; j < last; j++) {
                int[] g = queries[j];
                if (g[0] == 1) {
                    x[g[1] - 1] = g[2];
                    continue;
                }
                int h = 0;
                while (2 << h <= g[2] - g[1] + 1) h++;
                int best = Math.min(table[h][g[1] - 1], table[h][g[2] - (1 << h)]);
                for (int c = 0; c < count; c++) {
                    if (g[1] - 1 <= places[c] && places[c] < g[2]) best = Math.min(best, x[places[c]]);
                }
                answers[size++] = best;
            }
        }
        return Arrays.copyOf(answers, size);
    }

    /** queries = {1, k, u} or {2, a, b}. */
    static void check(int[] x, int[][] queries) throws Exception {
        int n = x.length, q = queries.length;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        long walked = 0, repaired = 0;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int v : x) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : queries) {
            boolean good = g.length == 3 && (g[0] == 1 && g[1] >= 1 && g[1] <= n && g[2] >= 1 && g[2] <= 1_000_000_000
                    || g[0] == 2 && g[1] >= 1 && g[1] <= g[2] && g[2] <= n);
            if (!good) throw new IllegalStateException("bad query: " + Arrays.toString(g));
            if (g[0] == 1) repaired += 2 * n;
            else walked += g[2] - g[1];
            in.append(g[0]).append(' ').append(g[1]).append(' ').append(g[2]).append('\n');
        }
        if (Math.max(walked, repaired) > mostSteps) return;
        int[] want = groups(x, queries);
        if (n <= 1200 && !Arrays.equals(want, plain(x, queries))) throw new IllegalStateException("the reference is wrong");
        compare(in.toString(), want);
    }

    static void check(int[] x, int[][] queries, int... expected) throws Exception {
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

    static int[][] randomQueries(Random random, int n, int q, int most, int changesOfTen) {
        int[][] g = new int[q][];
        for (int j = 0; j < q; j++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            g[j] = random.nextInt(10) < changesOfTen
                    ? new int[] {1, a, 1 + random.nextInt(most)} : new int[] {2, Math.min(a, b), Math.max(a, b)};
        }
        return g;
    }

    static int[] randomValues(Random random, int n, int most) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
        return x;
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
        check(cses, new int[][] {{2, 1, 4}, {2, 5, 6}, {1, 2, 3}, {2, 1, 4}}, 2, 1, 3);
        check(new int[] {4, 6, 2, 7, 5}, new int[][] {{2, 2, 5}, {1, 3, 9}, {2, 2, 5}, {1, 1, 1}, {2, 1, 5}}, 2, 5, 1);
        check(cses, new int[][] {{2, 2, 7}, {2, 2, 4}, {2, 1, 8}, {1, 5, 9}, {2, 2, 7}}, 1, 2, 1, 1);
        check(new int[] {7}, new int[][] {{2, 1, 1}, {1, 1, 9}, {2, 1, 1}}, 7, 9);
        check(new int[] {5, 1, 8}, new int[][] {{2, 1, 3}, {1, 2, 6}, {2, 1, 3}}, 1, 5);
        check(new int[] {2, 2, 6}, new int[][] {{1, 1, 9}, {2, 1, 3}, {1, 2, 9}, {2, 1, 3}}, 2, 6);
        check(new int[] {9, 8, 7, 6, 5}, new int[][] {{2, 4, 5}, {2, 5, 5}, {2, 1, 5}}, 5, 5, 5);
        check(new int[] {max, max}, new int[][] {{2, 1, 2}, {1, 1, max}, {2, 1, 1}}, max, max);
        check(new int[] {1, 2}, new int[][] {{1, 1, 5}});

        // Every range of small arrays, before and after a change
        Random random = new Random(1649);
        for (int n = 1; n <= 40; n++) {
            int[] x = randomValues(random, n, n % 2 == 0 ? 9 : max);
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
            check(randomValues(random, n, max), randomQueries(random, n, 5000, max, 5));
        }
        // Largest inputs: random, only questions about nearly everything, the only small value moves around
        for (int n : new int[] {131_072, 200_000}) {
            check(randomValues(random, n, max), randomQueries(random, n, 200_000, max, 5));
        }
        int n = 200_000;
        int[] x = new int[n];
        Arrays.fill(x, max);
        x[n - 1] = 1;
        int[][] longOnes = new int[n][], moving = new int[n][];
        for (int j = 0; j < n; j++) {
            longOnes[j] = new int[] {2, 1 + random.nextInt(3), n - random.nextInt(3)};
            moving[j] = j % 3 < 2 ? new int[] {1, 1 + (j % 3) * (n - 1), j % 2 == 0 ? max : 1 + j} : new int[] {2, 1, n};
        }
        check(x, longOnes);
        check(x, moving);
        System.out.println("PASS " + cases + " cases");
    }
}
