import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Company Queries II page (run by `npm run problems:verify`).
 * Small companies are compared with a table "y is above x" that is built by joining pairs: of all people who are
 * above both, the one on the lowest level. In large ones, the expected answers come from formulas (path, two
 * branches, caterpillar, binary heap numbers) or, for random companies, which are flat, from walking up.
 * Slow rungs: the two versions that walk (methods "markAndFind" and "climb") skip inputs in which the levels of
 * the asked employees add up to more than 60 million.
 */
class Tests {
    static int cases = 0;
    static boolean walks = false;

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
        long steps = 0;
        int[] depth = new int[parent.length];
        for (int v = 2; v < parent.length; v++) depth[v] = depth[parent[v]] + 1;
        for (int[] p : ask) steps += depth[p[0]] + depth[p[1]];
        if (walks && steps > 60_000_000) return;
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
            int answer = 0;
            for (int y = 1; y < parent.length; y++) {
                if (above[y][p[0]] && above[y][p[1]] && (answer == 0 || level(above, y) > level(above, answer))) answer = y;
            }
            s.append(answer).append(' ');
        }
        return s.toString();
    }

    /** Large companies: a formula where the shape has one. */
    static int large(int[] parent, String shape, int a, int b) {
        if (a == b) return a;
        switch (shape) {
            case "path": return Math.min(a, b);
            case "star": return 1;
            case "binary": {
                int x = 32 - Integer.numberOfLeadingZeros(a), y = 32 - Integer.numberOfLeadingZeros(b);
                a >>= Math.max(0, x - y);
                b >>= Math.max(0, y - x);
                return a >> (32 - Integer.numberOfLeadingZeros(a ^ b));
            }
            case "caterpillar": {                           // from a leaf to the long line 1, 2, 4, 6, ...
                if (a > 1) a -= a % 2;
                if (b > 1) b -= b % 2;
                return Math.min(a, b);
            }
            case "fork": return a % 2 == b % 2 ? Math.min(a, b) : 1;        // lines 1, 3, 5, ... and 1, 2, 4, ...
            default:
                while (a != b) {
                    if (a > b) a = parent[a];               // a boss has a smaller number
                    else b = parent[b];
                }
                return a;
        }
    }

    static void big(int n, int q, String shape, Random random) throws Exception {
        int[] parent = tree(n, shape, random);
        int[][] ask = new int[q][];
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int a = i < 3 ? n : 1 + random.nextInt(n);
            int b = i == 0 ? Math.max(1, n - 1) : i == 1 ? n : i == 2 ? 1 : 1 + random.nextInt(n);
            ask[i] = random.nextBoolean() ? new int[] {a, b} : new int[] {b, a};
            s.append(large(parent, shape, a, b)).append(' ');
        }
        if (n <= 40 && !same(closure(parent, ask), s.toString())) throw new IllegalStateException("the references differ: " + shape);
        check(parent, ask, s.toString());
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("markAndFind") || m.getName().equals("climb")) walks = true;
        }
        refuse(new int[] {0, 0, 2}, new int[][] {{1, 1}});              // own boss
        refuse(new int[] {0, 0, 3, 1}, new int[][] {{1, 1}});           // the boss has a larger number
        refuse(new int[] {0, 0, 1}, new int[][] {{2, 0}});              // nobody has the number 0
        refuse(new int[] {0, 0, 1}, new int[][] {{3, 1}});              // or 3
        refuse(new int[] {0, 0, 1}, new int[0][]);

        example("5 3\n1 1 3 3\n4 5\n2 5\n1 4\n", "3 1 1");             // the CSES example
        example("11 4\n1 2 3 4 5 6 3 8 9 2\n7 10\n7 4\n11 9\n6 6\n", "3 4 2 6");     // the dry runs
        example("11 4\n1 2 3 4 5 6 3 8 9 2\n7 9\n4 8\n1 10\n10 7\n", "3 3 1 3");
        example("1 1\n\n1 1\n", "1");
        example("2 3\n1\n1 2\n2 1\n2 2\n", "1 1 2");
        // Official CSES tests
        example("10 10\n1 2 3 4 5 6 7 8 9\n6 9\n8 10\n10 3\n5 1\n8 10\n2 10\n8 9\n4 1\n10 1\n10 6\n", "6 8 3 1 8 2 8 1 1 6");

        Random random = new Random(1688);
        String[] shapes = {"path", "star", "binary", "caterpillar", "fork", "deep", "random"};
        for (int t = 0; t < 700; t++) big(1 + random.nextInt(25), 1 + random.nextInt(30), shapes[t % 7], random);
        for (String shape : shapes) big(3_000, 3_000, shape, random);
        for (String shape : shapes) if (!shape.equals("deep")) big(200_000, 200_000, shape, random);
        big(1, 200_000, "path", random);
        big(200_000, 1, "path", random);
        System.out.println("PASS " + cases + " cases");
    }
}
