import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Movie Festival Queries page (run by `npm run problems:verify`).
 * Expected answers come from the page, from a check of every subset (n up to 8), from a table with one entry
 * per time for a fixed arrival, and, for the largest inputs, from the way they are built.
 * Slow rungs get smaller inputs: the greedy walk over all movies (method "walkAll") runs only when n * q is at
 * most 5 * 10^7, the walk along the next ends (method "countOneByOne") when the answers add up to at most that.
 * Every run fills arrays over 10^6 times, so the random cases put all possible queries into one input.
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

    static void check(int[][] movies, int[][] queries, int[] expected) throws Exception {
        int n = movies.length;
        int q = queries.length;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000 || expected.length != q) {
            throw new IllegalStateException("bad test case: n = " + n + ", q = " + q);
        }
        for (int[][] list : new int[][][] {movies, queries}) {
            for (int[] m : list) {
                if (m[0] < 1 || m[0] >= m[1] || m[1] > 1_000_000) {
                    throw new IllegalStateException("bad test case: pair " + Arrays.toString(m));
                }
            }
        }
        if (has("walkAll") && (long) n * q > 50_000_000L) return;
        if (has("countOneByOne") && Arrays.stream(expected).asLongStream().sum() > 50_000_000L) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int[] m : movies) in.append(m[0]).append(' ').append(m[1]).append('\n');
        for (int[] m : queries) in.append(m[0]).append(' ').append(m[1]).append('\n');
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != q) throw new AssertionError("expected " + q + " answers, got " + got.length);
        for (int i = 0; i < q; i++) {
            if (!got[i].equals(Integer.toString(expected[i]))) {
                String shown = n <= 20 ? Arrays.deepToString(movies) : n + " movies";
                throw new AssertionError(shown + ", query " + Arrays.toString(queries[i])
                        + ": expected " + expected[i] + ", got " + got[i]);
            }
        }
        cases++;
    }

    /** Independent brute force for one query: every subset, every pair in it. */
    static int allSubsets(int[][] movies, int arrive, int leave) {
        int best = 0;
        for (int set = 1; set < 1 << movies.length; set++) {
            boolean ok = true;
            for (int i = 0; i < movies.length && ok; i++) {
                if ((set >> i & 1) == 0) continue;
                ok = movies[i][0] >= arrive && movies[i][1] <= leave;
                for (int j = 0; j < i && ok; j++) {
                    if ((set >> j & 1) == 1) ok = movies[i][1] <= movies[j][0] || movies[j][1] <= movies[i][0];
                }
            }
            if (ok) best = Math.max(best, Integer.bitCount(set));
        }
        return best;
    }

    /** Independent reference: most[t] = the answer for this arrival and leaving time t, for all t. */
    static int[] fromArrival(int[][] movies, int arrive, int maxTime) {
        int[] first = new int[maxTime + 1];
        int[] next = new int[movies.length];
        Arrays.fill(first, -1);
        for (int i = 0; i < movies.length; i++) {
            next[i] = first[movies[i][1]];
            first[movies[i][1]] = i;
        }
        int[] most = new int[maxTime + 1];
        for (int t = arrive + 1; t <= maxTime; t++) {
            most[t] = most[t - 1];
            for (int i = first[t]; i != -1; i = next[i]) {
                if (movies[i][0] >= arrive) most[t] = Math.max(most[t], 1 + most[movies[i][0]]);
            }
        }
        return most;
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

    static int[][] allQueries(int maxTime) {
        int[][] queries = new int[maxTime * (maxTime - 1) / 2][];
        int at = 0;
        for (int a = 1; a <= maxTime; a++) {
            for (int b = a + 1; b <= maxTime; b++) queries[at++] = new int[] {a, b};
        }
        return queries;
    }

    static void rejects(int[][] movies, int[][] queries) throws Exception {
        try {
            check(movies, queries, new int[queries.length]);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    public static void main(String[] args) throws Exception {
        int[][] ok = {{1, 2}};
        rejects(new int[0][], ok);
        rejects(ok, new int[0][]);
        rejects(new int[][] {{5, 5}}, ok);
        rejects(ok, new int[][] {{7, 7}});
        rejects(ok, new int[][] {{1, 1_000_001}});
        rejects(new int[200_001][2], ok);

        // The examples, the edge cases and the counterexamples of the page
        check(new int[][] {{2, 5}, {6, 10}, {4, 7}, {9, 10}}, new int[][] {{5, 9}, {2, 10}, {7, 10}}, new int[] {0, 2, 1});
        int[][] second = {{7, 10}, {2, 4}, {5, 6}, {1, 3}, {8, 9}, {3, 5}, {6, 8}};
        check(second, new int[][] {{1, 10}, {2, 9}, {4, 8}, {9, 10}}, new int[] {5, 4, 2, 0});
        check(new int[][] {{3, 6}}, new int[][] {{3, 6}, {3, 5}, {4, 6}, {1, 1_000_000}}, new int[] {1, 0, 0, 1});
        check(new int[][] {{1, 1_000_000}}, new int[][] {{1, 1_000_000}, {999_999, 1_000_000}}, new int[] {1, 0});
        check(new int[][] {{2, 9}, {2, 4}, {2, 4}, {3, 5}}, new int[][] {{2, 9}, {1, 4}, {3, 9}}, new int[] {1, 1, 1});
        check(new int[][] {{1, 2}, {2, 3}, {3, 4}, {4, 5}}, new int[][] {{1, 5}, {2, 4}}, new int[] {4, 2});
        check(new int[][] {{999_999, 1_000_000}}, new int[][] {{1, 2}, {999_999, 1_000_000}}, new int[] {0, 1});

        Random random = new Random(14);
        for (int t = 0; t < 60; t++) {
            int maxTime = 4 + random.nextInt(11);
            int[][] movies = randomMovies(1 + random.nextInt(8), maxTime, 1 + random.nextInt(6), random);
            int[][] queries = allQueries(maxTime);
            int[] expected = new int[queries.length];
            for (int i = 0; i < queries.length; i++) {
                expected[i] = allSubsets(movies, queries[i][0], queries[i][1]);
                if (expected[i] != fromArrival(movies, queries[i][0], maxTime)[queries[i][1]]) {
                    throw new IllegalStateException("the two references disagree");
                }
            }
            check(movies, queries, expected);
        }
        for (int t = 0; t < 8; t++) {
            int maxTime = 150;
            int[][] movies = randomMovies(20 + random.nextInt(600), maxTime, 1 + random.nextInt(40), random);
            int[][] queries = allQueries(maxTime);
            shuffle(queries, random);
            int[][] table = new int[maxTime + 1][];
            for (int a = 1; a <= maxTime; a++) table[a] = fromArrival(movies, a, maxTime);
            int[] expected = new int[queries.length];
            for (int i = 0; i < queries.length; i++) expected[i] = table[queries[i][0]][queries[i][1]];
            check(movies, queries, expected);
        }

        // The largest n, q and times: random movies, then a chain of 200,000 movies
        int size = 200_000;
        int[][] big = randomMovies(size, 1_000_000, 60, random);
        int[] arrivals = {1, 2, 333_333, 900_000};
        int[][] queries = new int[size][];
        int[] expected = new int[size];
        int[][] table = new int[arrivals.length][];
        for (int i = 0; i < arrivals.length; i++) table[i] = fromArrival(big, arrivals[i], 1_000_000);
        for (int i = 0; i < size; i++) {
            int which = i % arrivals.length;
            int a = arrivals[which];
            queries[i] = new int[] {a, a + 1 + random.nextInt(1_000_000 - a)};
            expected[i] = table[which][queries[i][1]];
        }
        check(big, queries, expected);
        check(big, Arrays.copyOf(queries, 200), Arrays.copyOf(expected, 200));
        int[][] chain = new int[size][];
        for (int i = 0; i < size; i++) {
            chain[i] = new int[] {1 + i * 5 - (i == 0 ? 0 : 1), 5 + i * 5};   // 1-5, 5-10, 10-15, ...
            queries[i] = new int[] {1, 1_000_000};
            expected[i] = size;
        }
        shuffle(chain, random);
        check(chain, queries, expected);
        check(chain, Arrays.copyOf(queries, 200), Arrays.copyOf(expected, 200));
        System.out.println("PASS " + cases + " cases");
    }
}
