import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.ArrayList;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Number of Connected Components page (run by `npm run problems:verify`).
 * The expected number comes from a table that says which node reaches which one (Warshall, up to 60 nodes), or is
 * known from how the graph was built. The edge array must be unchanged after the call.
 * Slow approach: repeating rounds over all edges takes at most n * E = 10^7 steps at the largest size
 * (2,000 nodes, 5,000 edges), so every approach runs every case. The longest path has 2,000 nodes, which is
 * also the recursion depth of the depth-first search.
 */
class Tests {
    static int cases = 0;

    static void validate(int n, int[][] edges, boolean allowNoEdges) {
        if (n < 1 || n > 2_000 || edges.length > 5_000 || edges.length < 1 && !allowNoEdges) throw new IllegalStateException("bad size");
        Set<Integer> known = new HashSet<>();
        for (int[] e : edges) {
            if (e.length != 2 || e[0] < 0 || e[1] < 0 || e[0] >= n || e[1] >= n || e[0] == e[1]) throw new IllegalStateException("bad edge");
            if (!known.add(Math.min(e[0], e[1]) * n + Math.max(e[0], e[1]))) throw new IllegalStateException("repeated edge");
        }
    }

    static int byTable(int n, int[][] edges) {
        boolean[][] reach = new boolean[n][n];
        for (int i = 0; i < n; i++) reach[i][i] = true;
        for (int[] e : edges) reach[e[0]][e[1]] = reach[e[1]][e[0]] = true;
        for (int k = 0; k < n; k++) {
            for (int i = 0; i < n; i++) {
                if (!reach[i][k]) continue;
                for (int j = 0; j < n; j++) reach[i][j] |= reach[k][j];
            }
        }
        Set<String> rows = new HashSet<>();                    // equal rows: the same component
        for (boolean[] row : reach) rows.add(Arrays.toString(row));
        return rows.size();
    }

    static void check(int expected, int n, int[][] edges) {
        validate(n, edges, true);
        if (n <= 60 && byTable(n, edges) != expected) throw new IllegalStateException("wrong expectation: " + expected);
        int[][] copy = new int[edges.length][];
        for (int i = 0; i < edges.length; i++) copy[i] = edges[i].clone();
        int got = new Solution().countComponents(n, edges);
        if (got != expected) throw new AssertionError("n = " + n + ", E = " + edges.length + ": expected " + expected + ", got " + got);
        if (!Arrays.deepEquals(copy, edges)) throw new AssertionError("the edges were changed");
        cases++;
    }

    static void refuse(int n, int[][] edges) {
        try {
            validate(n, edges, false);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] randomEdges(Random rnd, int n, int count) {
        Set<Integer> known = new HashSet<>();
        List<int[]> edges = new ArrayList<>();
        while (edges.size() < count) {
            int a = rnd.nextInt(n), b = rnd.nextInt(n);
            if (a != b && known.add(Math.min(a, b) * n + Math.max(a, b))) edges.add(new int[] {a, b});
        }
        return edges.toArray(new int[0][]);
    }

    public static void main(String[] args) {
        check(2, 5, new int[][] {{0, 1}, {1, 2}, {3, 4}});
        check(1, 5, new int[][] {{0, 1}, {1, 2}, {2, 3}, {3, 4}});
        check(3, 7, new int[][] {{2, 3}, {0, 1}, {4, 5}, {1, 3}, {0, 2}});          // the dry run
        // Edge cases of sections 3 and 7
        check(1, 2, new int[][] {{1, 0}});
        check(4, 5, new int[][] {{3, 4}});
        check(2, 4, new int[][] {{0, 1}, {1, 2}, {2, 0}});
        check(1, 4, new int[][] {{0, 1}, {2, 3}, {0, 3}});
        check(3, 3, new int[0][]);
        check(1, 1, new int[0][]);
        check(1, 5, new int[][] {{3, 4}, {2, 3}, {1, 2}, {0, 1}});

        refuse(3, new int[0][]);
        refuse(3, new int[][] {{1, 1}});
        refuse(3, new int[][] {{0, 1}, {1, 0}});
        refuse(3, new int[][] {{0, 3}});
        refuse(2_001, new int[][] {{0, 1}});

        Random rnd = new Random(29);
        for (int t = 0; t < 1_500; t++) {
            int n = 1 + rnd.nextInt(t < 1_000 ? 9 : 60);
            int[][] edges = randomEdges(rnd, n, rnd.nextInt(Math.min(n * (n - 1) / 2, n + 4) + 1));
            check(byTable(n, edges), n, edges);
        }

        int n = 2_000;
        int[][] path = new int[n - 1][], backwards = new int[n - 1][], star = new int[n - 1][];
        for (int i = 0; i < n - 1; i++) {
            path[i] = new int[] {i, i + 1};
            backwards[n - 2 - i] = new int[] {i, i + 1};
            star[i] = new int[] {i + 1, 0};
        }
        check(1, n, path);
        check(1, n, backwards);
        check(1, n, star);
        check(n - 1, n, new int[][] {{0, n - 1}});
        int[][] pairs = new int[n / 2][];
        for (int i = 0; i < n / 2; i++) pairs[i] = new int[] {i, i + n / 2};
        check(n / 2, n, pairs);
        // 5,000 edges: a path of 2,000 nodes in the slow order, and 3,001 more edges inside it
        int[][] full = Arrays.copyOf(backwards, 5_000);
        for (int i = 0; i < 3_001; i++) full[n - 1 + i] = i < n - 2 ? new int[] {i, i + 2} : new int[] {i - (n - 2), i - (n - 2) + 3};
        check(1, n, full);
        // Members of merged groups in random order: many roots change
        for (int t = 0; t < 20; t++) {
            int parts = 1 + rnd.nextInt(50);
            List<int[]> edges = new ArrayList<>();
            for (int i = parts; i < n; i++) edges.add(new int[] {i, i - parts * (1 + rnd.nextInt(i / parts))});
            java.util.Collections.shuffle(edges, rnd);
            check(parts, n, edges.toArray(new int[0][]));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
