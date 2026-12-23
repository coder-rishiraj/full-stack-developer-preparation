import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Reachability Queries page (run by `npm run problems:verify`).
 * Small graphs are compared with a table of all pairs (Warshall). Large graphs are built so that the answer to
 * each query follows from a formula: lines, circles, circles in a row, and layers of nodes.
 * Slow rungs: the one with a search for each query (method "canReach") and the one with a search for each
 * start (method "reachableFrom") get at most 2,000 nodes and 2,000 queries. The largest inputs are only
 * for the others.
 */
class Tests {
    static int cases = 0;
    static int limit = Integer.MAX_VALUE;

    interface Rule {
        boolean reaches(int a, int b);
    }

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

    /** Refuses input that the statement does not allow. */
    static void valid(int n, int[] ends, int[] queries) {
        int m = ends.length / 2, q = queries.length / 2;
        if (n < 1 || n > 50_000) throw new IllegalStateException("bad n: " + n);
        if (ends.length % 2 != 0 || m < 1 || m > 100_000) throw new IllegalStateException("bad m");
        if (queries.length % 2 != 0 || q < 1 || q > 100_000) throw new IllegalStateException("bad q");
        for (int v : ends) if (v < 1 || v > n) throw new IllegalStateException("bad node: " + v);
        for (int v : queries) if (v < 1 || v > n) throw new IllegalStateException("bad node: " + v);
        for (int i = 0; i < ends.length; i += 2) if (ends[i] == ends[i + 1]) throw new IllegalStateException("loop");
    }

    static boolean[][] closure(int n, int[] ends) {
        boolean[][] reach = new boolean[n + 1][n + 1];
        for (int v = 1; v <= n; v++) reach[v][v] = true;
        for (int i = 0; i < ends.length; i += 2) reach[ends[i]][ends[i + 1]] = true;
        for (int k = 1; k <= n; k++) {
            for (int a = 1; a <= n; a++) {
                if (!reach[a][k]) continue;
                for (int b = 1; b <= n; b++) reach[a][b] |= reach[k][b];
            }
        }
        return reach;
    }

    static void check(int n, int[] ends, int[] queries, Rule rule) throws Exception {
        valid(n, ends, queries);
        int q = queries.length / 2;
        boolean[] want = new boolean[q];
        for (int i = 0; i < q; i++) want[i] = rule.reaches(queries[2 * i], queries[2 * i + 1]);
        if (n <= 300) {
            boolean[][] reach = closure(n, ends);
            for (int i = 0; i < q; i++) {
                if (want[i] != reach[queries[2 * i]][queries[2 * i + 1]]) throw new IllegalStateException("bad rule");
            }
        }
        if (n > limit || q > limit) return;
        StringBuilder text = new StringBuilder();
        text.append(n).append(' ').append(ends.length / 2).append(' ').append(q).append('\n');
        for (int[] list : new int[][] {ends, queries}) {
            for (int i = 0; i < list.length; i += 2) text.append(list[i]).append(' ').append(list[i + 1]).append('\n');
        }
        String[] got = run(text.toString()).trim().split("\\s+");
        if (got.length != q) throw new AssertionError(got.length + " answers instead of " + q);
        for (int i = 0; i < q; i++) {
            if (!got[i].equals(want[i] ? "YES" : "NO")) {
                throw new AssertionError("query " + queries[2 * i] + " " + queries[2 * i + 1] + ": " + got[i]
                        + (n <= 20 ? "\n" + text : ", n = " + n));
            }
        }
        cases++;
    }

    /** ends = the edges, then the queries, each query followed by 1 for YES or 0 for NO. */
    static void expect(int n, int[] ends, int... asked) throws Exception {
        if (asked.length % 3 != 0) throw new IllegalStateException("incomplete query");
        int[] queries = new int[asked.length / 3 * 2];
        boolean[][] want = new boolean[n + 1][n + 1];
        for (int i = 0; i < asked.length / 3; i++) {
            int a = asked[3 * i], b = asked[3 * i + 1];
            queries[2 * i] = a;
            queries[2 * i + 1] = b;
            if (a >= 1 && a <= n && b >= 1 && b <= n) want[a][b] = asked[3 * i + 2] == 1;
        }
        check(n, ends, queries, (a, b) -> want[a][b]);
    }

