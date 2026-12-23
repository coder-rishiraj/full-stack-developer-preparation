import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tests for every "class Solution" on the Minimum Height Trees page (run by `npm run problems:verify`).
 * The answer may come in any order, so it is compared as a set, and it must not contain a label twice.
 * The expected set comes from a table of all distances (Floyd-Warshall, up to 40 nodes) or is known from the shape.
 * Slow approach: the program with "heightFrom" makes one search per root. It gets n up to 2,000 (4 million visits).
 * The others also run on 20,000 nodes: a path, a star, a broom and random trees.
 */
class Tests {
    static final boolean SLOW = Arrays.stream(Solution.class.getDeclaredMethods()).anyMatch(m -> m.getName().equals("heightFrom"));
    static int cases = 0;

    static void validate(int n, int[][] edges) {
        if (n < 1 || n > 20_000 || edges.length != n - 1) throw new IllegalStateException("bad size");
        int[] name = new int[n];
        for (int i = 0; i < n; i++) name[i] = i;
        for (int[] e : edges) {
            if (e[0] < 0 || e[1] < 0 || e[0] >= n || e[1] >= n) throw new IllegalStateException("bad label");
            int a = e[0], b = e[1];
            while (name[a] != a) a = name[a] = name[name[a]];
            while (name[b] != b) b = name[b] = name[name[b]];
            if (a == b) throw new IllegalStateException("a cycle, a loop or a repeated edge: not a tree");
            name[a] = b;
        }
    }

