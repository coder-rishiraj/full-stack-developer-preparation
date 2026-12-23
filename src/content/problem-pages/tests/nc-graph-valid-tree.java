import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Graph Valid Tree page (run by `npm run problems:verify`).
 * The expected answer comes from the definition: every pair of nodes must have exactly one path without a
 * repeated node (counted by brute force, up to 7 nodes). All graphs with up to 5 nodes are checked, 1,099 of them.
 * Larger graphs are built so that the answer is known. The edge array must be unchanged after the call.
 * Slow approach: leaving out each edge once costs about E * (n + E) steps. On a tree with 2,000 nodes that is
 * about 8 million, so every approach runs every case. The longest path makes the depth-first search 2,000 deep.
 */
class Tests {
    static int cases = 0;

    static void validate(int n, int[][] edges) {
        if (n < 1 || n > 2_000 || edges.length > 5_000) throw new IllegalStateException("bad size");
        Set<Integer> known = new HashSet<>();
        for (int[] e : edges) {
            if (e.length != 2 || e[0] < 0 || e[1] < 0 || e[0] >= n || e[1] >= n || e[0] == e[1]) throw new IllegalStateException("bad edge");
            if (!known.add(Math.min(e[0], e[1]) * n + Math.max(e[0], e[1]))) throw new IllegalStateException("repeated edge");
        }
    }

    /** The definition: exactly one simple path between every two nodes. */
    static boolean byPaths(int n, int[][] edges) {
        boolean[][] joined = new boolean[n][n];
        for (int[] e : edges) joined[e[0]][e[1]] = joined[e[1]][e[0]] = true;
        for (int a = 0; a < n; a++) {
            for (int b = a + 1; b < n; b++) if (paths(a, b, joined, new boolean[n]) != 1) return false;
        }
        return true;
    }

    static int paths(int at, int goal, boolean[][] joined, boolean[] used) {
        if (at == goal) return 1;
        used[at] = true;
        int sum = 0;
        for (int next = 0; next < joined.length; next++) {
            if (joined[at][next] && !used[next]) sum += paths(next, goal, joined, used);
        }
        used[at] = false;
        return sum;
    }

    static void check(boolean expected, int n, int[][] edges) {
        validate(n, edges);
        if (n <= 7 && byPaths(n, edges) != expected) throw new IllegalStateException("wrong expectation");
        int[][] copy = new int[edges.length][];
        for (int i = 0; i < edges.length; i++) copy[i] = edges[i].clone();
        boolean got = new Solution().validTree(n, edges);
        if (got != expected) {
            throw new AssertionError("n = " + n + ", E = " + edges.length + ": expected " + expected + (edges.length < 12 ? " for " + Arrays.deepToString(edges) : ""));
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

    static List<int[]> randomTree(Random rnd, int n, int reach) {
        List<Integer> names = new ArrayList<>();
        for (int i = 0; i < n; i++) names.add(i);
        Collections.shuffle(names, rnd);
        List<int[]> edges = new ArrayList<>();
        for (int i = 1; i < n; i++) {
            int a = names.get(i), b = names.get(i - 1 - rnd.nextInt(Math.min(i, reach)));
            edges.add(rnd.nextBoolean() ? new int[] {a, b} : new int[] {b, a});
        }
        Collections.shuffle(edges, rnd);
        return edges;
    }

    public static void main(String[] args) {
        check(true, 5, new int[][] {{0, 1}, {0, 2}, {0, 3}, {1, 4}});
        check(false, 5, new int[][] {{0, 1}, {1, 2}, {2, 3}, {1, 3}, {1, 4}});
        check(false, 5, new int[][] {{0, 1}, {1, 2}, {2, 0}, {3, 4}});              // n - 1 edges, but no tree
        // Edge cases of sections 3 and 7
        check(true, 1, new int[0][]);
        check(false, 2, new int[0][]);
        check(true, 2, new int[][] {{1, 0}});
        check(false, 4, new int[][] {{0, 1}, {2, 3}});
        check(false, 3, new int[][] {{0, 1}, {1, 2}, {2, 0}});
        check(false, 4, new int[][] {{1, 2}, {2, 3}, {3, 1}});

        refuse(0, new int[0][]);
        refuse(3, new int[][] {{1, 1}});
        refuse(3, new int[][] {{0, 1}, {1, 0}});
        refuse(3, new int[][] {{0, 3}});

        // Every graph with up to 5 nodes
        int trees = 0;
        for (int n = 1; n <= 5; n++) {
            List<int[]> pairs = new ArrayList<>();
            for (int a = 0; a < n; a++) for (int b = a + 1; b < n; b++) pairs.add(new int[] {a, b});
            for (int set = 0; set < 1 << pairs.size(); set++) {
                List<int[]> edges = new ArrayList<>();
                for (int i = 0; i < pairs.size(); i++) if ((set >> i & 1) == 1) edges.add(pairs.get(i).clone());
                int[][] graph = edges.toArray(new int[0][]);
                boolean tree = byPaths(n, graph);
                if (tree) trees++;
                check(tree, n, graph);
            }
        }
        if (trees != 1 + 1 + 3 + 16 + 125) throw new IllegalStateException("Cayley's formula says 146 trees, not " + trees);

        Random rnd = new Random(29);
        for (int t = 0; t < 300; t++) {
            int n = 6 + rnd.nextInt(60);
            List<int[]> edges = randomTree(rnd, n, 1 + rnd.nextInt(n));
            check(true, n, edges.toArray(new int[0][]));
            int[] gone = edges.remove(rnd.nextInt(edges.size()));
            check(false, n, edges.toArray(new int[0][]));                          // one edge missing
            edges.add(gone);
            Set<Integer> known = new HashSet<>();
            for (int[] e : edges) known.add(Math.min(e[0], e[1]) * n + Math.max(e[0], e[1]));
            int a, b;
            do {
                a = rnd.nextInt(n);
                b = rnd.nextInt(n);
            } while (a == b || known.contains(Math.min(a, b) * n + Math.max(a, b)));
            edges.add(new int[] {a, b});
            check(false, n, edges.toArray(new int[0][]));                          // one edge too many
        }

        int n = 2_000;
        int[][] path = new int[n - 1][], star = new int[n - 1][];
        for (int i = 0; i < n - 1; i++) {
            path[i] = new int[] {i, i + 1};
            star[i] = new int[] {n - 1, i};
        }
        check(true, n, path);
        check(true, n, star);
        check(true, n, randomTree(rnd, n, n).toArray(new int[0][]));
        int[][] ring = Arrays.copyOf(path, n);
        ring[n - 1] = new int[] {n - 1, 0};
        check(false, n, ring);
        int[][] island = path.clone();
        island[n - 2] = new int[] {n - 2, 0};                                      // a ring and one lonely node
        check(false, n, island);
        int[][] full = Arrays.copyOf(path, 5_000);
        for (int i = n - 1; i < 5_000; i++) full[i] = i < 2 * n - 3 ? new int[] {i - n + 1, i - n + 3} : new int[] {i - 2 * n + 3, i - 2 * n + 6};
        check(false, n, full);
        System.out.println("PASS " + cases + " cases");
    }
}
