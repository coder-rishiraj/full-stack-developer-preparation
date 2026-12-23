import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Shortest Routes I page (run by `npm run problems:verify`).
 * Small maps: the expected distances come from Floyd-Warshall. All maps: the printed distances are proved
 * without a second shortest-path program. No flight may improve them, and every city except 1 needs a flight
 * that fits exactly. Lengths are positive, so following such flights backwards must end in city 1.
 * Slow rungs: the program with "relaxAll" gets only inputs with n * m up to 30 million, and the program with
 * "nearestOpen" only inputs with n up to 5,000. The others also run on 100,000 cities and 200,000 flights.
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

    static void validate(int n, int[][] flights) {
        int m = flights.length;
        if (n < 1 || n > 100_000 || m < 1 || m > 200_000) throw new IllegalStateException("bad size");
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int[] f : flights) {
            if (f[0] < 1 || f[1] < 1 || f[0] > n || f[1] > n) throw new IllegalStateException("bad city");
            if (f[2] < 1 || f[2] > 1_000_000_000) throw new IllegalStateException("bad length");
            next.get(f[0]).add(f[1]);
        }
        boolean[] seen = new boolean[n + 1];
        int[] stack = new int[n];
        int top = 0, count = 1;
        stack[top++] = 1;
        seen[1] = true;
        while (top > 0) {
            for (int b : next.get(stack[--top])) {
                if (seen[b]) continue;
                seen[b] = true;
                count++;
                stack[top++] = b;
            }
        }
        if (count < n) throw new IllegalStateException("a city cannot be reached");
    }

    static long[] byTable(int n, int[][] flights) {
        long far = Long.MAX_VALUE / 4;
        long[][] d = new long[n + 1][n + 1];
        for (int i = 1; i <= n; i++) {
            Arrays.fill(d[i], far);
            d[i][i] = 0;
        }
        for (int[] f : flights) d[f[0]][f[1]] = Math.min(d[f[0]][f[1]], f[2]);
        for (int k = 1; k <= n; k++) {
            for (int i = 1; i <= n; i++) {
                for (int j = 1; j <= n; j++) d[i][j] = Math.min(d[i][j], d[i][k] + d[k][j]);
            }
        }
        return Arrays.copyOfRange(d[1], 1, n + 1);
    }

    /** Proves that the distances (index 0 is city 1) are the shortest ones. */
    static void prove(int n, int[][] flights, long[] dist) {
        boolean[] exact = new boolean[n];
        for (int[] f : flights) {
            long d = dist[f[0] - 1] + f[2];
            if (d < dist[f[1] - 1]) throw new AssertionError("a flight to city " + f[1] + " improves the answer");
            if (d == dist[f[1] - 1]) exact[f[1] - 1] = true;
        }
        if (dist[0] != 0) throw new AssertionError("city 1 has distance " + dist[0]);
        for (int i = 1; i < n; i++) {
            if (!exact[i]) throw new AssertionError("no route has length " + dist[i] + " to city " + (i + 1));
        }
    }

    static void check(int n, int[][] flights, long... expected) throws Exception {
        validate(n, flights);
        int m = flights.length;
        long[] want = n <= 30 ? byTable(n, flights) : expected;
        if (expected.length > 0 && !Arrays.equals(want, expected)) {
            throw new IllegalStateException("wrong expectation: " + Arrays.toString(want));
        }
        if (has("relaxAll") && (long) n * m > 30_000_000) return;
        if (has("nearestOpen") && n > 5_000) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int[] f : flights) in.append(f[0]).append(' ').append(f[1]).append(' ').append(f[2]).append('\n');
        StringTokenizer out = new StringTokenizer(run(in.toString()));
        if (out.countTokens() != n) throw new AssertionError("expected " + n + " numbers, got " + out.countTokens());
        long[] got = new long[n];
        for (int i = 0; i < n; i++) got[i] = Long.parseLong(out.nextToken());
        if (want.length > 0 && !Arrays.equals(want, got)) {
            throw new AssertionError(in + "expected " + Arrays.toString(want) + ", got " + Arrays.toString(got));
        }
        prove(n, flights, got);
        cases++;
    }

    static void refuse(int n, int[][] flights) {
        try {
            validate(n, flights);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** A random tree away from city 1, so that every city can be reached, and random other flights. */
    static int[][] randomMap(Random rnd, int n, int m, int longest) {
        List<int[]> flights = new ArrayList<>();
        for (int b = 2; b <= n; b++) flights.add(new int[] {1 + rnd.nextInt(b - 1), b, 1 + rnd.nextInt(longest)});
        while (flights.size() < m) flights.add(new int[] {1 + rnd.nextInt(n), 1 + rnd.nextInt(n), 1 + rnd.nextInt(longest)});
        Collections.shuffle(flights, rnd);
        return flights.toArray(new int[0][]);
    }

    static final int BIG = 1_000_000_000;

    public static void main(String[] args) throws Exception {
        check(3, new int[][] {{1, 2, 6}, {1, 3, 2}, {3, 2, 3}, {1, 3, 4}}, 0, 5, 2);               // the CSES example
        check(5, new int[][] {{4, 5, 4}, {2, 4, 1}, {3, 2, 5}, {3, 4, 9}, {1, 2, 10}, {1, 3, 2}, {1, 3, 4}, {5, 3, 1}},
                0, 7, 2, 8, 12);                                                                    // the dry run
        // Edge cases of sections 3 and 7
        check(1, new int[][] {{1, 1, 1}}, 0);
        check(2, new int[][] {{1, 2, 7}, {1, 2, 3}, {1, 2, 5}}, 0, 3);
        check(3, new int[][] {{1, 2, 4}, {2, 2, 1}, {2, 1, 1}, {2, 3, 1}}, 0, 4, 5);
        check(4, new int[][] {{1, 2, 1}, {1, 3, 1}, {2, 4, 1}, {3, 4, 1}}, 0, 1, 1, 2);
        check(4, new int[][] {{1, 2, BIG}, {2, 3, BIG}, {3, 4, BIG}}, 0, BIG, 2L * BIG, 3L * BIG);

        refuse(2, new int[][] {{2, 1, 5}});
        refuse(2, new int[][] {{1, 2, 0}});
        refuse(2, new int[][] {{1, 3, 1}});
        refuse(2, new int[][] {{1, 2, BIG + 1}});
        refuse(1, new int[0][]);

        Random rnd = new Random(1671);
        for (int t = 0; t < 1500; t++) {
            int n = 1 + rnd.nextInt(t < 1000 ? 7 : 25);
            check(n, randomMap(rnd, n, Math.max(1, rnd.nextInt(4 * n)), t % 3 == 0 ? 3 : t % 3 == 1 ? 50 : BIG));
        }

        for (int n : new int[] {1_000, 5_000, 100_000}) {
            int[][] backwards = new int[n - 1][];                // a chain, the last flight first
            for (int a = 1; a < n; a++) backwards[n - 1 - a] = new int[] {a, a + 1, BIG};
            check(n, backwards);
            check(n, randomMap(rnd, n, 2 * n, BIG));
            // Chain 1..h; every city of it flies to city n, and each of these routes is better than the last one.
            // City n flies to all remaining cities.
            int h = n / 2;
            List<int[]> hub = new ArrayList<>();
            for (int a = 1; a < h; a++) hub.add(new int[] {a, a + 1, 1});
            for (int a = 1; a <= h; a++) hub.add(new int[] {a, n, 2 * (h - a) + 1});
            for (int b = h + 1; b < n; b++) hub.add(new int[] {n, b, 1});
            check(n, hub.toArray(new int[0][]));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
