import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.math.BigInteger;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Game Routes page (run by `npm run problems:verify`).
 * The expected answer comes from powers of the adjacency matrix with BigInteger (the number of ways with
 * exactly 1, 2, 3, ... teleporters, added up), and from a formula for the large graphs.
 * Slow rungs: counting one by one (method "play") only gets cases with at most a few thousand routes and
 * a depth of at most 1,000. The recursion with memory (method "remember") gets a depth of at most 1,000.
 */
class Tests {
    static final BigInteger MOD = BigInteger.valueOf(1_000_000_007);
    static int cases = 0;
    static boolean slow, deep;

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

    static String cut(String s) {
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    static String text(int n, int[][] edges) {
        StringBuilder sb = new StringBuilder().append(n).append(' ').append(edges.length).append('\n');
        for (int[] e : edges) sb.append(e[0]).append(' ').append(e[1]).append('\n');
        return sb.toString();
    }

    static int[] e(int a, int b) {
        return new int[] {a, b};
    }

    /** reach[a][b]: there is a way with at least one edge from a to b (Floyd-Warshall). */
    static boolean[][] closure(int n, int[][] edges) {
        boolean[][] reach = new boolean[n + 1][n + 1];
        for (int[] e : edges) reach[e[0]][e[1]] = true;
        for (int k = 1; k <= n; k++) {
            for (int i = 1; i <= n; i++) {
                for (int j = 1; j <= n; j++) reach[i][j] |= reach[i][k] && reach[k][j];
            }
        }
        return reach;
    }

    static boolean cyclic(int n, int[][] edges) {
        boolean[][] reach = closure(n, edges);
        for (int v = 1; v <= n; v++) if (reach[v][v]) return true;
        return false;
    }

    static void validate(int n, int[][] edges) {
        if (n < 1 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (edges.length < 1 || edges.length > 200_000) throw new IllegalStateException("bad m: " + edges.length);
        for (int[] e : edges) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("no such level");
        }
    }

    /** Ways from 1 to n: the sum over all lengths of the entries of the matrix powers. */
    static BigInteger brute(int n, int[][] edges) {
        BigInteger[] now = new BigInteger[n + 1];
        java.util.Arrays.fill(now, BigInteger.ZERO);
        now[1] = BigInteger.ONE;
        BigInteger sum = now[n];
        for (int length = 1; length < n; length++) {
            BigInteger[] then = new BigInteger[n + 1];
            java.util.Arrays.fill(then, BigInteger.ZERO);
            for (int[] e : edges) then[e[1]] = then[e[1]].add(now[e[0]]);
            now = then;
            sum = sum.add(now[n]);
        }
        return sum;
    }

    static void small(int n, int[]... edges) throws Exception {
        validate(n, edges);
        if (cyclic(n, edges)) throw new IllegalStateException("a directed cycle");
        BigInteger all = brute(n, edges);
        check(n, edges, all.mod(MOD).longValue(), all.bitLength() < 16, n <= 1_000);
    }

    static void check(int n, int[][] edges, long want, boolean fewRoutes, boolean shallow) throws Exception {
        validate(n, edges);
        if (slow && !fewRoutes || (slow || deep) && !shallow) return;
        String input = text(n, edges);
        String got = run(input).trim();
        if (!got.equals("" + want)) throw new AssertionError(cut(input) + "expected " + want + " but got " + cut(got));
        cases++;
    }

    static void refuse(int n, int[]... edges) throws Exception {
        try {
            small(n, edges);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        slow = has("play");
        deep = has("remember");
        refuse(1, e(1, 1));
        refuse(3);
        refuse(3, e(1, 4));
        refuse(3, e(1, 2), e(2, 3), e(3, 1));
        refuse(3, e(1, 3), e(2, 2));

        // Examples, dry runs and edge cases on the page
        small(4, e(1, 2), e(2, 4), e(1, 3), e(3, 4), e(1, 4));
        small(6, e(1, 3), e(1, 4), e(5, 3), e(3, 2), e(4, 2), e(2, 6), e(3, 6));
        small(2, e(1, 2));
        small(2, e(2, 1));
        small(2, e(1, 2), e(1, 2));
        small(3, e(1, 2));
        small(4, e(1, 2), e(3, 2), e(2, 4));
        small(4, e(1, 4), e(4, 2), e(2, 3));
        small(4, e(1, 3), e(3, 2), e(2, 4));
        small(3, e(2, 1), e(1, 3));

        Random random = new Random(32);
        for (int t = 0; t < 1500; t++) {
            int n = 2 + random.nextInt(9);
            int m = 1 + random.nextInt(3 * n);
            int[] label = new int[n];
            for (int i = 0; i < n; i++) {
                int j = random.nextInt(i + 1);
                label[i] = label[j];
                label[j] = i + 1;
            }
            int[][] edges = new int[m][];
            for (int i = 0; i < m; i++) {
                int a = random.nextInt(n), b = random.nextInt(n);
                while (a == b) b = random.nextInt(n);
                edges[i] = e(label[Math.min(a, b)], label[Math.max(a, b)]);
            }
            small(n, edges);
        }

        // k levels, two teleporters from each to the next: 2^(k-1) routes
        for (int k : new int[] {12, 32, 64, 1_000, 100_000}) {
            int[][] twice = new int[2 * (k - 1)][];
            for (int i = 1; i < k; i++) twice[2 * i - 2] = twice[2 * i - 1] = e(i, i + 1);
            check(k, twice, BigInteger.TWO.modPow(BigInteger.valueOf(k - 1), MOD).longValue(), k <= 12, k <= 1_000);
        }
        // Steps of 1 or 2 levels: Fibonacci numbers; and the same with the numbers in the middle turned round
        for (int n : new int[] {20, 1_000, 100_000}) {
            int[][] up = new int[2 * n - 3][], down = new int[2 * n - 3][];
            int k = 0;
            for (int i = 1; i < n; i++) {
                for (int j = i + 1; j <= Math.min(n, i + 2); j++) {
                    up[k] = e(i, j);
                    down[k++] = e(i == 1 ? 1 : n + 1 - i, j == n ? n : n + 1 - j);
                }
            }
            long x = 1, y = 1;
            for (int i = 2; i < n; i++) {
                long z = (x + y) % 1_000_000_007;
                x = y;
                y = z;
            }
            check(n, up, y, n <= 20, n <= 1_000);
            check(n, down, y, n <= 20, n <= 1_000);
        }
        // 199,995 teleporters: 99,997 middle levels, and one more that nobody can reach
        int n = 100_000, k = 0;
        int[][] wide = new int[2 * (n - 3) + 1][];
        for (int i = 2; i < n - 1; i++) {
            wide[k++] = e(1, i);
            wide[k++] = e(i, n);
        }
        wide[k] = e(n - 1, n);
        check(n, wide, n - 3, true, true);
        System.out.println("PASS " + cases + " cases");
    }
}