    static Set<Integer> byTable(int n, int[][] edges) {
        int[][] d = new int[n][n];
        for (int[] row : d) Arrays.fill(row, 1_000);
        for (int i = 0; i < n; i++) d[i][i] = 0;
        for (int[] e : edges) d[e[0]][e[1]] = d[e[1]][e[0]] = 1;
        for (int k = 0; k < n; k++) {
            for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) d[i][j] = Math.min(d[i][j], d[i][k] + d[k][j]);
        }
        int best = 1_000;
        Set<Integer> roots = new TreeSet<>();
        for (int i = 0; i < n; i++) {
            int height = Arrays.stream(d[i]).max().getAsInt();
            if (height < best) roots.clear();
            best = Math.min(best, height);
            if (height == best) roots.add(i);
        }
        if (roots.size() > 2) throw new IllegalStateException("more than two centres");
        return roots;
    }

    static void check(Set<Integer> expected, int n, int[][] edges) {
        validate(n, edges);
        if (n <= 40 && !byTable(n, edges).equals(expected)) throw new IllegalStateException("wrong expectation: " + expected);
        if (SLOW && n > 2_000) return;
        int[][] copy = new int[edges.length][];
        for (int i = 0; i < edges.length; i++) copy[i] = edges[i].clone();
        List<Integer> got = new Solution().findMinHeightTrees(n, edges);
        if (got.size() != expected.size() || !new HashSet<>(got).equals(expected)) {
            throw new AssertionError("n = " + n + ": expected " + expected + ", got " + (got.size() < 20 ? got : got.size() + " labels") + (n < 12 ? " for " + Arrays.deepToString(edges) : ""));
        }
        if (!Arrays.deepEquals(copy, edges)) throw new AssertionError("the edges were changed");
        cases++;
    }

    static void refuse(int n, int[][] edges) {
        try {
            validate(n, edges);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** A random tree: node i hangs below one of the reach nodes before it, then all labels are mixed. */
    static int[][] randomTree(Random rnd, int n, int reach) {
        List<Integer> names = new ArrayList<>();
        for (int i = 0; i < n; i++) names.add(i);
        Collections.shuffle(names, rnd);
        List<int[]> edges = new ArrayList<>();
        for (int i = 1; i < n; i++) edges.add(new int[] {names.get(i), names.get(i - 1 - rnd.nextInt(Math.min(i, reach)))});
        Collections.shuffle(edges, rnd);
        return edges.toArray(new int[0][]);
    }

    static int[][] path(int n) {
        int[][] edges = new int[n - 1][];
        for (int i = 0; i < n - 1; i++) edges[i] = new int[] {i, i + 1};
        return edges;
    }

    public static void main(String[] args) {
        check(Set.of(1), 4, new int[][] {{1, 0}, {1, 2}, {1, 3}});
        check(Set.of(3, 4), 6, new int[][] {{3, 0}, {3, 1}, {3, 2}, {3, 4}, {5, 4}});
        check(Set.of(3, 4), 7, new int[][] {{1, 0}, {1, 2}, {1, 3}, {3, 4}, {4, 5}, {5, 6}});      // the dry run
        // Edge cases of sections 3 and 7
        check(Set.of(0), 1, new int[0][]);
        check(Set.of(0, 1), 2, new int[][] {{0, 1}});
        check(Set.of(1), 3, path(3));
        check(Set.of(2), 5, path(5));
        check(Set.of(2, 3), 6, path(6));
        check(Set.of(4), 5, new int[][] {{4, 0}, {4, 1}, {4, 2}, {4, 3}});

        refuse(3, new int[][] {{0, 1}});
        refuse(4, new int[][] {{0, 1}, {1, 2}, {2, 0}});
        refuse(3, new int[][] {{0, 1}, {1, 0}});
        refuse(2, new int[][] {{0, 2}});

        Random rnd = new Random(29);
        for (int t = 0; t < 2_000; t++) {
            int n = 1 + rnd.nextInt(t < 1_500 ? 10 : 40);
            int[][] edges = randomTree(rnd, n, 1 + rnd.nextInt(n));
            check(byTable(n, edges), n, edges);
        }

        for (int n : new int[] {1_999, 2_000, 19_999, 20_000}) {
            check(n % 2 == 1 ? Set.of(n / 2) : Set.of(n / 2 - 1, n / 2), n, path(n));
            int[][] star = new int[n - 1][];
            for (int i = 0; i < n - 1; i++) star[i] = new int[] {i, n - 1};
            check(Set.of(n - 1), n, star);
            // A broom: a path of n / 2 nodes 0 .. n/2 - 1, and all other nodes hang on its last node
            int stick = n / 2;
            int[][] broom = path(n);
            for (int i = stick; i < n; i++) broom[i - 1] = new int[] {stick - 1, i};
            // the longest path has stick + 1 nodes: 0 .. stick - 1 and one hair
            check((stick + 1) % 2 == 1 ? Set.of(stick / 2) : Set.of((stick + 1) / 2 - 1, (stick + 1) / 2), n, broom);
        }
        // Large random trees: compare with the two-ends rule, computed here from a distance array
        for (int t = 0; t < 6; t++) {
            int n = t < 2 ? 2_000 : 20_000;
            int[][] edges = randomTree(rnd, n, t % 2 == 0 ? n : 3);
            check(byEnds(n, edges), n, edges);
        }
        System.out.println("PASS " + cases + " cases");
    }

    /** The height of every root is its larger distance to the two ends of a longest path. */
    static Set<Integer> byEnds(int n, int[][] edges) {
        List<List<Integer>> adj = new ArrayList<>();
        for (int i = 0; i < n; i++) adj.add(new ArrayList<>());
        for (int[] e : edges) {
            adj.get(e[0]).add(e[1]);
            adj.get(e[1]).add(e[0]);
        }
        int[] first = distances(0, adj);
        int one = 0;
        for (int i = 0; i < n; i++) if (first[i] > first[one]) one = i;
        int[] fromOne = distances(one, adj);
        int two = one;
        for (int i = 0; i < n; i++) if (fromOne[i] > fromOne[two]) two = i;
        int[] fromTwo = distances(two, adj);
        int best = n;
        Set<Integer> roots = new HashSet<>();
        for (int i = 0; i < n; i++) {
            int height = Math.max(fromOne[i], fromTwo[i]);
            if (height < best) roots.clear();
            best = Math.min(best, height);
            if (height == best) roots.add(i);
        }
        return roots;
    }

    static int[] distances(int start, List<List<Integer>> adj) {
        int[] d = new int[adj.size()];
        Arrays.fill(d, -1);
        d[start] = 0;
        List<Integer> order = new ArrayList<>(List.of(start));
        for (int i = 0; i < order.size(); i++) {
            for (int next : adj.get(order.get(i))) {
                if (d[next] == -1) {
                    d[next] = d[order.get(i)] + 1;
                    order.add(next);
                }
            }
        }
        return d;
    }
}
