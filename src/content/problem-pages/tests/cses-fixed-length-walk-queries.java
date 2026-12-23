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
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Fixed Length Walk Queries page (run by `npm run problems:verify`).
 * On small graphs the answers come from a table "walk of exactly x turns from a to b exists", filled turn
 * by turn. For large cycles and paths the answer follows from the two directions or from the parity.
 * Slow rungs: simulating every turn (method "possibleNodes") gets x up to 60 only. One search per query
 * (method "possible") gets at most 300 queries on the large graphs.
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

    static int[] numbers(String text) {
        StringTokenizer st = new StringTokenizer(text);
        int[] list = new int[st.countTokens()];
        for (int i = 0; i < list.length; i++) list[i] = Integer.parseInt(st.nextToken());
        return list;
    }

    interface Attempt {
        void run() throws Exception;
    }

    static void refuse(String what, Attempt attempt) throws Exception {
        try {
            attempt.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + what);
    }

    /** Different edges, no loops, all nodes in range. */
    static void requireSimple(int n, int[][] edges) {
        Set<Long> seen = new HashSet<>();
        for (int[] e : edges) {
            int a = Math.min(e[0], e[1]), b = Math.max(e[0], e[1]);
            if (a < 1 || b > n || a == b || !seen.add(a * 1_000_000L + b)) throw new IllegalStateException("bad edge " + a + "-" + b);
        }
    }

    static int[][] randomEdges(Random random, int n, int m) {
        Set<Long> seen = new HashSet<>();
        List<int[]> edges = new ArrayList<>();
        while (edges.size() < m) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            if (a != b && seen.add(Math.min(a, b) * 1_000_000L + Math.max(a, b))) edges.add(new int[] {a, b});
        }
        return edges.toArray(new int[0][]);
    }

    /** 1-2-...-n, and back to 1 if closed. */
    static int[][] line(int n, boolean closed) {
        int[][] edges = new int[closed ? n : n - 1][];
        for (int i = 0; i < edges.length; i++) edges[i] = new int[] {i + 1, (i + 1) % n + 1};
        return edges;
    }

    static void requireConnected(int n, int[][] edges) {
        int[] group = new int[n + 1];
        for (int v = 1; v <= n; v++) group[v] = v;
        int parts = n;
        for (int[] e : edges) {
            int a = e[0], b = e[1];
            while (group[a] != a) a = group[a];
            while (group[b] != b) b = group[b];
            if (a != b) parts--;
            group[a] = b;
        }
        if (parts != 1) throw new IllegalStateException("the graph is not connected");
    }

    static void check(int n, int[][] edges, int[][] queries, boolean[] expected) throws Exception {
        if (n < 2 || n > 2_500 || edges.length > 5_000 || queries.length < 1 || queries.length > 100_000) throw new IllegalStateException("outside the limits");
        requireSimple(n, edges);
        requireConnected(n, edges);
        StringBuilder in = new StringBuilder(n + " " + edges.length + " " + queries.length + "\n");
        for (int[] e : edges) in.append(e[0]).append(' ').append(e[1]).append('\n');
        for (int[] q : queries) {
            if (q[0] < 1 || q[0] > n || q[1] < 1 || q[1] > n || q[2] < 0 || q[2] > 1_000_000_000) throw new IllegalStateException("bad query");
            in.append(q[0]).append(' ').append(q[1]).append(' ').append(q[2]).append('\n');
        }
        String[] out = run(in.toString()).trim().split("\\s+");
        if (out.length != queries.length) throw new AssertionError("expected " + queries.length + " lines but got " + out.length);
        for (int i = 0; i < out.length; i++) {
            if (!out[i].equals(expected[i] ? "YES" : "NO")) {
                int[] q = queries[i];
                throw new AssertionError("n = " + n + ", query " + q[0] + " " + q[1] + " " + q[2] + ": got " + out[i]);
            }
        }
        cases++;
    }

    /** All queries with x up to "most", answered by a table that is filled turn by turn. */
    static void checkAll(int n, int[][] edges, int most) throws Exception {
        List<int[]> queries = new ArrayList<>();
        boolean[] expected = new boolean[n * n * (most + 1)];
        int filled = 0;
        for (int a = 1; a <= n; a++) {
            boolean[] now = new boolean[n + 1];
            now[a] = true;
            for (int x = 0; x <= most; x++) {
                for (int b = 1; b <= n; b++) {
                    queries.add(new int[] {a, b, x});
                    expected[filled++] = now[b];
                }
                boolean[] after = new boolean[n + 1];
                for (int[] e : edges) {
                    after[e[0]] |= now[e[1]];
                    after[e[1]] |= now[e[0]];
                }
                now = after;
            }
        }
        check(n, edges, queries.toArray(new int[0][]), expected);
    }

    /** A cycle or a path 1..n with random queries. */
    static void checkLarge(Random random, int n, boolean closed, int q, int most) throws Exception {
        int[][] queries = new int[q][];
        boolean[] expected = new boolean[q];
        for (int i = 0; i < q; i++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            int x = random.nextInt(3) == 0 ? Math.min(most, random.nextInt(2 * n)) : random.nextInt(most) + 1;
            if (i == 0) x = most;
            queries[i] = new int[] {a, b, x};
            int one = Math.abs(a - b), two = n - one;
            expected[i] = one <= x && (x - one) % 2 == 0 || closed && two <= x && (x - two) % 2 == 0;
        }
        check(n, line(n, closed), queries, expected);
    }

    public static void main(String[] args) throws Exception {
        int[][] example = {{1, 2}, {2, 3}, {1, 3}, {2, 4}, {3, 4}};
        refuse("two parts", () -> check(4, new int[][] {{1, 2}, {3, 4}}, new int[][] {{1, 2, 1}}, new boolean[] {true}));
        refuse("a double edge", () -> check(2, new int[][] {{1, 2}, {2, 1}}, new int[][] {{1, 2, 1}}, new boolean[] {true}));
        refuse("a negative x", () -> check(2, line(2, false), new int[][] {{1, 2, -1}}, new boolean[] {false}));

        // Example, dry runs and edge cases on the page
        check(4, example, new int[][] {{1, 2, 2}, {1, 4, 1}, {1, 4, 5}, {2, 2, 1}, {2, 2, 2}, {3, 4, 8}},
                new boolean[] {true, false, true, false, true, true});
        checkAll(4, example, 12);
        checkAll(4, line(4, false), 12);
        checkAll(5, line(5, true), 15);
        checkAll(2, line(2, false), 10);
        checkAll(6, new int[][] {{1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 4}}, 20);
        boolean steps = has("possibleNodes"), perQuery = has("possible");
        int huge = steps ? 60 : 1_000_000_000;
        check(2, line(2, false), new int[][] {{1, 1, 0}, {1, 2, 0}, {1, 1, huge}, {1, 2, huge}, {1, 2, huge - 1}},
                new boolean[] {true, false, true, false, true});
        // Large graphs
        Random random = new Random(3357);
        int q = steps || perQuery ? 300 : 100_000;
        checkLarge(random, 2_500, false, q, huge);
        checkLarge(random, 2_500, true, q, huge);
        checkLarge(random, 2_499, true, q, huge);
        // Small random connected graphs
        for (int t = 0; t < 400; t++) {
            int n = 2 + random.nextInt(6);
            Set<Long> used = new HashSet<>();
            List<int[]> edges = new ArrayList<>();
            for (int v = 2; v <= n; v++) {
                int u = 1 + random.nextInt(v - 1);
                edges.add(new int[] {u, v});
                used.add(u * 1_000_000L + v);
            }
            for (int[] e : randomEdges(random, n, random.nextInt(Math.min(n, n * (n - 1) / 2) + 1) / 2)) {
                if (used.add(Math.min(e[0], e[1]) * 1_000_000L + Math.max(e[0], e[1]))) edges.add(e);
            }
            checkAll(n, edges.toArray(new int[0][]), 2 * n + 2);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
