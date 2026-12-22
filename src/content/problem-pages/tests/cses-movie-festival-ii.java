import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Movie Festival II page (run by `npm run problems:verify`).
 * Expected answers come from the page, from trying every assignment (at most about 10^5 of them), from a
 * sweep that drops the movie with the latest end whenever more than k overlap (n * k up to 10^7), and, for
 * the largest inputs, from the way they are built.
 * Slow rungs get smaller inputs: the search over all assignments (method "assign") runs only when
 * (k + 1)^n is at most 10^6; the scan over all members (method "latestFree") when n * k is at most 5 * 10^7.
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

    static void check(int[][] movies, int k, int expected) throws Exception {
        int n = movies.length;
        if (n < 1 || n > 200_000 || k < 1 || k > n) {
            throw new IllegalStateException("bad test case: n = " + n + ", k = " + k);
        }
        for (int[] m : movies) {
            if (m[0] < 1 || m[0] >= m[1] || m[1] > 1_000_000_000) {
                throw new IllegalStateException("bad test case: movie " + Arrays.toString(m));
            }
        }
        if (has("assign") && Math.pow(k + 1, n) > 1_000_000) return;
        if (has("latestFree") && (long) n * k > 50_000_000L) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(k).append('\n');
        for (int[] m : movies) in.append(m[0]).append(' ').append(m[1]).append('\n');
        String got = run(in.toString()).trim();
        if (!got.equals(Integer.toString(expected))) {
            String shown = n <= 20 ? Arrays.deepToString(movies) : n + " movies";
            throw new AssertionError(shown + ", k = " + k + ": expected " + expected + ", got " + got);
        }
        cases++;
    }

    /** Independent brute force: movie i goes to one of the k members or to nobody. */
    static int everyAssignment(int[][] movies, int k, int i, int[] who) {
        if (i == movies.length) return 0;
        who[i] = -1;
        int best = everyAssignment(movies, k, i + 1, who);
        for (int m = 0; m < k; m++) {
            boolean ok = true;
            for (int j = 0; j < i && ok; j++) {
                if (who[j] == m) ok = movies[i][1] <= movies[j][0] || movies[j][1] <= movies[i][0];
            }
            if (!ok) continue;
            who[i] = m;
            best = Math.max(best, 1 + everyAssignment(movies, k, i + 1, who));
        }
        return best;
    }

    /** Independent reference: in order of start, keep at most k running, drop the latest end. */
    static int sweep(int[][] movies, int k) {
        int[][] byStart = movies.clone();
        Arrays.sort(byStart, (x, y) -> Integer.compare(x[0], y[0]));
        int[] running = new int[k + 1];
        int size = 0;
        int dropped = 0;
        for (int[] m : byStart) {
            int kept = 0;
            for (int i = 0; i < size; i++) if (running[i] > m[0]) running[kept++] = running[i];
            size = kept;
            running[size++] = m[1];
            if (size > k) {
                int latest = 0;
                for (int i = 1; i < size; i++) if (running[i] > running[latest]) latest = i;
                running[latest] = running[--size];
                dropped++;
            }
        }
        return movies.length - dropped;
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

    static void rejects(int k, int[]... movies) throws Exception {
        try {
            check(movies, k, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    public static void main(String[] args) throws Exception {
        rejects(1);
        rejects(0, new int[] {1, 2});
        rejects(2, new int[] {1, 2});
        rejects(1, new int[] {5, 5});
        rejects(1, new int[] {1, 1_000_000_001});
        rejects(1, new int[200_001][2]);

        // The examples, the edge cases and the counterexamples of the page
        check(new int[][] {{1, 5}, {8, 10}, {3, 6}, {2, 5}, {6, 9}}, 2, 4);
        int[][] second = {{1, 3}, {2, 5}, {6, 8}, {4, 9}, {2, 6}, {9, 12}};
        check(second, 2, 5);
        check(second, 1, 3);
        check(second, 6, 6);
        check(new int[][] {{4, 6}}, 1, 1);
        check(new int[][] {{3, 5}, {4, 9}, {5, 8}}, 1, 2);
        check(new int[][] {{1, 9}, {2, 8}, {3, 7}}, 3, 3);
        check(new int[][] {{2, 7}, {2, 7}, {2, 7}, {2, 7}}, 2, 2);
        check(new int[][] {{1, 4}, {1, 4}, {4, 6}, {4, 6}}, 2, 4);
        check(new int[][] {{1, 1_000_000_000}, {999_999_999, 1_000_000_000}}, 1, 1);
        check(new int[][] {{1, 3}, {2, 5}, {6, 8}, {4, 9}}, 2, 4);

        Random random = new Random(13);
        for (int t = 0; t < 600; t++) {
            int n = 1 + random.nextInt(7);
            int k = 1 + random.nextInt(Math.min(n, 4));
            int[][] movies = randomMovies(n, 4 + random.nextInt(12), 1 + random.nextInt(8), random);
            int brute = everyAssignment(movies, k, 0, new int[n]);
            if (brute != sweep(movies, k)) throw new IllegalStateException("the two references disagree");
            check(movies, k, brute);
        }
        for (int t = 0; t < 40; t++) {
            int n = 200 + random.nextInt(2_000);
            int k = 1 + random.nextInt(t % 2 == 0 ? 10 : n / 4);
            int max = t % 3 == 0 ? 1_000_000_000 : 500;
            int[][] movies = randomMovies(n, max, 1 + max / (1 + random.nextInt(20)), random);
            check(movies, k, sweep(movies, k));
        }

        // The largest n
        int n = 200_000;
        int[][] big = randomMovies(n, 1_000_000_000, 100_000, random);
        check(big, 10, sweep(big, 10));
        check(big, 40, sweep(big, 40));
        check(big, n, n);
        int[][] equal = new int[n][];
        int[][] layers = new int[n][];
        for (int i = 0; i < n; i++) {
            equal[i] = new int[] {1, 1_000_000_000};
            int slot = i / 1_000;                        // 200 slots with 1,000 equal movies each
            layers[i] = new int[] {1 + slot * 100, 101 + slot * 100};
        }
        shuffle(layers, random);
        check(equal, 1, 1);
        check(equal, 100_000, 100_000);
        check(layers, 700, 140_000);
        check(layers, 1_000, 200_000);
        check(layers, 200, 40_000);
        System.out.println("PASS " + cases + " cases");
    }
}