    static void refuse(int n, int[] ends, int... asked) throws Exception {
        try {
            expect(n, ends, asked);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    static int[] edges(int... ends) {
        return ends;
    }

    static int[] pairs(int count, int n, boolean different, Random r) {
        int[] list = new int[2 * count];
        for (int i = 0; i < list.length; i += 2) {
            list[i] = 1 + r.nextInt(n);
            do list[i + 1] = 1 + r.nextInt(n); while (different && list[i] == list[i + 1]);
        }
        return list;
    }

    /** Edges v -> v + 1, and with `circle` > 1 each block of that many nodes is closed by an edge back. */
    static int[] line(int n, int circle, boolean down) {
        int[] ends = new int[4 * n];
        int used = 0;
        for (int v = 1; v <= n; v++) {
            int first = (v - 1) / circle * circle + 1;
            if (circle > 1 && v != first && (v % circle == 0 || v == n)) {
                ends[used++] = v;
                ends[used++] = first;
            }
            if (v < n) {
                ends[used++] = v;
                ends[used++] = v + 1;
            }
        }
        ends = Arrays.copyOf(ends, used);
        for (int i = 0; down && i < used; i++) ends[i] = n + 1 - ends[i];
        return ends;
    }

    /** From each node v two edges, to 2v and 2v + 1: b is reached from a if a is above b. */
    static int[] tree(int n) {
        int[] ends = new int[2 * (n - 1)];
        for (int v = 2; v <= n; v++) {
            ends[2 * v - 4] = v / 2;
            ends[2 * v - 3] = v;
        }
        return ends;
    }

    static boolean above(int a, int b) {
        while (b > a) b /= 2;
        return a == b;
    }

    /** Renames the nodes in both lists with the same random names. Returns the old name of each new one. */
    static int[] shuffle(int n, Random r, int[]... lists) {
        int[] name = new int[n + 1], old = new int[n + 1];
        for (int v = 1; v <= n; v++) name[v] = v;
        for (int v = n; v > 1; v--) {
            int j = 1 + r.nextInt(v), t = name[v];
            name[v] = name[j];
            name[j] = t;
        }
        for (int v = 1; v <= n; v++) old[name[v]] = v;
        for (int[] list : lists) for (int i = 0; i < list.length; i++) list[i] = name[list[i]];
        return old;
    }

    static void large(int n, int q, Random r) throws Exception {
        for (int down = 0; down < 2; down++) {
            boolean d = down == 1;
            check(n, line(n, 1, d), pairs(q, n, false, r), (a, b) -> d ? a >= b : a <= b);
            check(n, line(n, 10, d), pairs(q, n, false, r),
                    (a, b) -> d ? (n - a) / 10 <= (n - b) / 10 : (a - 1) / 10 <= (b - 1) / 10);
        }
        check(n, line(n, n, false), pairs(q, n, false, r), (a, b) -> true);
        int[] ends = tree(n), queries = pairs(q, n, false, r);
        for (int i = 0; i < queries.length; i += 4) queries[i] = queries[i + 1] >> r.nextInt(3) + 1 | 1;
        check(n, ends, queries, Tests::above);
        int[] old = shuffle(n, r, ends, queries);
        check(n, ends, queries, (a, b) -> above(old[a], old[b]));
        int[] row = line(n, 1, false), asked = pairs(q, n, false, r);
        int[] was = shuffle(n, r, row, asked);
        check(n, row, asked, (a, b) -> was[a] <= was[b]);
        // Every edge twice as often as needed: v -> v + 1 and v -> v + 2
        int[] dense = new int[2 * (2 * n - 3)];
        for (int i = 0, v = 1; v < n; v++) {
            for (int step = 1; step <= 2 && v + step <= n; step++) {
                dense[i++] = v;
                dense[i++] = v + step;
            }
        }
        check(n, dense, pairs(q, n, false, r), (a, b) -> a <= b);
        int[] was2 = shuffle(n, r, dense);
        check(n, dense, pairs(q, n, false, r), (a, b) -> was2[a] <= was2[b]);
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("canReach") || method.getName().equals("reachableFrom")) limit = 2_000;
        }
        refuse(0, edges(1, 1), 1, 1, 1);
        refuse(2, edges(), 1, 1, 1);
        refuse(2, edges(1, 3), 1, 1, 1);
        refuse(2, edges(1, 1), 1, 1, 1);
        refuse(2, edges(1, 2));
        refuse(2, edges(1, 2), 2, 1, 1);                    // wrong expected answer

        // Examples, dry runs, edge cases
        expect(4, edges(1, 2, 2, 3, 3, 1, 4, 3), 1, 3, 1, 1, 4, 0, 4, 1, 1);
        expect(6, edges(1, 2, 2, 1, 2, 3, 3, 4, 4, 3, 5, 4, 5, 6), 1, 4, 1, 4, 1, 0, 5, 3, 1, 1, 6, 0);
        expect(2, edges(1, 2), 1, 1, 1, 2, 2, 1, 1, 2, 1, 2, 1, 0);
        expect(3, edges(1, 2, 1, 2), 1, 2, 1, 1, 3, 0, 3, 3, 1);
        expect(4, edges(1, 2, 3, 4), 1, 4, 0, 3, 4, 1);
        expect(3, edges(1, 2, 2, 3, 3, 1), 3, 2, 1, 2, 1, 1);
        // The official CSES tests stored with this site
        expect(10, edges(1, 10, 10, 1, 1, 2, 9, 3, 9, 4, 10, 8, 5, 6, 5, 6, 9, 5, 2, 9), 6, 8, 0, 5, 3, 0, 4, 4, 1,
                6, 7, 0, 8, 4, 0, 6, 8, 0, 4, 8, 0, 10, 6, 1, 10, 8, 1, 9, 8, 0);
        expect(9, edges(6, 4, 5, 6, 3, 8, 7, 2, 5, 8, 3, 2, 6, 9, 8, 5, 2, 3, 5, 6, 4, 6, 7, 2, 8, 2, 6, 5, 1, 9,
                4, 1, 2, 9), 6, 3, 1);

        Random r = new Random(46);
        for (int t = 0; t < 1500; t++) {
            int n = 2 + r.nextInt(9);
            int[] ends = pairs(1 + r.nextInt(2 * n), n, true, r);
            boolean[][] reach = closure(n, ends);
            check(n, ends, pairs(1 + r.nextInt(12), n, false, r), (a, b) -> reach[a][b]);
        }
        for (int t = 0; t < 40; t++) {                      // more than 64 components, so several rounds
            int n = 60 + r.nextInt(240);
            int[] ends = pairs(n / 2 + r.nextInt(n), n, true, r);
            boolean[][] reach = closure(n, ends);
            check(n, ends, pairs(400, n, false, r), (a, b) -> reach[a][b]);
        }
        for (int n : new int[] {63, 64, 65, 128, 129, 2_000}) large(n, 1_000, r);
        if (limit == Integer.MAX_VALUE) large(50_000, 100_000, r);
        System.out.println("PASS " + cases + " cases");
    }
}
