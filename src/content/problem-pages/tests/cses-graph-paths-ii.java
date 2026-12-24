import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Graph Paths II page (run by `npm run problems:verify`).
 * Tiny graphs are compared with a list of all paths, small k with shortest ways counted backwards from node n.
 * For large k there are graphs with a known answer (a ring, one weight for all edges, a cheap pair of edges)
 * and a check with tables that cut k into two halves (missing paths are null there, not a large number).
 * Slow rungs: the program that follows every path (method "follow") only gets inputs with at most 3 million
 * steps and k up to 2,000, and the program that walks edge by edge (method "walkOneEdge") only inputs with k * m up to 20 million.
 */
class Tests {
    static int cases = 0;
    static boolean follows = false, walks = false;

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
        return buf.toString("US-ASCII").trim();
    }

    static void guard(int n, int[][] edges, int k) {
        int m = edges.length;
        if (n < 1 || n > 100 || m < 1 || m > n * (n - 1) || k < 1 || k > 1_000_000_000) throw new IllegalStateException("bad size");
        for (int[] e : edges) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("bad node");
            if (e[2] < 1 || e[2] > 1_000_000_000) throw new IllegalStateException("bad weight");
        }
    }

    static void check(int n, int[][] edges, int k, long expected) throws Exception {
        guard(n, edges, k);
        if (expected != -1 && (expected < k || expected > k * 1_000_000_000L)) throw new IllegalStateException("bad expected value");
        if (walks && (long) k * edges.length > 20_000_000) return;
        if (follows && (k > 2000 || work(n, edges, k) > 3_000_000)) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(edges.length).append(' ').append(k).append('\n');
        for (int[] e : edges) in.append(e[0]).append(' ').append(e[1]).append(' ').append(e[2]).append('\n');
        String got = run(in.toString());
        if (!got.equals("" + expected)) throw new AssertionError("n = " + n + ", k = " + k + ": expected " + expected + " but got " + got);
        cases++;
    }

    /** Looks at edges that the program with the recursion needs. */
    static double work(int n, int[][] edges, int k) {
        double[] now = new double[n + 1];
        now[1] = 1;
        double total = 0;
        for (int i = 0; i <= k; i++) {
            double[] next = new double[n + 1];
            double before = total;
            for (double v : now) total += v * edges.length;
            if (total == before) return total;              // no path is left
            if (total > 3_000_000) return total;
            for (int[] e : edges) next[e[1]] += now[e[0]];
            now = next;
        }
        return total;
    }

    /** Backwards: the shortest way from v to n, -1 for none. */
    static long backwards(int n, int[][] edges, int k) {
        long[] to = new long[n + 1];
        java.util.Arrays.fill(to, -1);
        to[n] = 0;
        for (int i = 0; i < k; i++) {
            long[] next = new long[n + 1];
            java.util.Arrays.fill(next, -1);
            for (int[] e : edges) {
                if (to[e[1]] < 0) continue;
                long length = e[2] + to[e[1]];
                if (next[e[0]] < 0 || length < next[e[0]]) next[e[0]] = length;
            }
            to = next;
        }
        return to[1];
    }

    static long shortest;

    static void list(int[][] edges, int node, int target, int left, long length) {
        if (left == 0) {
            if (node == target && (shortest < 0 || length < shortest)) shortest = length;
            return;
        }
        for (int[] e : edges) if (e[0] == node) list(edges, e[1], target, left - 1, length + e[2]);
    }

    /** All pairs, by cutting k into k / 2 and the rest. */
    static Long[][] halves(int n, int[][] edges, int k) {
        if (k == 1) {
            Long[][] z = new Long[n][n];
            for (int[] e : edges) {
                Long old = z[e[0] - 1][e[1] - 1];
                if (old == null || old > e[2]) z[e[0] - 1][e[1] - 1] = (long) e[2];
            }
            return z;
        }
        Long[][] half = halves(n, edges, k / 2), twice = join(half, half);
        return k % 2 == 0 ? twice : join(halves(n, edges, 1), twice);
    }

    static Long[][] join(Long[][] x, Long[][] y) {
        int n = x.length;
        Long[][] z = new Long[n][n];
        for (int a = 0; a < n; a++) {
            for (int b = 0; b < n; b++) {
                for (int i = 0; i < n; i++) {
                    if (x[a][i] == null || y[i][b] == null) continue;
                    long length = Math.addExact(x[a][i], y[i][b]);
                    if (z[a][b] == null || length < z[a][b]) z[a][b] = length;
                }
            }
        }
        return z;
    }

    static void refuse(int n, int[][] edges, int k) throws Exception {
        try {
            check(n, edges, k, -1);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] random(Random random, int n, int m, int most) {
        int[][] edges = new int[m][];
        for (int e = 0; e < m; e++) edges[e] = new int[] {1 + random.nextInt(n), 1 + random.nextInt(n), 1 + random.nextInt(most)};
        return edges;
    }

    static int[][] complete(int n, int weight) {
        int[][] edges = new int[n * (n - 1)][];
        int size = 0;
        for (int a = 1; a <= n; a++) for (int b = 1; b <= n; b++) if (a != b) edges[size++] = new int[] {a, b, weight};
        return edges;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("follow")) follows = true;
            if (m.getName().equals("walkOneEdge")) walks = true;
        }
        int big = 1_000_000_000;
        refuse(1, new int[][] {{1, 1, 1}}, 1);              // m may be at most n(n - 1) = 0
        refuse(3, new int[][] {{1, 4, 1}}, 1);
        refuse(3, new int[][] {{1, 2, 0}}, 1);
        refuse(3, new int[][] {{1, 2, big + 1}}, 1);
        refuse(3, new int[][] {{1, 2, 1}}, 0);
        refuse(3, new int[][] {{1, 2, 1}}, big + 1);

        // the examples, the dry run, and the edge cases of the page
        int[][] official = {{1, 2, 5}, {2, 3, 4}, {3, 1, 1}, {3, 2, 2}};
        int[][] small = {{1, 2, 1}, {1, 3, 7}, {2, 3, 2}, {3, 1, 4}};
        check(3, official, 8, 27);
        long[] bySteps = {7, 3, 18, 14, 10};
        for (int k = 1; k <= 5; k++) check(3, small, k, bySteps[k - 1]);
        check(2, new int[][] {{1, 2, 1}}, 1, 1);
        check(2, new int[][] {{2, 1, 5}}, 1, -1);
        check(2, new int[][] {{1, 2, 5}, {2, 1, 6}}, 8, -1);
        check(3, new int[][] {{1, 3, 9}, {1, 3, 4}, {3, 3, 3}}, 3, 10);
        check(3, new int[][] {{1, 3, 4}, {1, 3, 9}, {3, 3, 3}}, 3, 10);
        check(2, new int[][] {{1, 2, big}, {2, 1, big}}, 999_999_999, 999_999_999_000_000_000L);
        check(3, new int[][] {{1, 2, big}, {2, 1, big}, {2, 3, big}, {3, 2, big}, {1, 3, big}}, big, 1_000_000_000_000_000_000L);
        check(3, new int[][] {{1, 2, 1}, {2, 3, 1}}, big, -1);

        Random random = new Random(1724);
        for (int i = 0; i < 1500; i++) {
            int n = 2 + random.nextInt(4), m = 1 + random.nextInt(Math.min(8, n * (n - 1))), k = 1 + random.nextInt(6);
            int[][] edges = random(random, n, m, i % 2 == 0 ? 9 : big);
            shortest = -1;
            list(edges, 1, n, k, 0);
            if (backwards(n, edges, k) != shortest) throw new IllegalStateException("the two references differ");
            check(n, edges, k, shortest);
        }
        for (int i = 0; i < 200; i++) {
            int n = 2 + random.nextInt(19), m = 1 + random.nextInt(Math.min(3 * n, n * (n - 1))), k = 1 + random.nextInt(300);
            int[][] edges = random(random, n, m, big);
            check(n, edges, k, backwards(n, edges, k));
        }
        for (int i = 0; i < 100; i++) {
            int n = 2 + random.nextInt(14), m = Math.min(n * (n - 1), n + random.nextInt(3 * n));
            int k = 1 + random.nextInt(big);
            int[][] edges = random(random, n, m, big);
            Long want = halves(n, edges, k)[0][n - 1];
            check(n, edges, k, want == null ? -1 : want);
        }

        // a ring of 100 nodes, edge v costs v: one path if k = 99, 199, ..., otherwise none
        int[][] ring = new int[100][];
        for (int v = 1; v <= 100; v++) ring[v - 1] = new int[] {v, v % 100 + 1, v};
        check(100, ring, 99, 4950);
        check(100, ring, 100, -1);
        check(100, ring, 999_999_999, 5050L * 9_999_999 + 4950);
        check(100, ring, big, -1);

        // all pairs: with one weight, and with a cheap pair 1 -> 2 -> 1 and the exit 2 -> n
        for (int n : new int[] {3, 50, 100}) {
            for (int k : new int[] {1, 2, 1000, 536_870_911, 999_999_999, big}) {
                check(n, complete(n, big), k, (long) k * big);
                if (k % 2 == 1) continue;
                int[][] cheap = complete(n, big);
                for (int[] e : cheap) {
                    if (e[0] + e[1] == 3) e[2] = 1;
                    if (e[0] == 2 && e[1] == n) e[2] = 5;
                }
                check(n, cheap, k, k - 1 + 5);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
