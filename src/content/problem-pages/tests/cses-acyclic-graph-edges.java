import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Acyclic Graph Edges page (run by `npm run problems:verify`).
 * Any valid answer is accepted: line i must be edge i in one of its two directions, and the directed
 * graph must have no cycle. (On the page all programs keep the order of the input.)
 * Slow rungs: the search over all directions (method "acyclic") gets at most 14 edges. The rung that
 * looks for a way before each edge (method "canReach") gets at most 2,000 edges.
 */
class Tests {
    static int cases = 0;
    static int limit = Integer.MAX_VALUE;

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
        if (n < 1 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (edges.length < 1 || edges.length > 200_000) throw new IllegalStateException("bad m: " + edges.length);
        for (int[] e : edges) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("no such node");
            if (e[0] == e[1]) throw new IllegalStateException("edge from a node to itself");
        }
    }

    /** Null if the output directs every edge without a cycle, otherwise what is wrong. */
    static String problem(int n, int[][] edges, String output) {
        String[] t = output.trim().split("\\s+");
        if (t.length != 2 * edges.length) return "expected " + edges.length + " lines";
        int[][] directed = new int[edges.length][];
        for (int i = 0; i < edges.length; i++) {
            int a = Integer.parseInt(t[2 * i]), b = Integer.parseInt(t[2 * i + 1]);
            boolean same = a == edges[i][0] && b == edges[i][1], turned = a == edges[i][1] && b == edges[i][0];
            if (!same && !turned) return "line " + (i + 1) + " is not edge " + (i + 1);
            directed[i] = e(a, b);
        }
        return hasCycle(n, directed) ? "there is a cycle" : null;
    }

    static void check(int n, int[]... edges) throws Exception {
        validate(n, edges);
        if (edges.length > limit) return;
        String input = text(n, edges), output = run(input);
        String wrong = problem(n, edges, output);
        if (wrong != null) throw new AssertionError(cut(input) + "got\n" + cut(output) + wrong);
        cases++;
    }

    static void refuse(int n, int[]... edges) throws Exception {
        try {
            check(n, edges);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void rejects(int n, String output, int[]... edges) {
        if (problem(n, edges, output) == null) throw new IllegalStateException("the checker accepted " + output);
    }

    static int[] e(int a, int b) {
        return new int[] {a, b};
    }

    public static void main(String[] args) throws Exception {
        if (has("acyclic")) limit = 14;
        if (has("canReach")) limit = 2000;
        refuse(0, e(1, 1));
        refuse(3);
        refuse(3, e(1, 4));
        refuse(3, e(2, 2));
        rejects(3, "1 2\n2 3\n3 1\n", e(1, 2), e(2, 3), e(3, 1));
        rejects(3, "1 2\n2 3\n", e(1, 2), e(2, 3), e(3, 1));
        rejects(3, "1 2\n1 2\n", e(1, 2), e(2, 3));
        rejects(2, "1 2\n2 1\n", e(1, 2), e(2, 1));

        // Examples, dry runs and edge cases on the page
        check(3, e(1, 2), e(2, 3), e(3, 1));
        check(4, e(3, 1), e(1, 4), e(4, 3), e(2, 4), e(3, 2));
        check(2, e(1, 2));
        check(2, e(1, 2), e(2, 1), e(1, 2));
        check(5, e(1, 2), e(5, 4), e(4, 3), e(3, 5));
        check(3, e(3, 2), e(2, 1));

        Random random = new Random(32);
        for (int t = 0; t < 500; t++) {
            int n = 2 + random.nextInt(7);
            int[][] edges = randomDag(n, 1 + random.nextInt(limit == 14 ? 12 : 30), random);
            for (int[] x : edges) {
                if (random.nextBoolean()) {
                    int s = x[0];
                    x[0] = x[1];
                    x[1] = s;
                }
            }
            check(n, edges);
        }
        // Circles, and the largest input: a circle plus 100,000 random edges
        for (int n : new int[] {10, 2000, 100_000}) {
            int[][] circle = new int[n][];
            for (int i = 1; i <= n; i++) circle[i - 1] = e(i, i % n + 1);
            check(n, circle);
        }
        int n = 100_000;
        int[][] large = randomDag(n, 200_000, random);
        for (int i = 1; i <= n; i++) large[i - 1] = e(i, i % n + 1);
        check(n, large);
        System.out.println("PASS " + cases + " cases");
    }
}
