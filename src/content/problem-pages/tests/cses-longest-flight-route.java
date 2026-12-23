import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Longest Flight Route page (run by `npm run problems:verify`).
 * Any longest route is accepted: the checker tests the number, both ends and every flight. The
 * expected number comes from paths of exactly 0, 1, 2, ... flights for small networks, and from the
 * construction for large ones.
 * Slow rungs: the search over all routes (method "extend") gets at most 14 cities, or a chain of at
 * most 1,000. The recursive rung (method "longestFrom") skips routes with more than 3,000 cities,
 * because it calls itself once per city on the route.
 */
class Tests {
    static final int IMPOSSIBLE = 0;
    static int cases = 0;
    static boolean allRoutes, recursive;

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

    /** Takes away nodes without incoming edges, round by round. A cycle can never be taken away. */
    static boolean hasCycle(int n, int[][] edges) {
        int[] in = new int[n + 1], first = new int[n + 1], next = new int[edges.length + 1], stack = new int[n + 1];
        for (int i = 0; i < edges.length; i++) {
            in[edges[i][1]]++;
            next[i + 1] = first[edges[i][0]];
            first[edges[i][0]] = i + 1;
        }
        int size = 0, gone = 0;
        for (int v = 1; v <= n; v++) if (in[v] == 0) stack[size++] = v;
        while (size > 0) {
            int u = stack[--size];
            gone++;
            for (int i = first[u]; i != 0; i = next[i]) if (--in[edges[i - 1][1]] == 0) stack[size++] = edges[i - 1][1];
        }
        return gone < n;
    }

    /** m random edges on n nodes along a random hidden order, so there is no cycle. */
    static int[][] randomDag(int n, int m, Random random) {
        int[] name = new int[n];
        for (int i = 0; i < n; i++) name[i] = i + 1;
        for (int i = n - 1; i > 0; i--) {
            int j = random.nextInt(i + 1), t = name[i];
            name[i] = name[j];
            name[j] = t;
        }
        int[][] edges = new int[m][];
        for (int i = 0; i < m; i++) {
            int a = random.nextInt(n), b = random.nextInt(n - 1);
            if (b >= a) b++;
            edges[i] = new int[] {name[Math.min(a, b)], name[Math.max(a, b)]};
        }
        return edges;
    }

    static void validate(int n, int[][] edges) {
        if (n < 2 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (edges.length < 1 || edges.length > 200_000) throw new IllegalStateException("bad m: " + edges.length);
        for (int[] e : edges) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("no such node");
            if (e[0] == e[1]) throw new IllegalStateException("edge from a node to itself");
        }
        if (hasCycle(n, edges)) throw new IllegalStateException("the graph has a cycle");
    }

    /** Most cities on a route: which cities can be reached with exactly d flights, for every d? */
    static int brute(int n, int[][] edges) {
        boolean[] now = new boolean[n + 1];
        now[1] = true;
        int best = IMPOSSIBLE;
        for (int d = 1; d < n; d++) {
            boolean[] later = new boolean[n + 1];
            for (int[] e : edges) if (now[e[0]]) later[e[1]] = true;
            now = later;
            if (now[n]) best = d + 1;
        }
        return best;
    }

