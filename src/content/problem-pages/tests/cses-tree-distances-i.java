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
 * Tests for every "public class Main" on the Tree Distances I page (run by `npm run problems:verify`).
 * Small trees are compared with the distances of all pairs (Floyd-Warshall), which shares no code with the
 * page. Large trees come from a generator that knows every parent; their answers are worked out from these
 * parents, and this reference is itself checked against Floyd-Warshall. Paths and stars have formulas.
 * Slow rungs: the search from every node (method "farthestFrom") gets trees of up to 2,000 nodes. The one
 * that looks at all siblings (method "longestWithout") gets every tree without a node of degree over 2,000.
 */
class Tests {
    static int cases = 0;
    static int maxNodes = 200_000, maxDegree = 200_000;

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

    /** The guard: a legal input is a tree, so n - 1 edges between 1..n that never close a cycle. */
    static int[][] parse(String input) {
        StringTokenizer st = new StringTokenizer(input);
        int n = Integer.parseInt(st.nextToken());
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad n: " + n);
        if (st.countTokens() != 2 * (n - 1)) throw new IllegalStateException("a tree has n - 1 edges");
        int[] group = new int[n + 1];
        for (int v = 1; v <= n; v++) group[v] = v;
        int[][] edges = new int[n - 1][2];
        for (int[] e : edges) {
            for (int side = 0; side < 2; side++) {
                e[side] = Integer.parseInt(st.nextToken());
                if (e[side] < 1 || e[side] > n) throw new IllegalStateException("no such node: " + e[side]);
            }
            int a = find(group, e[0]), b = find(group, e[1]);
            if (a == b) throw new IllegalStateException("the edges close a cycle");
            group[a] = b;
        }
        return edges;
    }

    static int find(int[] group, int v) {
        while (group[v] != v) v = group[v] = group[group[v]];
        return v;
    }

    static String floyd(String input) {
        int[][] edges = parse(input);
        int n = edges.length + 1;
        long[][] d = new long[n + 1][n + 1];
        for (int a = 1; a <= n; a++) {
            Arrays.fill(d[a], 1_000_000);
            d[a][a] = 0;
        }
        for (int[] e : edges) d[e[0]][e[1]] = d[e[1]][e[0]] = 1;
        for (int k = 1; k <= n; k++) {
            for (int a = 1; a <= n; a++) {
                for (int b = 1; b <= n; b++) d[a][b] = Math.min(d[a][b], d[a][k] + d[k][b]);
            }
        }
        StringBuilder s = new StringBuilder();
        for (int a = 1; a <= n; a++) {
            long best = 0;
            for (int b = 1; b <= n; b++) best = Math.max(best, d[a][b]);
            s.append(best).append(' ');
        }
        return s.toString();
    }

