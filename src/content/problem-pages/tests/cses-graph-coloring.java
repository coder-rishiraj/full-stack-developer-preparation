import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Graph Coloring page (run by `npm run problems:verify`).
 * Many colorings are right, so the test checks each edge and the smallest number of colors.
 * That number comes from the test's own method: it removes or keeps whole color groups in another way than the page,
 * by joining or connecting two nodes that are not neighbors. It is itself compared with all k^n colorings for n up to 4.
 * All graphs with up to 5 nodes are tested. Slow rung: the program that goes through all k^n colorings (method "tryAll")
 * gets random graphs with at most 7 nodes. All other programs get graphs with 16 nodes, also dense and special ones.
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

    /** edges is a list a1, b1, a2, b2, ... with nodes from 1 to n. */
    static boolean[][] guard(int n, int... edges) {
        if (n < 1 || n > 16 || edges.length % 2 != 0) throw new IllegalStateException("bad size");
        boolean[][] edge = new boolean[n][n];
        for (int i = 0; i < edges.length; i += 2) {
            int a = edges[i] - 1, b = edges[i + 1] - 1;
            if (a < 0 || b < 0 || a >= n || b >= n || a == b || edge[a][b]) throw new IllegalStateException("bad edge");
            edge[a][b] = edge[b][a] = true;
        }
        return edge;
    }

    static void expectBad(int n, int... edges) {
        try {
            guard(n, edges);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted an invalid graph");
    }

    static int best;

    /**
     * Two nodes without an edge either get the same color (join them) or different colors (connect them).
     * If all pairs are connected, each node needs its own color. The number of nodes left is an upper bound at each point.
     */
    static void contract(boolean[][] edge, int clique) {
        int n = edge.length;
        for (int a = 0; a < n; a++) {
            for (int b = a + 1; b < n; b++) {
                if (edge[a][b]) continue;
                if (Math.max(a, clique) >= best) return;    // the nodes before a are all connected
                boolean[][] joined = new boolean[n - 1][n - 1];
                for (int x = 0; x < n; x++) {
                    for (int y = 0; y < n; y++) {
                        if (edge[x][y]) joined[x == b ? a : x > b ? x - 1 : x][y == b ? a : y > b ? y - 1 : y] = true;
                    }
                }
                contract(joined, a);
                boolean[][] more = new boolean[n][];
                for (int x = 0; x < n; x++) more[x] = edge[x].clone();
                more[a][b] = more[b][a] = true;
                contract(more, a);
                return;
            }
        }
        best = Math.min(best, n);
    }

    static int fewest(boolean[][] edge) {
        best = edge.length;
        contract(edge, 0);
        return best;
    }

    static int fewestByAll(boolean[][] edge) {
        int n = edge.length;
        for (int k = 1; ; k++) {
            int all = (int) Math.round(Math.pow(k, n));
            for (int code = 0; code < all; code++) {
                int[] color = new int[n];
                for (int v = 0, rest = code; v < n; v++, rest /= k) color[v] = rest % k;
                boolean ok = true;
                for (int a = 0; a < n; a++) for (int b = 0; b < a; b++) if (edge[a][b] && color[a] == color[b]) ok = false;
                if (ok) return k;
            }
        }
    }

    static void check(int want, int n, int... edges) throws Exception {
        boolean[][] edge = guard(n, edges);
        StringBuilder input = new StringBuilder().append(n).append(' ').append(edges.length / 2).append('\n');
        for (int i = 0; i < edges.length; i += 2) input.append(edges[i]).append(' ').append(edges[i + 1]).append('\n');
        String[] out = run(input.toString()).trim().split("\\s+");
        cases++;
        String name = "n = " + n + ", edges " + Arrays.toString(edges);
        if (out.length != n + 1) throw new AssertionError(name + ": expected " + (n + 1) + " numbers");
        int k = Integer.parseInt(out[0]);
        if (k != want) throw new AssertionError(name + ": " + k + " colors, but the answer is " + want);
        for (int a = 0; a < n; a++) {
            int c = Integer.parseInt(out[a + 1]);
            if (c < 1 || c > k) throw new AssertionError(name + ": color " + c);
            for (int b = 0; b < a; b++) {
                if (edge[a][b] && out[a + 1].equals(out[b + 1])) throw new AssertionError(name + ": equal neighbors");
            }
        }
    }

    static int[] graph(boolean[][] edge) {
        int[] list = new int[edge.length * edge.length];
        int size = 0;
        for (int a = 0; a < edge.length; a++) {
            for (int b = 0; b < a; b++) {
                if (!edge[a][b]) continue;
                list[size++] = a + 1;
                list[size++] = b + 1;
            }
        }
        return Arrays.copyOf(list, size);
    }

    static boolean[][] random(int n, double density, Random random) {
        boolean[][] edge = new boolean[n][n];
        for (int a = 0; a < n; a++) for (int b = 0; b < a; b++) edge[a][b] = edge[b][a] = random.nextDouble() < density;
        return edge;
    }

    public static void main(String[] args) throws Exception {
        boolean slow = false;
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("tryAll")) slow = true;
        expectBad(17);
        expectBad(3, 1, 1);
        expectBad(3, 1, 4);
        expectBad(3, 1, 2, 2, 1);

        check(2, 4, 1, 2, 2, 3, 3, 4, 4, 1);                // the official example
        check(3, 5, 1, 2, 2, 3, 3, 4, 4, 5, 5, 1);          // the dry run
        check(1, 1);
        check(1, 5);
        check(2, 2, 1, 2);
        check(4, 4, 1, 2, 1, 3, 1, 4, 2, 3, 2, 4, 3, 4);
        check(2, 6, 1, 4, 2, 5, 3, 6, 1, 5, 2, 6);
        check(2, 6, 1, 2, 3, 4);
        check(3, 7, 1, 2, 2, 3, 3, 1, 5, 6);
        check(2, 8, 1, 4, 1, 6, 1, 8, 3, 2, 3, 6, 3, 8, 5, 2, 5, 4, 5, 8, 7, 2, 7, 4, 7, 6);   // greedy needs 4

        for (int n = 1; n <= 5; n++) {
            int pairs = n * (n - 1) / 2;
            for (int code = 0; code < 1 << pairs; code++) {
                boolean[][] edge = new boolean[n][n];
                int bit = 0;
                for (int a = 0; a < n; a++) for (int b = 0; b < a; b++) edge[a][b] = edge[b][a] = (code >> bit++ & 1) == 1;
                int want = fewest(edge);
                if (n <= 4 && want != fewestByAll(edge)) throw new IllegalStateException("the test's own answer is wrong");
                check(want, n, graph(edge));
            }
        }
        Random random = new Random(3308);
        for (int round = 0; round < (slow ? 150 : 60); round++) {
            int n = slow ? 6 + round % 2 : 6 + random.nextInt(5);
            boolean[][] edge = random(n, random.nextDouble(), random);
            check(fewest(edge), n, graph(edge));
        }
        if (!slow) {
            check(1, 16);
            check(16, 16, graph(random(16, 2, random)));
            boolean[][] parts = new boolean[16][16], ring = new boolean[16][16], odd = new boolean[15][15], fives = new boolean[15][15];
            for (int a = 0; a < 16; a++) {
                for (int b = 0; b < 16; b++) {
                    parts[a][b] = a % 5 != b % 5;           // five groups, all edges between them
                    ring[a][b] = Math.abs(a - b) == 1 || Math.abs(a - b) == 15;
                }
            }
            for (int a = 0; a < 15; a++) {
                for (int b = 0; b < 15; b++) {
                    odd[a][b] = Math.abs(a - b) == 1 || Math.abs(a - b) == 14;
                    int d = Math.abs(a % 5 - b % 5);        // three rings of five, all edges between different rings
                    fives[a][b] = a / 5 != b / 5 || d == 1 || d == 4;
                }
            }
            check(5, 16, graph(parts));
            check(2, 16, graph(ring));
            check(3, 15, graph(odd));
            check(9, 15, graph(fives));
            for (double density : new double[]{0.7, 0.8, 0.9}) {
                boolean[][] edge = random(16, density, random);
                check(fewest(edge), 16, graph(edge));
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
