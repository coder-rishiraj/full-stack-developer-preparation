import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Graph Paths I page (run by `npm run problems:verify`).
 * Tiny graphs are compared with a list of all paths, small k with exact numbers counted backwards from node n
 * (BigInteger, remainder only at the end). For large k there are graphs with a known formula: a ring, a complete
 * graph, the Fibonacci numbers, and also a check with exact tables that cut k into two halves (BigInteger).
 * Slow rungs: the program that follows every path (method "follow") only gets inputs with at most 3 million
 * steps and k up to 2,000, and the program that walks edge by edge (method "walkOneEdge") only inputs with k * m up to 20 million.
 */
class Tests {
    static final BigInteger P = BigInteger.valueOf(1_000_000_007);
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
        for (int[] e : edges) if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("bad node");
    }

    static void check(int n, int[][] edges, int k, long expected) throws Exception {
        guard(n, edges, k);
        if (expected < 0 || expected >= P.longValue()) throw new IllegalStateException("bad expected value");
        if (walks && (long) k * edges.length > 20_000_000) return;
        if (follows && (k > 2000 || work(n, edges, k) > 3_000_000)) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(edges.length).append(' ').append(k).append('\n');
        for (int[] e : edges) in.append(e[0]).append(' ').append(e[1]).append('\n');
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

    /** Backwards: how many ways lead from v to n. Exact numbers. */
    static long exact(int n, int[][] edges, int k) {
        BigInteger[] to = new BigInteger[n + 1];
        java.util.Arrays.fill(to, BigInteger.ZERO);
        to[n] = BigInteger.ONE;
        for (int i = 0; i < k; i++) {
            BigInteger[] next = new BigInteger[n + 1];
            java.util.Arrays.fill(next, BigInteger.ZERO);
            for (int[] e : edges) next[e[0]] = next[e[0]].add(to[e[1]]);
            to = next;
        }
        return to[1].mod(P).longValue();
    }

    static long list(int[][] edges, int node, int target, int left) {
        if (left == 0) return node == target ? 1 : 0;
        long count = 0;
        for (int[] e : edges) if (e[0] == node) count += list(edges, e[1], target, left - 1);
        return count;
    }

    /** All pairs, by cutting k into k / 2 and the rest. */
    static BigInteger[][] halves(int n, int[][] edges, int k) {
        BigInteger[][] z = new BigInteger[n][n];
        for (BigInteger[] row : z) java.util.Arrays.fill(row, BigInteger.ZERO);
        if (k == 1) {
            for (int[] e : edges) z[e[0] - 1][e[1] - 1] = z[e[0] - 1][e[1] - 1].add(BigInteger.ONE);
            return z;
        }
        BigInteger[][] half = halves(n, edges, k / 2), one = k % 2 == 1 ? halves(n, edges, 1) : null;
        BigInteger[][] twice = product(half, half);
        return one == null ? twice : product(one, twice);
    }

    static BigInteger[][] product(BigInteger[][] x, BigInteger[][] y) {
        int n = x.length;
        BigInteger[][] z = new BigInteger[n][n];
        for (int a = 0; a < n; a++) {
            for (int b = 0; b < n; b++) {
                BigInteger sum = BigInteger.ZERO;
                for (int i = 0; i < n; i++) sum = sum.add(x[a][i].multiply(y[i][b]));
                z[a][b] = sum.mod(P);
            }
        }
        return z;
    }

    static void refuse(int n, int[][] edges, int k) throws Exception {
        try {
            check(n, edges, k, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] random(Random random, int n, int m) {
        int[][] edges = new int[m][];
        for (int e = 0; e < m; e++) edges[e] = new int[] {1 + random.nextInt(n), 1 + random.nextInt(n)};
        return edges;
    }

    static int[][] complete(int n) {
        int[][] edges = new int[n * (n - 1)][];
        int size = 0;
        for (int a = 1; a <= n; a++) for (int b = 1; b <= n; b++) if (a != b) edges[size++] = new int[] {a, b};
        return edges;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("follow")) follows = true;
            if (m.getName().equals("walkOneEdge")) walks = true;
        }
        refuse(1, new int[][] {{1, 1}}, 1);                 // m may be at most n(n - 1) = 0
        refuse(2, new int[][] {{1, 2}, {2, 1}, {1, 1}}, 1);
        refuse(3, new int[][] {{1, 4}}, 1);
        refuse(3, new int[][] {{1, 2}}, 0);
        refuse(3, new int[][] {{1, 2}}, 1_000_000_001);
        refuse(3, new int[0][], 1);

        // the examples, the dry run, and the edge cases of the page
        int[][] official = {{1, 2}, {2, 3}, {3, 1}, {3, 2}}, small = {{1, 2}, {1, 3}, {2, 3}, {3, 1}};
        check(3, official, 8, 2);
        check(3, small, 5, 2);
        check(3, small, 1, 1);
        check(2, new int[][] {{1, 2}}, 1, 1);
        check(2, new int[][] {{1, 2}, {2, 1}}, 8, 0);
        check(2, new int[][] {{1, 2}, {2, 1}}, 999_999_999, 1);
        check(2, new int[][] {{2, 1}}, 1, 0);
        check(2, new int[][] {{1, 2}, {1, 2}}, 1, 2);
        check(3, new int[][] {{1, 3}, {1, 3}, {3, 3}}, 3, 2);
        check(3, new int[][] {{1, 2}, {2, 3}}, 1_000_000_000, 0);

        Random random = new Random(1723);
        for (int i = 0; i < 1500; i++) {
            int n = 2 + random.nextInt(4), m = 1 + random.nextInt(Math.min(8, n * (n - 1))), k = 1 + random.nextInt(6);
            int[][] edges = random(random, n, m);
            long want = list(edges, 1, n, k);
            if (exact(n, edges, k) != want) throw new IllegalStateException("the two references differ");
            check(n, edges, k, want);
        }
        for (int i = 0; i < 100; i++) {
            int n = 2 + random.nextInt(9), m = 1 + random.nextInt(n * (n - 1)), k = 1 + random.nextInt(300);
            int[][] edges = random(random, n, m);
            check(n, edges, k, exact(n, edges, k));
        }
        for (int i = 0; i < 60; i++) {
            int n = 2 + random.nextInt(11), m = Math.min(n * (n - 1), n + random.nextInt(3 * n));
            int k = 1 + random.nextInt(1_000_000_000);
            int[][] edges = random(random, n, m);
            check(n, edges, k, halves(n, edges, k)[0][n - 1].longValue());
        }

        // a ring of 100 nodes: one path if k = 99, 199, ..., otherwise none
        int[][] ring = new int[100][];
        for (int v = 1; v <= 100; v++) ring[v - 1] = new int[] {v, v % 100 + 1};
        check(100, ring, 99, 1);
        check(100, ring, 100, 0);
        check(100, ring, 999_999_999, 1);
        check(100, ring, 1_000_000_000, 0);

        // a complete graph: ((n - 1)^k - (-1)^k) / n paths between two different nodes
        for (int n : new int[] {2, 3, 50, 99, 100}) {
            for (int k : new int[] {1, 2, 5, 1000, 536_870_911, 999_999_999, 1_000_000_000}) {
                BigInteger sign = BigInteger.valueOf(k % 2 == 0 ? 1 : -1);
                BigInteger want = BigInteger.valueOf(n - 1).modPow(BigInteger.valueOf(k), P).subtract(sign);
                check(n, complete(n), k, want.multiply(BigInteger.valueOf(n).modInverse(P)).mod(P).longValue());
            }
        }

        // 1 -> 1, 1 -> 3, 3 -> 1: the k-th Fibonacci number
        int[][] fib = {{1, 1}, {1, 3}, {3, 1}};
        long a = 0, b = 1;
        for (int k = 1; k <= 60; k++) {
            long c = (a + b) % P.longValue();
            a = b;
            b = c;
            check(3, fib, k, a);
        }

        // the same pair 9,900 times: 9,900 different edges
        int[][] same = new int[9900][];
        for (int e = 0; e < 9900; e++) same[e] = new int[] {1, 100};
        check(100, same, 1, 9900);
        System.out.println("PASS " + cases + " cases");
    }
}
