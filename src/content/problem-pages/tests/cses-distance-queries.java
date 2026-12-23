import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Distance Queries page (run by `npm run problems:verify`).
 * Small trees are compared with the distances of all pairs (Floyd-Warshall), which shares no code with the page.
 * Large trees come from a generator that knows every parent, and hides the order by new node numbers and by
 * shuffled edges. Their answers come from formulas (path, star, two branches, caterpillar) or from walking up.
 * Slow rungs: the search per question (method "search") skips inputs with n * q above 40 million. Walking up
 * (method "climb") skips inputs in which (largest distance from node 1) * q is above 60 million.
 */
class Tests {
    static int cases = 0;
    static boolean searches = false, climbs = false;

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

    static boolean same(String a, String b) {
        StringTokenizer x = new StringTokenizer(a), y = new StringTokenizer(b);
        if (x.countTokens() != y.countTokens()) return false;
        while (x.hasMoreTokens()) if (!x.nextToken().equals(y.nextToken())) return false;
        return true;
    }

    static String brief(String s) {
        return s.length() <= 200 ? s : s.substring(0, 200) + "...";
    }

    /** parent[v] < v for v >= 2, and parent[1] = 0. */
    static int[] tree(int n, String shape, Random random) {
        int[] parent = new int[n + 1];
        for (int v = 2; v <= n; v++) {
            switch (shape) {
                case "path": parent[v] = v - 1; break;
                case "star": parent[v] = 1; break;
                case "binary": parent[v] = v / 2; break;
                case "caterpillar": parent[v] = v % 2 == 0 ? Math.max(1, v - 2) : v - 1; break;
                case "fork": parent[v] = v == 2 ? 1 : v - 2; break;
                case "deep": parent[v] = Math.max(1, v - 1 - random.nextInt(3)); break;
                default: parent[v] = 1 + random.nextInt(v - 1);
            }
        }
        return parent;
    }

