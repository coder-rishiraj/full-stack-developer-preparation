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
 * Tests for every "public class Main" on the Graph Girth page (run by `npm run problems:verify`).
 * Random graphs with up to 8 nodes are compared with a brute force that tests every set and order of
 * nodes; larger graphs have a girth that is known from how they are built.
 * Slow rung: the version that walks along every path (method "walk") is exponential. It gets the small
 * graphs, and of the large ones only a single cycle and a single path.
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

    static int brute(int n, int[][] edges) {
        boolean[][] joined = new boolean[n + 1][n + 1];
        for (int[] e : edges) joined[e[0]][e[1]] = joined[e[1]][e[0]] = true;
        for (int length = 3; length <= n; length++) {
            if (extend(joined, new int[length], 0, n)) return length;
        }
        return -1;
    }

    /** Is there a cycle whose nodes are order[0], order[1], ...? */
    static boolean extend(boolean[][] joined, int[] order, int filled, int n) {
        if (filled == order.length) return joined[order[filled - 1]][order[0]];
        for (int v = 1; v <= n; v++) {
            boolean fits = filled == 0 || joined[order[filled - 1]][v];
            for (int i = 0; i < filled; i++) fits &= order[i] != v;
            if (!fits) continue;
            order[filled] = v;
            if (extend(joined, order, filled + 1, n)) return true;
        }
        return false;
    }

    static void check(int n, int[][] edges, int expected) throws Exception {
        if (n < 1 || n > 2_500 || edges.length < 1 || edges.length > 5_000) throw new IllegalStateException("outside the limits");
        requireSimple(n, edges);
        if (n <= 8 && brute(n, edges) != expected) throw new IllegalStateException("wrong expected value " + expected);
        StringBuilder in = new StringBuilder(n + " " + edges.length + "\n");
        for (int[] e : edges) in.append(e[0]).append(' ').append(e[1]).append('\n');
        int[] out = numbers(run(in.toString()));
        if (out.length != 1 || out[0] != expected) throw new AssertionError("n = " + n + ", m = " + edges.length + ": expected " + expected + " but got " + out[0]);
        cases++;
    }

    static int[][] grid(int rows, int columns) {
        List<int[]> edges = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 1; c <= columns; c++) {
                if (c < columns) edges.add(new int[] {r * columns + c, r * columns + c + 1});
                if (r + 1 < rows) edges.add(new int[] {r * columns + c, (r + 1) * columns + c});
            }
        }
        return edges.toArray(new int[0][]);
    }

    public static void main(String[] args) throws Exception {
        refuse("a loop", () -> check(3, new int[][] {{2, 2}}, -1));
        refuse("a double edge", () -> check(3, new int[][] {{1, 2}, {2, 1}}, -1));
        refuse("a wrong expected value", () -> check(3, line(3, true), 4));

        // Example, dry runs and edge cases on the page
        check(5, new int[][] {{1, 2}, {1, 3}, {2, 4}, {2, 5}, {3, 4}, {4, 5}}, 3);
        check(5, new int[][] {{1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 3}}, 3);
        check(3, line(3, true), 3);
        check(4, line(4, false), -1);
        check(5, line(5, true), 5);
        check(1 + 1, line(2, false), -1);
        check(7, new int[][] {{1, 2}, {2, 3}, {3, 4}, {4, 1}, {5, 6}, {6, 7}, {7, 5}}, 3);
        check(6, new int[][] {{1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 1}, {1, 4}}, 4);
        // Petersen graph: girth 5
        int[][] petersen = new int[15][];
        for (int i = 0; i < 5; i++) {
            petersen[i] = new int[] {i + 1, (i + 1) % 5 + 1};
            petersen[5 + i] = new int[] {i + 1, i + 6};
            petersen[10 + i] = new int[] {i + 6, (i + 2) % 5 + 6};
        }
        check(10, petersen, 5);
        // Large graphs
        check(2_500, line(2_500, true), 2_500);
        check(2_500, line(2_500, false), -1);
        Random random = new Random(1707);
        if (!has("walk")) {
            check(2_500, grid(50, 50), 4);
            int[][] dense = randomEdges(random, 110, 5_000);
            check(110, dense, 3);
            int[][] star = new int[2_499][];
            for (int i = 0; i < star.length; i++) star[i] = new int[] {1, i + 2};
            check(2_500, star, -1);
        }
        // Small random graphs
        for (int t = 0; t < 3_000; t++) {
            int n = 3 + random.nextInt(6);
            int[][] edges = randomEdges(random, n, 1 + random.nextInt(Math.min(n + 2, n * (n - 1) / 2)));
            check(n, edges, brute(n, edges));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
