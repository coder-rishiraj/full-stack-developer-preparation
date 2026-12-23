import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Cycle Finding page (run by `npm run problems:verify`).
 * Any negative cycle is accepted: the checker wants the first node again at the end, all other nodes
 * different, an edge for every step (the cheapest copy counts) and a negative sum.
 * Whether a negative cycle exists comes from Floyd-Warshall for small graphs, from the construction otherwise.
 * Slow rungs: all paths (method "extend") gets at most 7 nodes, one run per start ("searchFrom") at most 100.
 */
class Tests {
    static int cases = 0, limit;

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
        for (int[] e : edges) sb.append(e[0]).append(' ').append(e[1]).append(' ').append(e[2]).append('\n');
        return sb.toString();
    }

    static void validate(int n, int[][] edges) {
        if (n < 1 || n > 2500) throw new IllegalStateException("bad n: " + n);
        if (edges.length < 1 || edges.length > 5000) throw new IllegalStateException("bad m: " + edges.length);
        for (int[] e : edges) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("no such node");
            if (Math.abs((long) e[2]) > 1_000_000_000L) throw new IllegalStateException("bad length: " + e[2]);
        }
    }

    /** Is there a node with a negative way back to itself? For few nodes only. */
    static boolean negative(int n, int[][] edges) {
        final long none = Long.MAX_VALUE;
        long[][] d = new long[n + 1][n + 1];
        for (long[] row : d) Arrays.fill(row, none);
        for (int[] e : edges) d[e[0]][e[1]] = Math.min(d[e[0]][e[1]], e[2]);
        for (int k = 1; k <= n; k++) {
            for (int i = 1; i <= n; i++) {
                for (int j = 1; j <= n; j++) {
                    if (d[i][k] != none && d[k][j] != none) d[i][j] = Math.min(d[i][j], d[i][k] + d[k][j]);
                }
            }
        }
        for (int v = 1; v <= n; v++) if (d[v][v] < 0) return true;
        return false;
    }

    static void judge(int n, int[][] edges, boolean exists, String output) {
        String[] out = output.trim().split("\\s+");
        String got = cut(text(n, edges)) + "got " + cut(String.join(" ", out)) + ": ";
        if (!exists) {
            if (out.length != 1 || !out[0].equals("NO")) throw new AssertionError(got + "expected NO");
            return;
        }
        if (!out[0].equals("YES")) throw new AssertionError(got + "there is a negative cycle");
        int k = out.length - 1;
        if (k < 2 || !out[1].equals(out[k])) throw new AssertionError(got + "not closed");
        Set<Integer> seen = new HashSet<>();
        long sum = 0;
        for (int i = 1; i < k; i++) {
            int a = Integer.parseInt(out[i]), b = Integer.parseInt(out[i + 1]);
            if (!seen.add(a)) throw new AssertionError(got + "node " + a + " twice");
            long cheapest = Long.MAX_VALUE;
            for (int[] e : edges) if (e[0] == a && e[1] == b) cheapest = Math.min(cheapest, e[2]);
            if (cheapest == Long.MAX_VALUE) throw new AssertionError(got + "no edge " + a + " -> " + b);
            sum += cheapest;
        }
        if (sum >= 0) throw new AssertionError(got + "the sum is " + sum);
    }

    static void check(int n, int[][] edges, boolean exists) throws Exception {
        validate(n, edges);
        if (n <= 10 && negative(n, edges) != exists) throw new IllegalStateException("the test is wrong: " + text(n, edges));
        if (n > limit) return;
        judge(n, edges, exists, run(text(n, edges)));
        cases++;
    }

    static void refuse(int n, int[]... edges) throws Exception {
        try {
            check(n, edges, false);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void reject(int n, int[][] edges, boolean exists, String output) {
        try {
            judge(n, edges, exists, output);
        } catch (AssertionError e) {
            return;
        }
        throw new IllegalStateException("the checker accepted " + output);
    }

    static int[] e(int a, int b, int c) {
        return new int[] {a, b, c};
    }

    public static void main(String[] args) throws Exception {
        limit = has("extend") ? 7 : has("searchFrom") ? 100 : 2500;
        refuse(2);
        refuse(1, e(1, 2, 1));
        refuse(1, e(1, 1, -1_000_000_001));
        refuse(1, e(1, 1, -1));                                 // there is one, but the test claims none

        final int max = 1_000_000_000;
        int[][] two = {e(2, 1, 4), e(2, 3, 1), e(3, 4, 2), e(4, 2, -5), e(4, 5, 1)};
        reject(5, two, true, "NO");
        reject(5, two, true, "YES\n2 3 4");
        reject(5, two, true, "YES\n3 2 4 3");
        reject(5, two, true, "YES\n4 2 3 4 5");
        reject(5, two, true, "YES\n2 3 4 2 3 4 2");
        reject(2, new int[][] {e(1, 2, 1), e(2, 1, -1)}, true, "YES\n1 2 1");

        check(4, new int[][] {e(1, 2, 1), e(2, 4, 1), e(3, 1, 1), e(4, 1, -3), e(4, 3, -2)}, true);
        check(5, two, true);
        check(1, new int[][] {e(1, 1, -1)}, true);
        check(1, new int[][] {e(1, 1, 0)}, false);
        check(3, new int[][] {e(1, 2, 1), e(2, 3, -3), e(3, 1, 2)}, false);
        check(2, new int[][] {e(1, 2, 3), e(2, 1, -4)}, true);
        check(2, new int[][] {e(1, 2, 5), e(1, 2, 1), e(2, 1, -2)}, true);
        check(4, new int[][] {e(1, 2, 1), e(3, 4, 1), e(4, 3, -2)}, true);
        check(3, new int[][] {e(2, 3, -1), e(1, 2, -1)}, false);
        check(3, new int[][] {e(1, 2, -max), e(2, 3, -max), e(3, 1, -max)}, true);
        check(5, new int[][] {e(1, 2, 1), e(2, 3, 1), e(3, 1, 1), e(1, 4, -2), e(4, 5, -2), e(5, 1, 0)}, true);

        Random random = new Random(1197);
        for (int i = 0; i < 6000; i++) {
            int n = 1 + random.nextInt(i % 2 == 0 ? 7 : 10), m = 1 + random.nextInt(2 * n);
            int low = -3 - random.nextInt(4), high = 4 + random.nextInt(9);
            int[][] edges = new int[m][];
            for (int j = 0; j < m; j++) {
                edges[j] = e(1 + random.nextInt(n), 1 + random.nextInt(n), low + random.nextInt(high - low + 1));
            }
            check(n, edges, negative(n, edges));
        }

        for (int n : new int[] {100, 2500}) {
            int[][] chain = new int[2 * n][], ring = new int[2 * n][];
            for (int i = 0; i < 2 * n; i++) {
                chain[i] = i < n - 1 ? e(n - 1 - i, n - i, -max) : e(i % n + 1, i % n + 1, 0);
                ring[i] = i < n ? e(n - i, (n - i) % n + 1, i == 0 ? -(n - 1) : 1) : e(i % n + 1, i % n + 1, 0);
            }
            check(n, chain, false);                             // listed backwards: needs all rounds
            check(n, ring, false);                              // one ring through all nodes with sum 0
            ring[0] = e(n, 1, -n);
            check(n, ring, true);                               // the same ring with sum -1
            chain[2 * n - 1] = e(n, n - 1, max - 1);
            check(n, chain, true);                              // a long way in, a small cycle at its end
            int[][] loops = new int[2 * n][];
            Arrays.fill(loops, e(1, 1, -max));
            check(n, loops, true);                              // the values shrink fastest here
            int[][] down = new int[2 * n][];
            for (int i = 0; i < 2 * n; i++) {                   // edges to larger numbers only: no cycle
                int a = 1 + random.nextInt(n - 1);
                down[i] = e(a, a + 1 + random.nextInt(n - a), random.nextInt(2 * max + 1) - max);
            }
            check(n, down, false);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
