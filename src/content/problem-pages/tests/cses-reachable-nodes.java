import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Reachable Nodes page (run by `npm run problems:verify`).
 * For n up to 300 the expected numbers come from a transitive closure (Warshall). Large graphs have
 * an answer that is known from their construction.
 * Slow rung: one search per node (method "reachable") gets n up to 2,000. The bitset rungs run on
 * 50,000 nodes. The rung that keeps all sets (array "set") needs about 313 MB of heap there, so it
 * gets only one of the graphs of that size.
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
        if (n < 1 || n > 50_000) throw new IllegalStateException("bad n: " + n);
        if (edges.length < 1 || edges.length > 100_000) throw new IllegalStateException("bad m: " + edges.length);
        for (int[] e : edges) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("no such node");
            if (e[0] == e[1]) throw new IllegalStateException("edge from a node to itself");
        }
        if (hasCycle(n, edges)) throw new IllegalStateException("the graph has a cycle");
    }

    static int[] brute(int n, int[][] edges) {
        boolean[][] r = new boolean[n + 1][n + 1];
        for (int v = 1; v <= n; v++) r[v][v] = true;
        for (int[] e : edges) r[e[0]][e[1]] = true;
        for (int k = 1; k <= n; k++) {
            for (int i = 1; i <= n; i++) {
                for (int j = 1; j <= n && r[i][k]; j++) r[i][j] |= r[k][j];
            }
        }
        int[] count = new int[n];
        for (int i = 1; i <= n; i++) for (int j = 1; j <= n; j++) if (r[i][j]) count[i - 1]++;
        return count;
    }

    static void check(int n, int[][] edges, int... want) throws Exception {
        validate(n, edges);
        if (n <= 60 && !java.util.Arrays.equals(want, brute(n, edges))) throw new IllegalStateException("the test is wrong: " + text(n, edges));
        if (n > limit) return;
        StringBuilder expected = new StringBuilder();
        for (int c : want) expected.append(c).append(' ');
        String input = text(n, edges);
        String got = String.join(" ", run(input).trim().split("\\s+"));
        if (!got.equals(expected.toString().trim())) {
            throw new AssertionError(cut(input) + "expected " + cut(expected.toString()) + "but got " + cut(got));
        }
        cases++;
    }

    static void refuse(int n, int[]... edges) throws Exception {
        try {
            check(n, edges, 1);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] e(int a, int b) {
        return new int[] {a, b};
    }

    /** The chain 1 -> 2 -> ... -> n, or n -> ... -> 1, with extra steps over one node. */
    static void chain(int n, boolean down) throws Exception {
        int[][] edges = new int[2 * n - 3][];
        int[] want = new int[n];
        for (int i = 1; i < n; i++) edges[i - 1] = down ? e(i + 1, i) : e(i, i + 1);
        for (int i = 1; i < n - 1; i++) edges[n - 2 + i] = down ? e(i + 2, i) : e(i, i + 2);
        for (int i = 1; i <= n; i++) want[i - 1] = down ? i : n - i + 1;
        check(n, edges, want);
    }

    public static void main(String[] args) throws Exception {
        if (has("reachable")) limit = 2000;
        refuse(0);
        refuse(3);
        refuse(3, e(1, 4));
        refuse(3, e(2, 2));
        refuse(3, e(1, 2), e(2, 3), e(3, 1));

        // Examples, dry runs and edge cases on the page
        check(5, new int[][] {{1, 2}, {1, 3}, {1, 4}, {2, 3}, {3, 5}, {4, 5}}, 5, 3, 2, 2, 1);
        check(6, new int[][] {{4, 2}, {4, 5}, {2, 1}, {5, 1}, {1, 3}, {6, 3}}, 2, 3, 1, 5, 3, 2);
        check(2, new int[][] {{1, 2}}, 2, 1);
        check(2, new int[][] {{2, 1}}, 1, 2);
        check(3, new int[][] {{1, 2}}, 2, 1, 1);
        check(3, new int[][] {{1, 2}, {1, 2}, {2, 3}}, 3, 2, 1);
        for (int n = 63; n <= 66; n++) {
            chain(n, false);
            chain(n, true);
        }
        chain(129, true);

        Random random = new Random(33);
        for (int t = 0; t < 600; t++) {
            int n = 2 + random.nextInt(9);
            int[][] edges = randomDag(n, 1 + random.nextInt(2 * n), random);
            check(n, edges, brute(n, edges));
        }
        for (int t = 0; t < 20; t++) {
            int n = 60 + random.nextInt(240);
            int[][] edges = randomDag(n, n + random.nextInt(n), random);
            check(n, edges, brute(n, edges));
        }
        chain(2000, false);
        chain(50_000, true);
        System.out.println("PASS " + cases + " cases");
    }
}
