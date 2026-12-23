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
 * Tests for every "public class Main" on the Round Trip page (run by `npm run problems:verify`).
 * Any valid trip is accepted: a checker tests the count, the ends, the roads and the repeats. Whether
 * a trip exists is decided separately: there is a cycle exactly when m > n - (number of connected parts).
 * Slow rungs: the version that removes each road (method "searchWithoutRoad") needs about m * m steps on
 * a map without cycles, so such maps have at most 2,000 cities for it. The recursive version (method
 * "findsCycle") makes one nested call per city of the path: it gets paths of at most 5,000 cities.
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

    static boolean cycleExists(int n, int[][] edges) {
        int[] group = new int[n + 1];
        for (int v = 1; v <= n; v++) group[v] = v;
        int parts = n;
        for (int[] e : edges) {
            int a = e[0], b = e[1];
            while (group[a] != a) a = group[a] = group[group[a]];
            while (group[b] != b) b = group[b] = group[group[b]];
            if (a != b) {
                group[a] = b;
                parts--;
            }
        }
        return edges.length > n - parts;
    }

    /** Null if the output is right, otherwise what is wrong with it. */
    static String problem(int n, int[][] edges, String output) {
        boolean exists = cycleExists(n, edges);
        if (output.trim().equals("IMPOSSIBLE")) return exists ? "a trip exists" : null;
        if (!exists) return "no trip exists";
        int[] out = numbers(output);
        if (out.length == 0 || out[0] != out.length - 1) return "the count does not match";
        if (out[0] < 4) return "fewer than two other cities";
        if (out[1] != out[out.length - 1]) return "does not end where it started";
        Set<Long> roads = new HashSet<>();
        for (int[] e : edges) roads.add(Math.min(e[0], e[1]) * 1_000_000L + Math.max(e[0], e[1]));
        boolean[] seen = new boolean[n + 1];
        for (int i = 2; i < out.length; i++) {
            int a = out[i - 1], b = out[i];
            if (b < 1 || b > n) return "no such city: " + b;
            if (!roads.contains(Math.min(a, b) * 1_000_000L + Math.max(a, b))) return "no road " + a + "-" + b;
            if (seen[b]) return "city twice: " + b;
            seen[b] = true;
        }
        return null;
    }

    static void check(int n, int[][] edges) throws Exception {
        if (n < 1 || n > 100_000 || edges.length < 1 || edges.length > 200_000) throw new IllegalStateException("outside the limits");
        requireSimple(n, edges);
        StringBuilder in = new StringBuilder(n + " " + edges.length + "\n");
        for (int[] e : edges) in.append(e[0]).append(' ').append(e[1]).append('\n');
        String out = run(in.toString()), wrong = problem(n, edges, out);
        if (wrong != null) throw new AssertionError("n = " + n + ", m = " + edges.length + ": " + wrong + "\n" + out.substring(0, Math.min(200, out.length())));
        cases++;
    }

    static void rejects(String output) {
        if (problem(5, EXAMPLE, output) == null) throw new IllegalStateException("the checker accepted " + output);
    }

    static final int[][] EXAMPLE = {{1, 3}, {1, 2}, {5, 3}, {1, 5}, {2, 4}, {4, 5}};

    public static void main(String[] args) throws Exception {
        // The checker itself
        if (problem(5, EXAMPLE, "4\n3 5 1 3\n") != null) throw new IllegalStateException("the official answer was refused");
        rejects("IMPOSSIBLE");
        rejects("3\n3 5 1\n");
        rejects("3\n1 3 1\n");
        rejects("5\n3 5 1 3\n");
        rejects("4\n3 5 4 3\n");
        rejects("6\n1 3 1 5 3 1\n");
        rejects("4\n3 5 1 2\n");
        refuse("a loop", () -> check(3, new int[][] {{1, 1}}));
        refuse("a double road", () -> check(3, new int[][] {{1, 2}, {2, 1}}));
        refuse("a city that does not exist", () -> check(3, new int[][] {{1, 4}}));

        boolean slow = has("searchWithoutRoad"), deep = has("findsCycle");
        // Example, dry runs and edge cases on the page
        check(5, EXAMPLE);
        check(4, new int[][] {{1, 2}, {2, 3}, {3, 4}, {4, 2}});
        check(2, line(2, false));
        check(3, line(3, true));
        check(4, line(4, false));
        check(7, new int[][] {{1, 2}, {2, 3}, {4, 5}, {5, 6}, {6, 4}});
        check(5, new int[][] {{1, 2}, {1, 3}, {1, 4}, {1, 5}});
        check(6, new int[][] {{1, 2}, {1, 3}, {2, 4}, {3, 4}, {4, 5}, {5, 6}});
        // Large maps
        int n = slow ? 2_000 : deep ? 5_000 : 100_000;
        check(n, line(n, false));
        check(n, line(n, true));
        int[][] star = new int[n - 1][];
        for (int i = 0; i < star.length; i++) star[i] = new int[] {1, i + 2};
        check(n, star);
        Random random = new Random(1669);
        int[][] tree = new int[n - 1][];
        for (int i = 0; i < tree.length; i++) tree[i] = new int[] {1 + random.nextInt(i + 1), i + 2};
        check(n, tree);
        if (deep) {
            check(5_000, randomEdges(random, 5_000, 10_000));
        } else {
            check(100_000, randomEdges(random, 100_000, 200_000));
        }
        // Small random maps
        for (int t = 0; t < 4_000; t++) {
            int size = 2 + random.nextInt(8);
            check(size, randomEdges(random, size, 1 + random.nextInt(Math.min(size + 1, size * (size - 1) / 2))));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