    /** The guard: n - 1 edges between 1..n that never close a cycle, and legal questions. */
    static void legal(int n, int[][] edges, int[][] ask) {
        if (n < 1 || n > 200_000 || ask.length < 1 || ask.length > 200_000) throw new IllegalStateException("bad size");
        if (edges.length != n - 1) throw new IllegalStateException("a tree has n - 1 edges");
        int[] group = new int[n + 1];
        for (int v = 1; v <= n; v++) group[v] = v;
        for (int[] e : edges) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("no such node");
            int a = find(group, e[0]), b = find(group, e[1]);
            if (a == b) throw new IllegalStateException("the edges close a cycle");
            group[a] = b;
        }
        for (int[] p : ask) if (p[0] < 1 || p[0] > n || p[1] < 1 || p[1] > n) throw new IllegalStateException("bad question");
    }

    static int find(int[] group, int v) {
        while (group[v] != v) v = group[v] = group[group[v]];
        return v;
    }

    static String text(int n, int[][] edges, int[][] ask) {
        StringBuilder s = new StringBuilder().append(n).append(' ').append(ask.length).append('\n');
        for (int[] e : edges) s.append(e[0]).append(' ').append(e[1]).append('\n');
        for (int[] p : ask) s.append(p[0]).append(' ').append(p[1]).append('\n');
        return s.toString();
    }

    static String floyd(int n, int[][] edges, int[][] ask) {
        int[][] d = new int[n + 1][n + 1];
        for (int a = 1; a <= n; a++) {
            Arrays.fill(d[a], 1_000_000);
            d[a][a] = 0;
        }
        for (int[] e : edges) d[e[0]][e[1]] = d[e[1]][e[0]] = 1;
        for (int k = 1; k <= n; k++) {
            for (int a = 1; a <= n; a++) for (int b = 1; b <= n; b++) d[a][b] = Math.min(d[a][b], d[a][k] + d[k][b]);
        }
        StringBuilder s = new StringBuilder();
        for (int[] p : ask) s.append(d[p[0]][p[1]]).append(' ');
        return s.toString();
    }

    /** The depth argument is the largest distance from node 1, or a bound for it. */
    static void check(int n, int[][] edges, int[][] ask, int depth, String expected) throws Exception {
        legal(n, edges, ask);
        if (searches && (long) n * ask.length > 40_000_000) return;
        if (climbs && (long) depth * ask.length > 60_000_000) return;
        String got = run(text(n, edges, ask));
        if (!same(got, expected)) {
            throw new AssertionError(brief(text(n, edges, ask)) + "expected " + brief(expected) + " but got " + brief(got));
        }
        cases++;
    }

    static void example(String input, String expected) throws Exception {
        StringTokenizer st = new StringTokenizer(input);
        int n = Integer.parseInt(st.nextToken());
        int[][] ask = new int[Integer.parseInt(st.nextToken())][2], edges = new int[n - 1][2];
        for (int[] e : edges) for (int i = 0; i < 2; i++) e[i] = Integer.parseInt(st.nextToken());
        for (int[] p : ask) for (int i = 0; i < 2; i++) p[i] = Integer.parseInt(st.nextToken());
        if (st.hasMoreTokens()) throw new IllegalStateException("the input is too long");
        if (!same(floyd(n, edges, ask), expected)) throw new IllegalStateException("bad expected value: " + brief(input));
        check(n, edges, ask, n, expected);
    }

    static void refuse(int n, int[][] edges, int[][] ask) throws Exception {
        try {
            check(n, edges, ask, n, "");
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** The distance of the generator's nodes a and b. */
    static int distance(int[] parent, String shape, int a, int b) {
        if (a == b) return 0;
        switch (shape) {
            case "path": return Math.abs(a - b);
            case "star": return a == 1 || b == 1 ? 1 : 2;
            case "caterpillar": {                           // leaves hang on the long line 1, 2, 4, 6, ...
                int leaves = (a > 1 ? a % 2 : 0) + (b > 1 ? b % 2 : 0);
                return leaves + Math.abs(a / 2 - b / 2);
            }
            case "fork": return a % 2 == b % 2 ? Math.abs(a - b) / 2 : a / 2 + b / 2;
            default: {
                int steps = 0;
                for (; a != b; steps++) {
                    if (a > b) a = parent[a];
                    else b = parent[b];
                }
                return steps;
            }
        }
    }

    static void big(int n, int q, String shape, boolean shuffled, Random random) throws Exception {
        int[] parent = tree(n, shape, random), name = names(n, shuffled, random), order = names(n, true, random);
        int[][] edges = new int[n - 1][], ask = new int[q][];
        int count = 0;
        for (int i = 1; i <= n; i++) {
            if (order[i] == 1) continue;
            int a = name[order[i]], b = name[parent[order[i]]];
            edges[count++] = random.nextBoolean() ? new int[] {a, b} : new int[] {b, a};
        }
        int depth = 0;
        for (int v = 1; v <= n; v++) depth = Math.max(depth, shape.equals("path") ? n : distance(parent, shape, 1, v));
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int a = i < 3 ? n : 1 + random.nextInt(n);
            int b = i == 0 ? Math.max(1, n - 1) : i == 1 ? n : i == 2 ? 1 : 1 + random.nextInt(n);
            ask[i] = new int[] {name[a], name[b]};
            s.append(distance(parent, shape, a, b)).append(' ');
        }
        if (n <= 40 && !same(floyd(n, edges, ask), s.toString())) throw new IllegalStateException("the references differ: " + shape);
        check(n, edges, ask, shuffled ? 2 * depth : depth, s.toString());
    }

    static int[] names(int n, boolean shuffled, Random random) {
        int[] name = new int[n + 1];
        for (int v = 1; v <= n; v++) name[v] = v;
        for (int v = n; shuffled && v > 1; v--) {
            int w = 1 + random.nextInt(v), t = name[v];
            name[v] = name[w];
            name[w] = t;
        }
        return name;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("search")) searches = true;
            if (m.getName().equals("climb")) climbs = true;
        }
        refuse(3, new int[][] {{1, 2}}, new int[][] {{1, 1}});                  // an edge is missing
        refuse(3, new int[][] {{1, 2}, {2, 1}}, new int[][] {{1, 1}});          // a cycle
        refuse(2, new int[][] {{1, 3}}, new int[][] {{1, 1}});                  // no node 3
        refuse(2, new int[][] {{1, 2}}, new int[][] {{0, 1}});
        refuse(2, new int[][] {{1, 2}}, new int[0][]);

        example("5 3\n1 2\n1 3\n3 4\n3 5\n1 3\n2 5\n1 4\n", "1 3 2");            // the CSES example
        String edges = "5 1\n1 8\n8 3\n3 6\n6 2\n3 9\n9 4\n4 10\n8 7\n";
        example("10 4\n" + edges + "2 10\n5 10\n8 4\n7 7\n", "5 6 3 0");           // the dry runs
        example("10 3\n" + edges + "1 10\n10 2\n1 5\n", "5 5 1");
        example("1 1\n1 1\n", "0");
        example("2 2\n2 1\n1 2\n2 2\n", "1 0");
        // Official CSES test
        example("10 10\n7 10\n4 8\n6 2\n4 3\n7 5\n10 3\n5 1\n6 1\n2 9\n3 4\n4 3\n4 4\n8 10\n6 4\n2 8\n6 4\n5 9\n5 9\n5 9\n",
                "1 1 0 3 6 8 6 4 4 4");

        Random random = new Random(1135);
        String[] shapes = {"path", "star", "binary", "caterpillar", "fork", "deep", "random"};
        for (int t = 0; t < 700; t++) {
            big(1 + random.nextInt(25), 1 + random.nextInt(30), shapes[t % 7], random.nextInt(4) > 0, random);
        }
        for (String shape : shapes) big(3_000, 3_000, shape, true, random);
        for (String shape : shapes) if (!shape.equals("deep")) big(200_000, 200_000, shape, !shape.equals("path"), random);
        big(200_000, 200_000, "path", true, random);
        big(1, 200_000, "path", false, random);
        big(200_000, 1, "path", false, random);
        System.out.println("PASS " + cases + " cases");
    }
}