    /** A tree with parent[v] < v for v >= 2. The names in the input hide this order. */
    static int[] tree(int n, String shape, Random random) {
        int[] parent = new int[n + 1];
        for (int v = 2; v <= n; v++) {
            switch (shape) {
                case "path": parent[v] = v - 1; break;
                case "star": parent[v] = 1; break;
                case "binary": parent[v] = v / 2; break;
                case "broom": parent[v] = v <= n / 2 ? v - 1 : Math.max(1, n / 2); break;
                case "caterpillar": parent[v] = v % 2 == 0 ? Math.max(1, v - 2) : v - 1; break;
                case "deep": parent[v] = Math.max(1, v - 1 - random.nextInt(3)); break;
                default: parent[v] = 1 + random.nextInt(v - 1);
            }
        }
        return parent;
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

    static String text(int[] parent, int[] name, Random random) {
        int n = parent.length - 1;
        int[] order = names(n, true, random);               // the edges come in random order too
        StringBuilder s = new StringBuilder().append(n).append('\n');
        for (int i = 1; i <= n; i++) {
            if (order[i] == 1) continue;
            int a = name[order[i]], b = name[parent[order[i]]];
            boolean swap = random.nextBoolean();
            s.append(swap ? b : a).append(' ').append(swap ? a : b).append('\n');
        }
        return s.toString();
    }

    /** Longest ways down and up, read from the generator's parents. */
    static String reference(int[] parent, int[] name) {
        int n = parent.length - 1;
        int[] high = new int[n + 1], low = new int[n + 1];
        for (int v = n; v > 1; v--) {                       // parent[v] < v, so the children come first
            int way = high[v] + 1, p = parent[v];
            low[p] = Math.max(low[p], Math.min(high[p], way));
            high[p] = Math.max(high[p], way);
        }
        int[] up = new int[n + 1], answer = new int[n + 1];
        for (int v = 1; v <= n; v++) {
            int p = parent[v];
            if (v > 1) up[v] = 1 + Math.max(up[p], high[p] == high[v] + 1 ? low[p] : high[p]);
            answer[name[v]] = Math.max(up[v], high[v]);
        }
        StringBuilder s = new StringBuilder();
        for (int v = 1; v <= n; v++) s.append(answer[v]).append(' ');
        return s.toString();
    }

    static boolean same(String a, String b) {
        StringTokenizer x = new StringTokenizer(a), y = new StringTokenizer(b);
        if (x.countTokens() != y.countTokens()) return false;
        while (x.hasMoreTokens()) if (!x.nextToken().equals(y.nextToken())) return false;
        return true;
    }

    static void check(String input, String expected) throws Exception {
        int[][] edges = parse(input);
        if (edges.length + 1 > maxNodes) return;
        if (maxDegree < 200_000 && degree(edges) > maxDegree) return;
        String got = run(input);
        if (!same(got, expected)) {
            throw new AssertionError("input " + brief(input) + ": expected " + brief(expected) + " but got " + brief(got));
        }
        cases++;
    }

    static String brief(String s) {
        return s.length() <= 200 ? s : s.substring(0, 200) + "...";
    }

    static int degree(int[][] edges) {
        int[] degree = new int[edges.length + 2];
        int largest = 0;
        for (int[] e : edges) largest = Math.max(largest, Math.max(++degree[e[0]], ++degree[e[1]]));
        return largest;
    }

    /** A small case with a known answer, which must agree with Floyd-Warshall. */
    static void known(String input, String expected) throws Exception {
        if (!same(floyd(input), expected)) throw new IllegalStateException("bad expected value for " + brief(input));
        check(input, expected);
    }

    static void generated(int n, String shape, boolean shuffled, Random random) throws Exception {
        int[] parent = tree(n, shape, random), name = names(n, shuffled, random);
        String input = text(parent, name, random), expected = reference(parent, name);
        if (n <= 40 && !same(floyd(input), expected)) throw new IllegalStateException("the reference is wrong: " + input);
        check(input, expected);
    }

    static void refuse(String input) throws Exception {
        try {
            check(input, "0");
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + input);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            switch (m.getName()) {
                case "farthestFrom": maxNodes = 2_000; break;       // one search for each node
                case "longestWithout": maxDegree = 2_000; break;    // looks at all siblings
                default: break;
            }
        }
        refuse("0\n");
        refuse("200001\n");
        refuse("3\n1 2\n");                                 // not connected
        refuse("3\n1 2\n2 1\n");                            // a double edge, node 3 is alone
        refuse("4\n1 2\n2 3\n3 1\n");                       // a cycle
        refuse("2\n1 3\n");

        // Examples, dry runs and edge cases
        known("5\n1 2\n1 3\n3 4\n3 5\n", "2 3 2 3 3");
        known("7\n1 2\n1 3\n2 4\n2 5\n4 6\n3 7\n", "3 3 4 4 4 5 5");
        known("1\n", "0");
        known("2\n1 2\n", "1 1");
        known("5\n1 2\n2 3\n3 4\n4 5\n", "4 3 2 3 4");
        known("5\n1 2\n1 3\n1 4\n1 5\n", "1 2 2 2 2");
        known("3\n1 3\n3 2\n", "2 2 1");  // a parent with a larger number than its child
        known("7\n1 2\n2 3\n2 4\n3 5\n4 6\n6 7\n", "4 3 4 3 5 4 5");

        Random random = new Random(423);
        String[] shapes = {"path", "star", "binary", "broom", "caterpillar", "deep", "random"};
        for (int n = 1; n <= 12; n++) {
            for (String shape : shapes) generated(n, shape, true, random);
        }
        for (int t = 0; t < 300; t++) generated(1 + random.nextInt(40), t % 3 == 0 ? "deep" : "random", true, random);
        for (String shape : shapes) {
            generated(1_500, shape, true, random);
            generated(200_000, shape, false, random);
            generated(200_000, shape, true, random);
        }

        // The largest path and the largest star, with formulas
        int n = 200_000;
        StringBuilder path = new StringBuilder(), star = new StringBuilder("1");
        for (int v = 1; v <= n; v++) path.append(Math.max(v - 1, n - v)).append(' ');
        for (int v = 2; v <= n; v++) star.append(" 2");
        check(text(tree(n, "path", random), names(n, false, random), random), path.toString());
        check(text(tree(n, "star", random), names(n, false, random), random), star.toString());
        System.out.println("PASS " + cases + " cases");
    }
}
