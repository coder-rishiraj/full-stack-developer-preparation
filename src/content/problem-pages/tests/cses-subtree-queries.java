import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Subtree Queries page (run by `npm run problems:verify`).
 * Small trees: a node belongs to the subtree if the distances add up (Floyd-Warshall), and each question is
 * answered by adding up all nodes that belong to it. This shares no code with the page. Larger trees: the
 * reference works in the generator's own numbering, where parents have smaller numbers. Large lines use
 * blocks of 512 positions. On small trees the references are checked against the brute force.
 * Slow rungs (methods "walkSubtree" and "addUpwards") stop at trees with 1,500 nodes and 1,500 queries;
 * the others also get 200,000 nodes and 200,000 queries.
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

    static int number(StringTokenizer st, int min, int max) {
        if (!st.hasMoreTokens()) throw new IllegalStateException("the input is too short");
        int x = Integer.parseInt(st.nextToken());
        if (x < min || x > max) throw new IllegalStateException(x + " is not in " + min + ".." + max);
        return x;
    }

    /** Reads n - 1 edges; they must never close a cycle. Returns them as pairs. */
    static int[][] edges(StringTokenizer st, int n) {
        int[] group = new int[n + 1];
        for (int v = 1; v <= n; v++) group[v] = v;
        int[][] edges = new int[n - 1][];
        for (int i = 0; i < n - 1; i++) {
            edges[i] = new int[]{number(st, 1, n), number(st, 1, n)};
            int a = find(group, edges[i][0]), b = find(group, edges[i][1]);
            if (a == b) throw new IllegalStateException("the edges close a cycle");
            group[a] = b;
        }
        return edges;
    }

    static int find(int[] group, int v) {
        while (group[v] != v) v = group[v] = group[group[v]];
        return v;
    }

    /** All distances by Floyd-Warshall, for small trees only. */
    static int[][] distances(int[][] edges) {
        int n = edges.length + 1;
        int[][] d = new int[n + 1][n + 1];
        for (int a = 1; a <= n; a++) {
            for (int b = 1; b <= n; b++) d[a][b] = a == b ? 0 : 1_000_000;
        }
        for (int[] e : edges) d[e[0]][e[1]] = d[e[1]][e[0]] = 1;
        for (int k = 1; k <= n; k++) {
            for (int a = 1; a <= n; a++) {
                for (int b = 1; b <= n; b++) d[a][b] = Math.min(d[a][b], d[a][k] + d[k][b]);
            }
        }
        return d;
    }

    /** A tree with parent[v] < v for v >= 2. The names in the input hide this order. */
    static int[] tree(int n, String shape, Random random) {
        int[] parent = new int[n + 1];
        for (int v = 2; v <= n; v++) {
            switch (shape) {
                case "line": parent[v] = v - 1; break;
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

    /** New names for the nodes. Node 1 keeps its name when the root matters. */
    static int[] names(int n, boolean shuffled, int first, Random random) {
        int[] name = new int[n + 1];
        for (int v = 1; v <= n; v++) name[v] = v;
        for (int v = n; shuffled && v > first; v--) {
            int w = first + random.nextInt(v - first + 1), t = name[v];
            name[v] = name[w];
            name[w] = t;
        }
        return name;
    }

    static void writeEdges(StringBuilder s, int[] parent, int[] name, Random random) {
        int n = parent.length - 1;
        int[] order = names(n, true, 1, random);            // the edges come in random order too
        for (int i = 1; i <= n; i++) {
            if (order[i] == 1) continue;
            int a = name[order[i]], b = name[parent[order[i]]];
            boolean swap = random.nextBoolean();
            s.append(swap ? b : a).append(' ').append(swap ? a : b).append('\n');
        }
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

    static void compare(String input, String expected) throws Exception {
        String got = run(input);
        if (!same(got, expected)) {
            throw new AssertionError("input " + brief(input) + ": expected " + brief(expected) + " but got " + brief(got));
        }
        cases++;
    }

    static void refuse(String input) throws Exception {
        try {
            brute(input);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + input);
    }

    /** A small case: the brute force must agree with the expected value, then the program is compared. */
    static void known(String input, String expected) throws Exception {
        if (!same(brute(input), expected)) throw new IllegalStateException("bad expected value for " + brief(input));
        compare(input, expected);
    }

    /** The guard and the brute force for small trees. */
    static String brute(String input) {
        StringTokenizer st = new StringTokenizer(input);
        int n = number(st, 1, 200_000), q = number(st, 1, 200_000);
        long[] value = new long[n + 1];
        for (int v = 1; v <= n; v++) value[v] = number(st, 1, 1_000_000_000);
        int[][] d = distances(edges(st, n));
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int type = number(st, 1, 2), s = number(st, 1, n);
            if (type == 1) {
                value[s] = number(st, 1, 1_000_000_000);
                continue;
            }
            long sum = 0;
            for (int v = 1; v <= n; v++) if (d[1][s] + d[s][v] == d[1][v]) sum += value[v];
            out.append(sum).append('\n');
        }
        if (st.hasMoreTokens()) throw new IllegalStateException("too much input");
        return out.toString();
    }

    static void generated(int n, int q, String shape, boolean shuffled, Random random) throws Exception {
        int[] parent = tree(n, shape, random), name = names(n, shuffled, 2, random);
        int max = random.nextBoolean() ? 1_000_000_000 : 9;
        long[] value = new long[n + 1], shown = new long[n + 1], block = new long[(n >> 9) + 1];
        for (int v = 1; v <= n; v++) {
            value[v] = 1 + random.nextInt(max);
            shown[name[v]] = value[v];
            block[v >> 9] += value[v];
        }
        StringBuilder s = new StringBuilder().append(n).append(' ').append(q).append('\n'), out = new StringBuilder();
        for (int v = 1; v <= n; v++) s.append(shown[v]).append(' ');
        s.append('\n');
        writeEdges(s, parent, name, random);
        long[] below = new long[n + 1];
        for (int v = n; v >= 1; v--) {
            below[v] += value[v];
            below[parent[v]] += below[v];
        }
        for (int i = 0; i < q; i++) {
            boolean change = random.nextBoolean();
            int node = 1 + random.nextInt(n);
            int x = 1 + random.nextInt(max);
            s.append(change ? "1 " : "2 ").append(name[node]).append(change ? " " + x : "").append('\n');
            if (shape.equals("line")) {
                // the subtree of s is s..n: whole blocks of 512 first, the rest one by one
                if (change) {
                    block[node >> 9] += x - value[node];
                } else {
                    long sum = 0;
                    int v = node;
                    while (v <= n && (v & 511) != 0) sum += value[v++];
                    for (int b = v >> 9; v <= n && b < block.length; b++) sum += block[b];
                    out.append(sum).append('\n');
                }
            } else if (change) {
                for (int v = node; v != 0; v = parent[v]) below[v] += x - value[node];
            } else {
                out.append(below[node]).append('\n');
            }
            if (change) value[node] = x;
        }
        if (n <= 40 && !same(brute(s.toString()), out.toString())) throw new IllegalStateException("the reference is wrong: " + s);
        compare(s.toString(), out.toString());
    }

    public static void main(String[] args) throws Exception {
        boolean slow = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("walkSubtree") || m.getName().equals("addUpwards")) slow = true;
        }
        refuse("0 1\n1\n2 1\n");
        refuse("1 0\n5\n");
        refuse("1 1\n0\n2 1\n");                             // the value 0
        refuse("1 1\n5\n3 1\n");                             // no query of type 3
        refuse("1 1\n5\n1 1 1000000001\n");                  // the new value is too large
        refuse("3 1\n1 1 1\n1 2\n2 1\n2 1\n");               // a double edge, node 3 is alone
        refuse("2 1\n1 1\n1 2\n2 3\n");                      // no node 3

        // Examples, dry runs and edge cases
        known("5 3\n4 2 5 2 1\n1 2\n1 3\n3 4\n3 5\n2 3\n1 5 3\n2 3\n", "8 10");
        known("7 6\n4 2 5 2 1 7 3\n1 2\n1 3\n2 4\n2 5\n5 6\n5 7\n2 5\n1 6 10\n2 2\n1 2 1\n2 1\n2 3\n", "11 18 26 5");
        known("1 3\n7\n2 1\n1 1 1\n2 1\n", "7 1");
        known("3 1\n1 1 1\n1 2\n2 3\n1 2 5\n", "");
        known("2 3\n5 6\n1 2\n1 2 6\n2 2\n2 1\n", "6 11");
        known("3 3\n1 2 4\n1 3\n3 2\n2 3\n1 2 9\n2 3\n", "6 13");
        known("4 2\n1 2 3 4\n1 2\n2 3\n3 4\n2 1\n2 4\n", "10 4");
        known("3 3\n1000000000 1000000000 1000000000\n1 2\n1 3\n2 1\n1 2 1\n2 1\n", "3000000000 2000000001");

        Random random = new Random(434);
        String[] shapes = {"line", "star", "binary", "broom", "caterpillar", "deep", "random"};
        for (int n = 1; n <= 12; n++) {
            for (String shape : shapes) generated(n, 1 + random.nextInt(20), shape, true, random);
        }
        for (int t = 0; t < 300; t++) {
            generated(1 + random.nextInt(40), 1 + random.nextInt(40), t % 3 == 0 ? "deep" : "random", true, random);
        }
        for (String shape : shapes) generated(1_500, 1_500, shape, true, random);
        if (slow) {
            System.out.println("PASS " + cases + " cases");
            return;
        }
        // The largest inputs
        for (String shape : shapes) {
            boolean large = !shape.equals("broom") && !shape.equals("caterpillar") && !shape.equals("deep");
            int n = large ? 200_000 : 20_000;
            generated(n, n, shape, false, random);
            generated(n, n, shape, true, random);
        }
        // The largest sum: 200,000 nodes with the value 10^9
        int n = 200_000;
        StringBuilder s = new StringBuilder(n + " 3\n");
        for (int v = 1; v <= n; v++) s.append("1000000000 ");
        s.append('\n');
        for (int v = 2; v <= n; v++) s.append(v - 1).append(' ').append(v).append('\n');
        compare(s + "2 1\n1 200000 1\n2 1\n", "200000000000000 199999000000001");
        System.out.println("PASS " + cases + " cases");
    }
}
