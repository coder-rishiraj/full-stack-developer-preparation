import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Course Schedule (CSES) page (run by `npm run problems:verify`).
 * Any valid order is accepted: the checker wants every course once, and a before b for each requirement.
 * Whether an order exists comes from Floyd-Warshall for small graphs, and from the construction for large ones.
 * Slow rung: the repeated scan (method "firstReady") gets at most 2,000 courses.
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
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("no such course");
        }
    }

    static void check(int n, int[][] edges, boolean possible) throws Exception {
        validate(n, edges);
        if (n <= 60 && cyclic(n, edges) == possible) throw new IllegalStateException("the test is wrong: " + cut(text(n, edges)));
        if (slow && n > 2_000) return;
        String input = text(n, edges);
        String[] out = run(input).trim().split("\\s+");
        String got = cut(input) + "got " + cut(String.join(" ", out)) + ": ";
        if (!possible) {
            if (out.length != 1 || !out[0].equals("IMPOSSIBLE")) throw new AssertionError(got + "expected IMPOSSIBLE");
        } else {
            if (out.length != n) throw new AssertionError(got + "expected " + n + " courses");
            int[] place = new int[n + 1];
            for (int i = 0; i < n; i++) {
                int course = Integer.parseInt(out[i]);
                if (course < 1 || course > n || place[course] != 0) throw new AssertionError(got + "bad or repeated course " + course);
                place[course] = i + 1;
            }
            for (int[] e : edges) {
                if (place[e[0]] >= place[e[1]]) throw new AssertionError(got + e[0] + " is not before " + e[1]);
            }
        }
        cases++;
    }

    static void refuse(int n, int[]... edges) throws Exception {
        try {
            check(n, edges, true);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        slow = has("firstReady");
        refuse(0, e(1, 1));
        refuse(3);
        refuse(3, e(1, 4));
        refuse(2, e(1, 2), e(2, 1));          // no order exists, but the test would claim one

        // Examples, dry runs and edge cases on the page
        check(5, new int[][] {{1, 2}, {3, 1}, {4, 5}}, true);
        check(6, new int[][] {{4, 2}, {4, 1}, {2, 3}, {1, 3}, {3, 6}, {5, 6}}, true);
        check(5, new int[][] {{5, 1}, {1, 2}, {2, 3}, {3, 2}, {3, 4}}, false);
        check(1, new int[][] {{1, 1}}, false);
        check(3, new int[][] {{1, 2}, {3, 3}}, false);
        check(2, new int[][] {{1, 2}, {2, 1}}, false);
        check(2, new int[][] {{2, 1}, {2, 1}}, true);
        check(4, new int[][] {{3, 2}}, true);
        check(4, new int[][] {{4, 3}, {3, 2}, {2, 1}}, true);
        check(4, new int[][] {{1, 2}, {1, 3}, {2, 4}, {3, 4}}, true);

        // Random small graphs: any edges, and edges that follow a hidden order
        Random random = new Random(30);
        for (int t = 0; t < 1500; t++) {
            int n = 1 + random.nextInt(9);
            int m = 1 + random.nextInt(2 * n);
            int[] label = shuffled(n, random);
            int[][] edges = new int[m][];
            for (int i = 0; i < m; i++) {
                int a = random.nextInt(n), b = random.nextInt(n);
                if (t % 2 == 0 && n > 1) {
                    while (a == b) b = random.nextInt(n);
                    edges[i] = e(label[Math.min(a, b)], label[Math.max(a, b)]);
                } else {
                    edges[i] = e(a + 1, b + 1);
                }
            }
            check(n, edges, !cyclic(n, edges));
        }

        for (int n : new int[] {1_000, 100_000}) {
            int[][] chain = new int[n - 1][], back = new int[n - 1][], ring = new int[n][];
            for (int i = 1; i < n; i++) {
                chain[i - 1] = e(i, i + 1);
                back[i - 1] = e(i + 1, i);
                ring[i - 1] = e(i, i + 1);
            }
            ring[n - 1] = e(n, 1);
            check(n, chain, true);
            check(n, back, true);
            check(n, ring, false);
            int m = 2 * n;
            int[] label = shuffled(n, random);
            int[][] edges = new int[m][];
            for (int i = 0; i < m; i++) {
                int a = random.nextInt(n), b = random.nextInt(n);
                while (a == b) b = random.nextInt(n);
                edges[i] = e(label[Math.min(a, b)], label[Math.max(a, b)]);
            }
            check(n, edges, true);
            edges[m - 1] = e(edges[0][1], edges[0][0]);
            check(n, edges, false);
        }
        System.out.println("PASS " + cases + " cases");
    }

    static int[] shuffled(int n, Random random) {
        int[] label = new int[n];
        for (int i = 0; i < n; i++) {
            int j = random.nextInt(i + 1);
            label[i] = label[j];
            label[j] = i + 1;
        }
        return label;
    }
}
