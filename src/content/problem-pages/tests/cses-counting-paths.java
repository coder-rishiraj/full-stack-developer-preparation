import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Counting Paths page (run by `npm run problems:verify`).
 * Small trees: node v is on the path from a to b exactly if dist(a, v) + dist(v, b) = dist(a, b), with
 * distances from Floyd-Warshall. Shared code with the page: none. Larger trees: the reference climbs in the
 * generator's own numbering, where parents have smaller numbers. Large lines: an array of differences over
 * the positions, since a path is a range there. The references are checked against each other on small trees.
 * Slow rungs (methods "searchPath" and "climb") stop at trees with 1,500 nodes and 1,500 paths; the others
 * also get 200,000 nodes and 200,000 paths in every shape.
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
        int n = number(st, 1, 200_000), m = number(st, 1, 200_000);
        int[][] d = distances(edges(st, n));
        int[] count = new int[n + 1];
        for (int i = 0; i < m; i++) {
            int a = number(st, 1, n), b = number(st, 1, n);
            for (int v = 1; v <= n; v++) if (d[a][v] + d[v][b] == d[a][b]) count[v]++;
        }
        if (st.hasMoreTokens()) throw new IllegalStateException("too much input");
        return join(count);
    }

    static String join(int[] count) {
        StringBuilder s = new StringBuilder();
        for (int v = 1; v < count.length; v++) s.append(count[v]).append(' ');
        return s.toString();
    }

    static void generated(int n, int m, String shape, boolean shuffled, Random random) throws Exception {
        int[] parent = tree(n, shape, random), name = names(n, shuffled, 1, random);
        StringBuilder s = new StringBuilder().append(n).append(' ').append(m).append('\n');
        writeEdges(s, parent, name, random);
        long[] line = new long[n + 2];
        int[] count = new int[n + 1];
        for (int i = 0; i < m; i++) {
            int a = 1 + random.nextInt(n), b = random.nextInt(10) == 0 ? a : 1 + random.nextInt(n);
            s.append(name[a]).append(' ').append(name[b]).append('\n');
            if (shape.equals("line")) {
                line[Math.min(a, b)]++;
                line[Math.max(a, b) + 1]--;
                continue;
            }
            while (a != b) {                                // the larger number is never an ancestor
                count[name[Math.max(a, b)]]++;
                if (a > b) a = parent[a];
                else b = parent[b];
            }
            count[name[a]]++;
        }
        if (shape.equals("line")) {
            for (int v = 1; v <= n; v++) {
                line[v] += line[v - 1];
                count[name[v]] = (int) line[v];
            }
        }
        String expected = join(count);
        if (n <= 40 && !same(brute(s.toString()), expected)) throw new IllegalStateException("the reference is wrong: " + s);
        compare(s.toString(), expected);
    }

    public static void main(String[] args) throws Exception {
        boolean slow = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("searchPath") || m.getName().equals("climb")) slow = true;
        }
        refuse("0 1\n1 1\n");
        refuse("1 0\n");
        refuse("3 1\n1 2\n2 1\n1 3\n");                       // a double edge, node 3 is alone
        refuse("4 1\n1 2\n2 3\n3 1\n1 4\n");                  // a cycle
        refuse("2 1\n1 2\n1 3\n");                           // no node 3
        refuse("2 2\n1 2\n1 2\n");                           // a path is missing

        // Examples, dry runs and edge cases
        known("5 3\n1 2\n1 3\n3 4\n3 5\n1 3\n2 5\n1 4\n", "3 1 3 1 1");
        known("7 4\n1 2\n1 3\n2 4\n2 5\n5 6\n5 7\n4 6\n6 3\n2 7\n5 5\n", "1 3 1 1 4 2 1");
        known("1 3\n1 1\n1 1\n1 1\n", "3");
        known("3 2\n1 2\n2 3\n3 3\n3 3\n", "0 0 2");
        known("4 1\n1 2\n2 3\n3 4\n4 1\n", "1 1 1 1");
        known("3 1\n1 3\n3 2\n2 3\n", "0 1 1");              // a parent with a larger number than its child
        known("2 3\n1 2\n1 2\n2 1\n1 2\n", "3 3");          // the same path three times
        known("5 1\n1 2\n1 3\n1 4\n1 5\n2 5\n", "1 1 0 0 1");

        Random random = new Random(433);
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
        // The largest inputs. In a line, all paths from end to end give the largest count.
        for (String shape : shapes) {
            if (shape.equals("line") || shape.equals("star") || shape.equals("binary") || shape.equals("random")) {
                generated(200_000, 200_000, shape, false, random);
                generated(200_000, 200_000, shape, true, random);
            } else {
                generated(20_000, 20_000, shape, true, random);
            }
        }
        int n = 200_000;
        StringBuilder s = new StringBuilder().append(n + " " + n + "\n"), all = new StringBuilder();
        for (int v = 2; v <= n; v++) s.append(v - 1).append(' ').append(v).append('\n');
        for (int i = 0; i < n; i++) s.append("1 200000\n");
        for (int v = 1; v <= n; v++) all.append("200000 ");
        compare(s.toString(), all.toString());
        System.out.println("PASS " + cases + " cases");
    }
}
