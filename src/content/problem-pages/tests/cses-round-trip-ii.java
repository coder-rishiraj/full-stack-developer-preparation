import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Round Trip II page (run by `npm run problems:verify`).
 * Any round trip is accepted: the checker wants k cities, the first equal to the last, all others
 * different, at least two different cities, and a flight for every step.
 * Whether a trip exists comes from Floyd-Warshall for small graphs, and from the construction for large ones.
 * Slow rung: one search per city (method "tripFrom") gets at most 2,000 cities.
 */
class Tests {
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

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static String cut(String s) {
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    static String text(int n, int[][] edges) {
        StringBuilder sb = new StringBuilder().append(n).append(' ').append(edges.length).append('\n');
        for (int[] e : edges) sb.append(e[0]).append(' ').append(e[1]).append('\n');
        return sb.toString();
    }

    static int[] e(int a, int b) {
        return new int[] {a, b};
    }

    /** reach[a][b]: there is a way with at least one edge from a to b (Floyd-Warshall). */
    static boolean[][] closure(int n, int[][] edges) {
        boolean[][] reach = new boolean[n + 1][n + 1];
        for (int[] e : edges) reach[e[0]][e[1]] = true;
        for (int k = 1; k <= n; k++) {
            for (int i = 1; i <= n; i++) {
                for (int j = 1; j <= n; j++) reach[i][j] |= reach[i][k] && reach[k][j];
            }
        }
        return reach;
    }

    static boolean cyclic(int n, int[][] edges) {
        boolean[][] reach = closure(n, edges);
        for (int v = 1; v <= n; v++) if (reach[v][v]) return true;
        return false;
    }

    static void validate(int n, int[][] edges) {
        if (n < 1 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (edges.length < 1 || edges.length > 200_000) throw new IllegalStateException("bad m: " + edges.length);
        for (int[] e : edges) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("no such city");
            if (e[0] == e[1]) throw new IllegalStateException("a flight to the same city");
        }
    }

    static void check(int n, int[][] edges, boolean possible) throws Exception {
        validate(n, edges);
        if (n <= 60 && cyclic(n, edges) != possible) throw new IllegalStateException("the test is wrong: " + cut(text(n, edges)));
        if (slow && n > 2_000) return;
        String input = text(n, edges);
        String[] out = run(input).trim().split("\\s+");
        String got = cut(input) + "got " + cut(String.join(" ", out)) + ": ";
        if (!possible) {
            if (out.length != 1 || !out[0].equals("IMPOSSIBLE")) throw new AssertionError(got + "expected IMPOSSIBLE");
        } else {
            if (out[0].equals("IMPOSSIBLE")) throw new AssertionError(got + "there is a round trip");
            int k = Integer.parseInt(out[0]);
            if (k < 3 || out.length != k + 1) throw new AssertionError(got + "wrong number of cities");
            if (!out[1].equals(out[k])) throw new AssertionError(got + "does not return to the start");
            Set<Long> flights = new HashSet<>();
            for (int[] e : edges) flights.add((long) e[0] << 32 | e[1]);
            Set<Integer> visited = new HashSet<>();
            for (int i = 1; i < k; i++) {
                int a = Integer.parseInt(out[i]), b = Integer.parseInt(out[i + 1]);
                if (!visited.add(a)) throw new AssertionError(got + "city " + a + " twice");
                if (!flights.contains((long) a << 32 | b)) throw new AssertionError(got + "no flight " + a + " -> " + b);
            }
        }
        cases++;
    }

    static void refuse(int n, int[]... edges) throws Exception {
        try {
            check(n, edges, false);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        slow = has("tripFrom");
        refuse(1, e(1, 1));
        refuse(3);
        refuse(3, e(1, 4));
        refuse(3, e(2, 2));
        refuse(2, e(1, 2), e(2, 1));          // there is a trip, but the test would claim there is none

        // Examples, dry runs and edge cases on the page
        check(4, new int[][] {{1, 3}, {2, 1}, {2, 4}, {3, 2}, {3, 4}}, true);
        check(6, new int[][] {{1, 2}, {2, 3}, {1, 4}, {4, 3}, {4, 5}, {5, 6}, {6, 4}}, true);
        check(2, new int[][] {{1, 2}, {2, 1}}, true);
        check(2, new int[][] {{1, 2}}, false);
        check(2, new int[][] {{1, 2}, {1, 2}}, false);
        check(3, new int[][] {{1, 2}, {2, 3}, {1, 3}}, false);
        check(4, new int[][] {{1, 2}, {1, 3}, {2, 4}, {3, 4}}, false);
        check(5, new int[][] {{1, 2}, {3, 4}, {4, 5}, {5, 3}}, true);
        check(5, new int[][] {{1, 2}, {2, 3}, {3, 1}, {3, 4}, {4, 5}}, true);
        check(5, new int[][] {{1, 2}, {2, 3}, {3, 4}, {4, 2}, {4, 5}}, true);
        check(4, new int[][] {{1, 2}, {2, 3}, {3, 4}, {4, 1}}, true);

        Random random = new Random(31);
        for (int t = 0; t < 2000; t++) {
            int n = 2 + random.nextInt(9);
            int m = 1 + random.nextInt(t % 3 == 0 ? 3 * n : n);
            int[][] edges = new int[m][];
            for (int i = 0; i < m; i++) {
                int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
                while (a == b) b = 1 + random.nextInt(n);
                edges[i] = e(a, b);
            }
            check(n, edges, cyclic(n, edges));
        }

        for (int n : new int[] {1_000, 100_000}) {
            int[][] chain = new int[n - 1][], ring = new int[n][], tail = new int[n][];
            for (int i = 1; i < n; i++) chain[i - 1] = ring[i - 1] = tail[i - 1] = e(i, i + 1);
            ring[n - 1] = e(n, 1);
            tail[n - 1] = e(n, n - 1);        // a long way in, and a small circle at its end
            check(n, chain, false);
            check(n, ring, true);
            check(n, tail, true);
            int m = 2 * n;
            int[][] edges = new int[m][];
            for (int i = 0; i < m; i++) {
                int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
                while (a == b) b = 1 + random.nextInt(n);
                edges[i] = e(Math.max(a, b), Math.min(a, b));
            }
            check(n, edges, false);
            edges[m / 2] = e(edges[0][1], edges[0][0]);
            check(n, edges, true);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
