import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Message Route page (run by `npm run problems:verify`).
 * Any shortest route is accepted: the checker tests the number of computers, both ends and every
 * connection. The expected number comes from all-pairs distances (Floyd-Warshall) for small graphs,
 * and from the construction for large ones.
 * Slow rungs: the search over all routes (method "extend") gets at most 10 computers, or a tree of
 * at most 1,000. The rounds over all connections (method "improve") skip the one graph that needs
 * about n rounds at full size.
 */
class Tests {
    static final int IMPOSSIBLE = 0;
    static int cases = 0;
    static boolean allRoutes, rounds;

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

    static long key(int a, int b) {
        return (long) Math.min(a, b) << 32 | Math.max(a, b);
    }

    static Set<Long> validate(int n, int[][] edges) {
        if (n < 2 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (edges.length < 1 || edges.length > 200_000) throw new IllegalStateException("bad m: " + edges.length);
        Set<Long> connections = new HashSet<>();
        for (int[] e : edges) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("no such computer");
            if (e[0] == e[1]) throw new IllegalStateException("connection from a computer to itself");
            if (!connections.add(key(e[0], e[1]))) throw new IllegalStateException("connection given twice");
        }
        return connections;
    }

    /** Computers on a shortest route from 1 to n, by Floyd-Warshall. 0 if there is no route. */
    static int brute(int n, int[][] edges) {
        int[][] d = new int[n + 1][n + 1];
        for (int[] row : d) java.util.Arrays.fill(row, 1_000_000);
        for (int[] e : edges) d[e[0]][e[1]] = d[e[1]][e[0]] = 1;
        for (int k = 1; k <= n; k++) {
            for (int i = 1; i <= n; i++) {
                for (int j = 1; j <= n; j++) d[i][j] = Math.min(d[i][j], d[i][k] + d[k][j]);
            }
        }
        return d[1][n] >= 1_000_000 ? IMPOSSIBLE : d[1][n] + 1;
    }

    static void check(int n, int[][] edges, int want) throws Exception {
        Set<Long> connections = validate(n, edges);
        if (n <= 60 && brute(n, edges) != want) throw new IllegalStateException("the test is wrong: " + cut(text(n, edges)));
        if (allRoutes && n > 10 && (edges.length >= n || n > 1000)) return;
        String input = text(n, edges);
        String[] out = run(input).trim().split("\\s+");
        if (want == IMPOSSIBLE) {
            if (out.length != 1 || !out[0].equals("IMPOSSIBLE")) throw new AssertionError(cut(input) + "expected IMPOSSIBLE, got " + cut(String.join(" ", out)));
        } else {
            String got = cut(input) + "got " + cut(String.join(" ", out)) + ": ";
            if (!out[0].equals("" + want)) throw new AssertionError(got + "expected " + want + " computers");
            if (out.length != want + 1) throw new AssertionError(got + "the number does not fit the route");
            if (!out[1].equals("1") || !out[want].equals("" + n)) throw new AssertionError(got + "wrong end");
            for (int i = 1; i < want; i++) {
                if (!connections.contains(key(Integer.parseInt(out[i]), Integer.parseInt(out[i + 1])))) {
                    throw new AssertionError(got + "no connection " + out[i] + "-" + out[i + 1]);
                }
            }
        }
        cases++;
    }

    static void refuse(int n, int[]... edges) throws Exception {
        try {
            check(n, edges, IMPOSSIBLE);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] e(int a, int b) {
        return new int[] {a, b};
    }

    public static void main(String[] args) throws Exception {
        allRoutes = has("extend");
        rounds = has("improve");
        refuse(1, e(1, 1));
        refuse(3);
        refuse(3, e(1, 4));
        refuse(3, e(2, 2));
        refuse(3, e(1, 2), e(2, 1));

        // Examples, dry runs and edge cases on the page
        check(5, new int[][] {{1, 2}, {1, 3}, {1, 4}, {2, 3}, {5, 4}}, 3);
        check(6, new int[][] {{1, 2}, {2, 3}, {3, 6}, {2, 4}, {4, 6}, {1, 4}}, 3);
        check(2, new int[][] {{1, 2}}, 2);
        check(2, new int[][] {{2, 1}}, 2);
        check(3, new int[][] {{1, 2}}, IMPOSSIBLE);
        check(3, new int[][] {{2, 3}}, IMPOSSIBLE);
        check(4, new int[][] {{1, 2}, {2, 3}, {3, 1}}, IMPOSSIBLE);
        check(4, new int[][] {{1, 2}, {2, 3}, {3, 4}, {1, 4}}, 2);
        check(4, new int[][] {{1, 2}, {1, 3}, {2, 4}, {3, 4}}, 3);
        check(4, new int[][] {{3, 4}, {2, 3}, {1, 2}}, 4);

        // Random small graphs, dense and sparse
        Random random = new Random(29);
        for (int t = 0; t < 800; t++) {
            int n = 2 + random.nextInt(allRoutes ? 6 : 11);
            List<int[]> all = new ArrayList<>();
            for (int a = 1; a <= n; a++) {
                for (int b = a + 1; b <= n; b++) all.add(random.nextBoolean() ? e(a, b) : e(b, a));
            }
            Collections.shuffle(all, random);
            int[][] edges = all.subList(0, 1 + random.nextInt(t % 2 == 0 ? all.size() : Math.min(all.size(), n + 1))).toArray(new int[0][]);
            check(n, edges, brute(n, edges));
        }

        // A chain, and the same chain with the connections from the far end first
        for (int n : new int[] {500, 100_000}) {
            int[][] chain = new int[n - 1][], back = new int[n - 1][];
            for (int i = 1; i < n; i++) {
                chain[i - 1] = e(i, i + 1);
                back[n - 1 - i] = e(i, i + 1);
            }
            check(n, chain, n);
            if (!rounds || n < 1000) check(n, back, n);
        }
        // Connections i-(i+1) and i-(i+2): 199,997 connections, and every step can skip one computer
        int n = 100_000, k = 0;
        int[][] skip = new int[2 * n - 3][];
        for (int i = 1; i < n; i++) skip[k++] = e(i, i + 1);
        for (int i = 1; i < n - 1; i++) skip[k++] = e(i, i + 2);
        check(n, skip, 50_001);
        // One hub with n - 2 neighbours, and computer n behind the last of them
        int[][] hub = new int[n - 1][];
        for (int i = 2; i < n; i++) hub[i - 2] = e(i, 1);
        hub[n - 2] = e(n, n - 1);
        check(n, hub, 3);
        hub[n - 2] = e(2, 3);
        check(n, hub, IMPOSSIBLE);
        System.out.println("PASS " + cases + " cases");
    }
}
