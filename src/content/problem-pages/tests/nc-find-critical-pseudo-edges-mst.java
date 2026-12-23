import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Find Critical/Pseudo Edges MST page (run by `npm run problems:verify`).
 * The expected lists come from two searches per edge: are its ends connected by lighter edges, and are they
 * connected by the other edges that are not heavier? For at most 11 edges they are compared with the definition:
 * all sets of edges, all minimum spanning trees.
 * Slow rung: the solution with "allSelections" doubles its work with each edge and gets only cases with at most 15
 * edges. The others also run on 100 vertices and 200 edges.
 */
class Tests {
    static int cases = 0;

    static boolean isSlow() {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("allSelections")) return true;
        }
        return false;
    }

    static void validate(int n, int[][] edges) {
        if (n < 2 || n > 100) throw new IllegalStateException("bad n");
        if (edges.length < 1 || edges.length > Math.min(200, n * (n - 1) / 2)) throw new IllegalStateException("bad number of edges");
        boolean[][] used = new boolean[n][n];
        for (int[] e : edges) {
            if (e.length != 3 || e[0] < 0 || e[0] >= e[1] || e[1] >= n || e[2] < 1 || e[2] > 1000) throw new IllegalStateException("bad edge");
            if (used[e[0]][e[1]]) throw new IllegalStateException("the same pair twice");
            used[e[0]][e[1]] = true;
        }
        boolean[] seen = new boolean[n];
        walk(0, edges, -1, 1000, seen);
        for (boolean s : seen) if (!s) throw new IllegalStateException("not connected");
    }

    /** Marks everything that v reaches without edge "skip" over edges of weight at most "limit". */
    static void walk(int v, int[][] edges, int skip, int limit, boolean[] seen) {
        seen[v] = true;
        for (int i = 0; i < edges.length; i++) {
            int[] e = edges[i];
            if (i == skip || e[2] > limit || (e[0] != v && e[1] != v)) continue;
            int w = e[0] + e[1] - v;
            if (!seen[w]) walk(w, edges, skip, limit, seen);
        }
    }

    static boolean connected(int[][] edges, int n, int i, int limit) {
        boolean[] seen = new boolean[n];
        walk(edges[i][0], edges, i, limit, seen);
        return seen[edges[i][1]];
    }

    static List<List<Integer>> bySearch(int n, int[][] edges) {
        List<Integer> critical = new ArrayList<>(), pseudo = new ArrayList<>();
        for (int i = 0; i < edges.length; i++) {
            if (!connected(edges, n, i, edges[i][2])) critical.add(i);
            else if (!connected(edges, n, i, edges[i][2] - 1)) pseudo.add(i);
        }
        return List.of(critical, pseudo);
    }

    static List<List<Integer>> byDefinition(int n, int[][] edges) {
        int best = Integer.MAX_VALUE, inAll = 0, inSome = 0;
        for (int set = 0; set < 1 << edges.length; set++) {
            if (Integer.bitCount(set) != n - 1) continue;
            boolean[] reach = new boolean[n];
            reach[0] = true;
            int sum = 0;
            for (int round = 1; round < n; round++) {
                for (int i = 0; i < edges.length; i++) {
                    if ((set >> i & 1) == 1 && (reach[edges[i][0]] || reach[edges[i][1]])) reach[edges[i][0]] = reach[edges[i][1]] = true;
                }
            }
            boolean all = true;
            for (boolean r : reach) all &= r;
            for (int i = 0; i < edges.length; i++) if ((set >> i & 1) == 1) sum += edges[i][2];
            if (!all || sum > best) continue;
            if (sum < best) {
                inAll = set;
                inSome = 0;
            }
            best = sum;
            inAll &= set;
            inSome |= set;
        }
        List<Integer> critical = new ArrayList<>(), pseudo = new ArrayList<>();
        for (int i = 0; i < edges.length; i++) {
            if ((inAll >> i & 1) == 1) critical.add(i);
            else if ((inSome >> i & 1) == 1) pseudo.add(i);
        }
        return List.of(critical, pseudo);
    }

    static void check(String onPage, int n, int[][] edges) {
        validate(n, edges);
        List<List<Integer>> want = bySearch(n, edges);
        if (onPage != null && !onPage.equals(want.toString())) throw new IllegalStateException("wrong expectation: " + onPage + ", not " + want);
        if (edges.length <= 11 && !byDefinition(n, edges).equals(want)) throw new IllegalStateException("the two test methods disagree");
        if (isSlow() && edges.length > 15) return;
        String before = Arrays.deepToString(edges);
        List<List<Integer>> got = new Solution().findCriticalAndPseudoCriticalEdges(n, edges);
        if (got.size() != 2) throw new AssertionError("expected two lists, got " + got.size());
        List<List<Integer>> sorted = new ArrayList<>();
        for (List<Integer> list : got) {
            List<Integer> copy = new ArrayList<>(list);
            Collections.sort(copy);                               // the order inside each list is free
            if (new HashSet<>(copy).size() != copy.size()) throw new AssertionError("an edge is listed twice");
            sorted.add(copy);
        }
        if (!sorted.equals(want)) throw new AssertionError("n = " + n + ", " + before + ": expected " + want + ", got " + got);
        if (!before.equals(Arrays.deepToString(edges))) throw new AssertionError("the input was changed");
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

    /** A random tree and more random edges, at most m in total. */
    static int[][] random(Random rnd, int n, int m, int maxWeight) {
        Set<Integer> used = new HashSet<>();
        List<int[]> edges = new ArrayList<>();
        m = Math.min(m, n * (n - 1) / 2);
        for (int v = 1; v < n; v++) add(edges, used, rnd.nextInt(v), v, 1 + rnd.nextInt(maxWeight));
        while (edges.size() < m) add(edges, used, rnd.nextInt(n), rnd.nextInt(n), 1 + rnd.nextInt(maxWeight));
        Collections.shuffle(edges, rnd);
        return edges.toArray(new int[0][]);
    }

    static void add(List<int[]> edges, Set<Integer> used, int a, int b, int w) {
        int x = Math.min(a, b), y = Math.max(a, b);
        if (x != y && used.add(x * 100 + y)) edges.add(new int[] {x, y, w});
    }

    public static void main(String[] args) {
        // Examples and the dry run on the page
        check("[[0, 1], [2, 3, 4, 5]]", 5, new int[][] {{0, 1, 1}, {1, 2, 1}, {2, 3, 2}, {0, 3, 2}, {0, 4, 3}, {3, 4, 3}, {1, 4, 6}});
        check("[[], [0, 1, 2, 3]]", 4, new int[][] {{0, 1, 1}, {1, 2, 1}, {2, 3, 1}, {0, 3, 1}});
        check("[[3], [0, 1, 2]]", 4, new int[][] {{0, 1, 2}, {1, 2, 2}, {0, 2, 2}, {2, 3, 2}});
        // Edge cases of sections 3 and 7
        check("[[0], []]", 2, new int[][] {{0, 1, 1000}});
        check("[[0, 1], []]", 3, new int[][] {{0, 1, 1}, {1, 2, 2}, {0, 2, 3}});
        check("[[0, 1, 2], []]", 4, new int[][] {{0, 1, 5}, {1, 2, 9}, {2, 3, 1}});
        check("[[0], [1, 2]]", 3, new int[][] {{0, 1, 1}, {1, 2, 5}, {0, 2, 5}});
        check("[[3], [0, 1, 2]]", 4, new int[][] {{0, 1, 1}, {1, 2, 1}, {0, 2, 1}, {2, 3, 1000}});

        refuse(1, new int[0][]);
        refuse(3, new int[][] {{0, 1, 1}});
        refuse(3, new int[][] {{0, 1, 1}, {0, 1, 2}, {1, 2, 1}});
        refuse(3, new int[][] {{1, 0, 1}, {1, 2, 1}});
        refuse(3, new int[][] {{0, 1, 1001}, {1, 2, 1}});
        refuse(2, new int[][] {{0, 1, 1}, {0, 1, 1}});

        Random rnd = new Random(1489);
        for (int t = 0; t < 1200; t++) {
            int n = 2 + rnd.nextInt(5);
            check(null, n, random(rnd, n, n - 1 + rnd.nextInt(6), t % 4 == 0 ? 1000 : 1 + rnd.nextInt(4)));
        }
        for (int t = 0; t < 150; t++) {
            int n = 8 + rnd.nextInt(30);
            check(null, n, random(rnd, n, n + rnd.nextInt(2 * n), 1 + rnd.nextInt(6)));
        }
        // The largest inputs
        for (int maxWeight : new int[] {1, 2, 5, 30, 1000}) {
            for (int t = 0; t < 4; t++) {
                check(null, 100, random(rnd, 100, 200, maxWeight));
                check(null, 21, random(rnd, 21, 200, maxWeight));
            }
        }
        int[][] chain = new int[99][], ring = new int[100][];
        for (int i = 0; i < 99; i++) chain[i] = ring[i] = new int[] {i, i + 1, 1000};
        ring[99] = new int[] {0, 99, 1000};
        check(null, 100, chain);
        check(null, 100, ring);
        System.out.println("PASS " + cases + " cases");
    }
}