    static void check(int n, int[][] edges, int want) throws Exception {
        validate(n, edges);
        if (n <= 60 && brute(n, edges) != want) throw new IllegalStateException("the test is wrong: " + cut(text(n, edges)));
        if (allRoutes && n > 14 && (n > 1000 || edges.length >= n)) return;
        if (recursive && n > 3000 && want > 3000) return;
        String input = text(n, edges);
        String[] out = run(input).trim().split("\\s+");
        String got = cut(input) + "got " + cut(String.join(" ", out)) + ": ";
        if (want == IMPOSSIBLE) {
            if (out.length != 1 || !out[0].equals("IMPOSSIBLE")) throw new AssertionError(got + "expected IMPOSSIBLE");
        } else {
            if (!out[0].equals("" + want)) throw new AssertionError(got + "expected " + want + " cities");
            if (out.length != want + 1) throw new AssertionError(got + "the number does not fit the route");
            if (!out[1].equals("1") || !out[want].equals("" + n)) throw new AssertionError(got + "wrong end");
            Set<Long> flights = new HashSet<>();
            for (int[] e : edges) flights.add((long) e[0] << 32 | e[1]);
            for (int i = 1; i < want; i++) {
                if (!flights.contains(Long.parseLong(out[i]) << 32 | Long.parseLong(out[i + 1]))) {
                    throw new AssertionError(got + "no flight from " + out[i] + " to " + out[i + 1]);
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
        recursive = has("longestFrom");
        refuse(1, e(1, 1));
        refuse(3);
        refuse(3, e(1, 4));
        refuse(3, e(2, 2));
        refuse(3, e(1, 2), e(2, 3), e(3, 1));

        // Examples, dry runs and edge cases on the page
        check(5, new int[][] {{1, 2}, {2, 5}, {1, 3}, {3, 4}, {4, 5}}, 4);
        check(6, new int[][] {{1, 6}, {1, 2}, {1, 4}, {4, 2}, {2, 6}, {3, 5}, {5, 4}}, 4);
        check(2, new int[][] {{1, 2}}, 2);
        check(2, new int[][] {{2, 1}}, IMPOSSIBLE);
        check(3, new int[][] {{1, 2}}, IMPOSSIBLE);
        check(4, new int[][] {{2, 3}, {3, 4}, {1, 4}}, 2);
        check(4, new int[][] {{1, 4}, {4, 2}, {2, 3}}, 2);
        check(4, new int[][] {{1, 2}, {1, 3}, {2, 4}, {3, 4}}, 3);
        check(3, new int[][] {{1, 3}, {1, 3}, {1, 2}, {2, 3}, {2, 3}}, 3);

        // Random small networks; the numbers are not in flight order
        Random random = new Random(30);
        for (int t = 0; t < 1000; t++) {
            int n = 2 + random.nextInt(allRoutes ? 9 : 14);
            int[][] edges = randomDag(n, 1 + random.nextInt(2 * n), random);
            check(n, edges, brute(n, edges));
        }
        // Every flight from a smaller to a larger number: 2^(n-2) routes
        for (int n = 2; n <= 14; n++) {
            List<int[]> all = new ArrayList<>();
            for (int a = 1; a <= n; a++) for (int b = a + 1; b <= n; b++) all.add(e(a, b));
            check(n, all.toArray(new int[0][]), n);
        }

        // One long chain, forwards; and a chain whose numbers in the middle run backwards
        for (int n : new int[] {1000, 3000, 100_000}) {
            int[][] chain = new int[n - 1][], mixed = new int[n - 1][];
            for (int i = 1; i < n; i++) chain[i - 1] = e(i, i + 1);
            mixed[0] = e(1, n - 1);
            for (int i = n - 1; i > 2; i--) mixed[n - i] = e(i, i - 1);
            mixed[n - 2] = e(2, n);
            check(n, chain, n);
            check(n, mixed, n);
        }
        // Largest input: i -> i+1 and i -> i+2 on 100,000 cities (199,997 flights)
        int n = 100_000, k = 0;
        int[][] skip = new int[2 * n - 3][];
        for (int i = 1; i < n; i++) skip[k++] = e(i, i + 1);
        for (int i = 1; i < n - 1; i++) skip[k++] = e(i, i + 2);
        check(n, skip, n);
        // A wide network: city 1 -> 99,998 cities -> city n
        int[][] wide = new int[2 * (n - 2)][];
        for (int i = 2; i < n; i++) {
            wide[2 * i - 4] = e(1, i);
            wide[2 * i - 3] = e(i, n);
        }
        check(n, wide, 3);
        System.out.println("PASS " + cases + " cases");
    }
}
