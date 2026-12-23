import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Company Queries I page (run by `npm run problems:verify`).
 * Small companies are compared with a table "y is above x" that is built by joining pairs. In large ones, the
 * expected answers come from formulas (path, two branches, caterpillar, binary heap numbers) or, for random
 * companies, which are flat, from walking up.
 * Slow rungs: walking (method "walk") skips inputs that need more than 60 million steps. Storing all chains
 * (method "extend") skips companies whose chains have more than 20 million entries together.
 */
class Tests {
    static int cases = 0;
    static boolean walks = false, stores = false;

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

    /** The guard: a legal company and legal questions. */
    static void legal(int[] parent, int[][] ask) {
        int n = parent.length - 1;
        if (n < 1 || n > 200_000 || ask.length < 1 || ask.length > 200_000) throw new IllegalStateException("bad size");
        for (int v = 2; v <= n; v++) if (parent[v] < 1 || parent[v] > v - 1) throw new IllegalStateException("bad boss");
        for (int[] p : ask) if (p[0] < 1 || p[0] > n || p[1] < 1 || p[1] > n) throw new IllegalStateException("bad question");
    }

    static String text(int[] parent, int[][] ask) {
        StringBuilder s = new StringBuilder().append(parent.length - 1).append(' ').append(ask.length).append('\n');
        for (int v = 2; v < parent.length; v++) s.append(parent[v]).append(v + 1 < parent.length ? ' ' : '\n');
        if (parent.length == 2) s.append('\n');             // the line with the bosses is empty
        for (int[] p : ask) s.append(p[0]).append(' ').append(p[1]).append('\n');
        return s.toString();
    }

    /** Reads an input in the judge's format back into bosses and questions. */
    static void example(String input, String expected) throws Exception {
        StringTokenizer st = new StringTokenizer(input);
        int[] parent = new int[Integer.parseInt(st.nextToken()) + 1];
        int[][] ask = new int[Integer.parseInt(st.nextToken())][2];
        for (int v = 2; v < parent.length; v++) parent[v] = Integer.parseInt(st.nextToken());
        for (int[] p : ask) for (int i = 0; i < 2; i++) p[i] = Integer.parseInt(st.nextToken());
        if (st.hasMoreTokens()) throw new IllegalStateException("the input is too long");
        if (!same(closure(parent, ask), expected)) throw new IllegalStateException("bad expected value: " + brief(input));
        check(parent, ask, expected);
    }

