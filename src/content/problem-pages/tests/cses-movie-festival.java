import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Movie Festival page (run by `npm run problems:verify`).
 * Expected answers come from the page, from a check of every subset (n up to 10), from a longest-chain
 * table over all pairs (n up to 400) and, for the largest inputs, from the way they are built.
 * Slow rungs get smaller inputs: the search over all plans (method "mostFrom") stops at n = 16, and
 * the repeated scan (method "earliestEnd") skips inputs where n * (answer + 1) passes 10^8.
 */
class Tests {
    static int cases = 0;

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

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static void check(int[][] movies, int expected) throws Exception {
        int n = movies.length;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad test case: n = " + n);
        for (int[] m : movies) {
            if (m[0] < 1 || m[0] >= m[1] || m[1] > 1_000_000_000) {
                throw new IllegalStateException("bad test case: movie " + Arrays.toString(m));
            }
        }
        if (has("mostFrom") && n > 16) return;
        if (has("earliestEnd") && (long) n * (expected + 1) > 100_000_000L) return;
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int[] m : movies) in.append(m[0]).append(' ').append(m[1]).append('\n');
        String got = run(in.toString()).trim();
        if (!got.equals(Integer.toString(expected))) {
            String shown = n <= 20 ? Arrays.deepToString(movies) : n + " movies";
            throw new AssertionError(shown + ": expected " + expected + ", got " + got);
        }
        cases++;
    }

    /** Independent brute force: every subset, every pair in it. */
    static int allSubsets(int[][] movies) {
        int best = 0;
        for (int set = 1; set < 1 << movies.length; set++) {
            boolean ok = true;
            for (int i = 0; i < movies.length && ok; i++) {
                for (int j = 0; j < i && ok; j++) {
                    if ((set >> i & 1) == 1 && (set >> j & 1) == 1) {
                        ok = movies[i][1] <= movies[j][0] || movies[j][1] <= movies[i][0];
                    }
                }
            }
            if (ok) best = Math.max(best, Integer.bitCount(set));
        }
        return best;
    }

    /** Independent reference for medium n: the longest chain that ends with each movie. */
    static int chains(int[][] movies) {
        int[][] byStart = movies.clone();
        Arrays.sort(byStart, (x, y) -> Integer.compare(x[0], y[0]));
        int[] length = new int[byStart.length];
        int best = 0;
        for (int i = 0; i < byStart.length; i++) {
            length[i] = 1;
            for (int j = 0; j < i; j++) {
                if (byStart[j][1] <= byStart[i][0]) length[i] = Math.max(length[i], length[j] + 1);
            }
            best = Math.max(best, length[i]);
        }
        return best;
    }

    static int[][] randomMovies(int n, int maxTime, int maxLength, Random random) {
        int[][] movies = new int[n][2];
        for (int[] m : movies) {
            m[0] = 1 + random.nextInt(maxTime - 1);
            m[1] = m[0] + 1 + random.nextInt(Math.min(maxLength, maxTime - m[0]));
        }
        return movies;
    }

    static void shuffle(int[][] a, Random random) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int[] t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    static void rejects(int[]... movies) throws Exception {
        try {
            check(movies, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    public static void main(String[] args) throws Exception {
        rejects();
        rejects(new int[] {5, 5});
        rejects(new int[] {0, 3});
        rejects(new int[] {6, 4});
        rejects(new int[] {1, 1_000_000_001});
        rejects(new int[200_001][2]);

        // The examples, the edge cases and the counterexamples of the page
        check(new int[][] {{3, 5}, {4, 9}, {5, 8}}, 2);
        check(new int[][] {{1, 9}, {8, 10}, {4, 7}, {2, 4}, {6, 8}}, 3);
        check(new int[][] {{7, 9}}, 1);
        check(new int[][] {{1, 1000}, {1, 1000}, {1, 1000}}, 1);
        check(new int[][] {{1, 10}, {2, 9}, {3, 8}, {4, 5}}, 1);
        check(new int[][] {{3, 4}, {1, 2}, {2, 3}}, 3);
        check(new int[][] {{2, 6}, {4, 6}, {1, 6}, {6, 7}}, 2);
        check(new int[][] {{1, 1_000_000_000}, {999_999_999, 1_000_000_000}, {1, 2}}, 2);
        check(new int[][] {{1, 5}, {4, 7}, {6, 10}}, 2);
        check(new int[][] {{1, 100}, {2, 3}, {4, 5}}, 2);

        Random random = new Random(11);
        for (int t = 0; t < 500; t++) {
            int[][] movies = randomMovies(1 + random.nextInt(9), 3 + random.nextInt(14), 1 + random.nextInt(8), random);
            int brute = allSubsets(movies);
            if (brute != chains(movies)) throw new IllegalStateException("the two references disagree");
            check(movies, brute);
        }
        for (int t = 0; t < 40; t++) {
            int max = t % 2 == 0 ? 1_000_000_000 : 300;
            int[][] movies = randomMovies(200 + random.nextInt(200), max, 1 + max / (2 + random.nextInt(60)), random);
            check(movies, chains(movies));
        }

        // The largest n: all watchable, all equal, all nested, and long movies over short ones
        for (int n : new int[] {16, 5_000, 200_000}) {
            int[][] touching = new int[n][];
            int[][] equal = new int[n][];
            int[][] nested = new int[n][];
            int[][] mixed = new int[n][];
            for (int i = 0; i < n; i++) {
                touching[i] = new int[] {1 + i * 4999, 1 + (i + 1) * 4999};
                equal[i] = new int[] {1, 1_000_000_000};
                nested[i] = new int[] {1 + i, 1_000_000_000 - i};
                int slot = i / 2 * 10;
                mixed[i] = i % 2 == 0 ? new int[] {slot + 3, slot + 5} : new int[] {slot + 1, slot + 14};
            }
            shuffle(touching, random);
            shuffle(mixed, random);
            check(touching, n);
            check(equal, 1);
            check(nested, 1);
            check(mixed, n / 2);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