    static void refuse(int[] parent, int[][] ask) throws Exception {
        try {
            check(parent, ask, "");
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** above[y][x]: y is x or somebody above x. Worked out by joining pairs, not by walking up. */
    static boolean[][] above(int[] parent) {
        int n = parent.length - 1;
        boolean[][] above = new boolean[n + 1][n + 1];
        for (int v = 1; v <= n; v++) above[v][v] = above[parent[v]][v] = true;
        for (int m = 1; m <= n; m++) {
            for (int y = 1; y <= n; y++) {
                for (int x = 1; x <= n; x++) if (above[y][m] && above[m][x]) above[y][x] = true;
            }
        }
        return above;
    }

    /** How many people are above x. */
    static int level(boolean[][] above, int x) {
        int level = -1;
        for (int y = 1; y < above.length; y++) if (above[y][x]) level++;
        return level;
    }

    static void check(int[] parent, int[][] ask, String expected) throws Exception {
        legal(parent, ask);
        long steps = 0, stored = 0;
        int[] depth = new int[parent.length];
        for (int v = 2; v < parent.length; v++) stored += depth[v] = depth[parent[v]] + 1;
        for (int[] p : ask) steps += Math.min(depth[p[0]], p[1]);
        if (walks && steps > 60_000_000) return;
        if (stores && stored > 20_000_000) return;
        String got = run(text(parent, ask));
        if (!same(got, expected)) {
            throw new AssertionError(brief(text(parent, ask)) + "expected " + brief(expected) + " but got " + brief(got));
        }
        cases++;
    }

    static String closure(int[] parent, int[][] ask) {
        boolean[][] above = above(parent);
        StringBuilder s = new StringBuilder();
        for (int[] p : ask) {
            int answer = -1;
            for (int y = 1; y < parent.length; y++) {
                if (above[y][p[0]] && level(above, y) == level(above, p[0]) - p[1]) answer = y;
            }
            s.append(answer).append(' ');
        }
        return s.toString();
    }

    /** Large companies: a formula where the shape has one. */
    static int large(int[] parent, String shape, int x, int k) {
        switch (shape) {
            case "path": return x > k ? x - k : -1;
            case "star": return k == 1 && x > 1 ? 1 : -1;
            case "binary": return k < 31 && x >> k > 0 ? x >> k : -1;
            case "caterpillar": {
                if (x > 1 && x % 2 == 1) {                  // from a leaf to the long line 1, 2, 4, 6, ...
                    x--;
                    k--;
                }
                if (x == 1) return k == 0 ? 1 : -1;
                return x / 2 > k ? x - 2 * k : x / 2 == k ? 1 : -1;
            }
            case "fork": {                                  // the lines 1, 3, 5, ... and 1, 2, 4, 6, ...
                int depth = x / 2;
                return k > depth ? -1 : k == depth ? 1 : x - 2 * k;
            }
            default:
                for (; k > 0 && x > 0; k--) x = parent[x];
                return x == 0 ? -1 : x;
        }
    }

    static void big(int n, int q, String shape, Random random) throws Exception {
        int[] parent = tree(n, shape, random);
        int[][] ask = new int[q][];
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int x = i < 3 ? n : 1 + random.nextInt(n);
            int k = i == 0 ? n : i == 1 ? Math.max(1, n - 1) : 1 + random.nextInt(random.nextBoolean() ? n : Math.min(n, 1 + x / 2));
            ask[i] = new int[] {x, k};
            s.append(large(parent, shape, x, k)).append(' ');
        }
        if (n <= 40 && !same(closure(parent, ask), s.toString())) throw new IllegalStateException("the references differ: " + shape);
        check(parent, ask, s.toString());
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("walk")) walks = true;
            if (m.getName().equals("extend")) stores = true;
        }
        refuse(new int[] {0, 0, 2}, new int[][] {{1, 1}});              // own boss
        refuse(new int[] {0, 0, 3, 1}, new int[][] {{1, 1}});           // the boss has a larger number
        refuse(new int[] {0, 0, 1}, new int[][] {{2, 0}});              // k = 0
        refuse(new int[] {0, 0, 1}, new int[][] {{3, 1}});              // nobody has the number 3
        refuse(new int[] {0, 0, 1}, new int[0][]);

        example("5 3\n1 1 3 3\n4 1\n4 2\n4 3\n", "3 1 -1");            // the CSES example
        example("10 3\n1 2 3 3 5 6 7 1 9\n8 5\n4 1\n10 3\n", "2 3 -1");                 // the dry runs
        example("10 4\n1 2 3 3 5 6 7 1 9\n8 6\n8 7\n1 1\n10 2\n", "1 -1 -1 1");
        example("1 1\n\n1 1\n", "-1");
        example("4 2\n1 2 3\n4 3\n4 4\n", "1 -1");
        // Official CSES tests
        example("10 10\n1 2 3 4 5 6 7 8 9\n6 1\n7 4\n6 2\n10 4\n9 7\n8 5\n1 1\n9 8\n4 1\n4 3\n", "5 3 4 6 2 3 -1 1 3 1");
        example("10 10\n1 1 1 1 1 1 1 1 1\n10 1\n6 1\n8 1\n3 1\n4 1\n1 1\n5 1\n9 1\n9 1\n5 1\n", "1 1 1 1 1 -1 1 1 1 1");

        Random random = new Random(1687);
        String[] shapes = {"path", "star", "binary", "caterpillar", "fork", "deep", "random"};
        for (int t = 0; t < 700; t++) big(1 + random.nextInt(25), 1 + random.nextInt(30), shapes[t % 7], random);
        for (String shape : shapes) big(3_000, 3_000, shape, random);
        for (String shape : shapes) if (!shape.equals("deep")) big(200_000, 200_000, shape, random);
        big(1, 200_000, "path", random);
        big(200_000, 1, "path", random);
        System.out.println("PASS " + cases + " cases");
    }
}
