import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Redundant Connection page (run by `npm run problems:verify`).
 * The expected edge comes from an independent check: an edge can go exactly if its two ends still reach each other
 * without it (reachability table, up to 40 nodes). For larger graphs the cycle is known from the way the graph was
 * built, so the expected edge is the last cycle edge of the input. The edges must be unchanged after the call, and
 * the answer must not be one of the caller's own arrays.
 * Slow approaches: n is at most 1,000, so even one search per edge is about 3 million steps. Every approach runs
 * every case. The recursive search gets 1,000 nodes in one path, where it is about 1,000 calls deep.
 */
class Tests {
    static int cases = 0;

    static void validate(int[][] edges) {
        int n = edges.length;
        if (n < 3 || n > 1_000) throw new IllegalStateException("bad size");
        Set<Integer> known = new HashSet<>();
        int[] group = new int[n + 1];
        for (int i = 1; i <= n; i++) group[i] = i;
        int groups = n;
        for (int[] e : edges) {
            if (e.length != 2 || e[0] < 1 || e[0] >= e[1] || e[1] > n) throw new IllegalStateException("bad edge");
            if (!known.add(e[0] * 2_000 + e[1])) throw new IllegalStateException("repeated edge");
            int a = group[e[0]], b = group[e[1]];
            if (a != b) {
                for (int i = 1; i <= n; i++) if (group[i] == b) group[i] = a;
                groups--;
            }
        }
        if (groups != 1) throw new IllegalStateException("not connected");
    }

    static int[] byTable(int[][] edges) {
        int n = edges.length;
        for (int skip = n - 1; skip >= 0; skip--) {
            boolean[][] reach = new boolean[n + 1][n + 1];
            for (int i = 0; i < n; i++) if (i != skip) reach[edges[i][0]][edges[i][1]] = reach[edges[i][1]][edges[i][0]] = true;
            for (int k = 1; k <= n; k++) {
                for (int i = 1; i <= n; i++) {
                    if (!reach[i][k]) continue;
                    for (int j = 1; j <= n; j++) reach[i][j] |= reach[k][j];
                }
            }
            if (reach[edges[skip][0]][edges[skip][1]]) return edges[skip];
        }
        throw new IllegalStateException("no edge can be removed");
    }

    static void check(int[] expected, int[][] edges) {
        validate(edges);
        if (edges.length <= 40 && !Arrays.equals(byTable(edges), expected)) {
            throw new IllegalStateException("wrong expectation " + Arrays.toString(expected));
        }
        int[][] copy = new int[edges.length][];
        for (int i = 0; i < edges.length; i++) copy[i] = edges[i].clone();
        int[] got = new Solution().findRedundantConnection(edges);
        if (!Arrays.equals(expected, got)) {
            throw new AssertionError("n = " + edges.length + ": expected " + Arrays.toString(expected) + ", got " + Arrays.toString(got));
        }
        if (!Arrays.deepEquals(copy, edges)) throw new AssertionError("the edges were changed");
        for (int[] e : edges) if (e == got) throw new AssertionError("the answer is the caller's own array");
        cases++;
    }

    static void refuse(int[][] edges) {
        try {
            validate(edges);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** A cycle of the given length, trees hanging on it, shuffled names, shuffled order. */
    static void random(Random rnd, int n, int length) {
        List<Integer> names = new ArrayList<>();
        for (int i = 1; i <= n; i++) names.add(i);
        Collections.shuffle(names, rnd);
        List<int[]> edges = new ArrayList<>();
        Set<int[]> cycle = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (int i = 0; i < n; i++) {
            int a = names.get(i), b = names.get(i < length ? (i + 1) % length : rnd.nextInt(i));
            int[] e = {Math.min(a, b), Math.max(a, b)};
            edges.add(e);
            if (i < length) cycle.add(e);
        }
        Collections.shuffle(edges, rnd);
        int[] expected = null;
        for (int[] e : edges) if (cycle.contains(e)) expected = e.clone();
        check(expected, edges.toArray(new int[0][]));
    }

    public static void main(String[] args) {
        check(new int[] {2, 3}, new int[][] {{1, 2}, {1, 3}, {2, 3}});
        check(new int[] {1, 4}, new int[][] {{1, 2}, {2, 3}, {3, 4}, {1, 4}, {1, 5}});            // and the dry run
        // Edge cases of sections 3 and 7
        check(new int[] {1, 2}, new int[][] {{1, 3}, {2, 3}, {1, 2}});
        check(new int[] {2, 3}, new int[][] {{1, 2}, {1, 3}, {2, 3}, {3, 4}, {4, 5}, {5, 6}});
        check(new int[] {1, 6}, new int[][] {{1, 2}, {3, 4}, {5, 6}, {2, 3}, {4, 5}, {1, 6}});
        check(new int[] {1, 4}, new int[][] {{3, 4}, {1, 2}, {2, 4}, {3, 5}, {1, 4}});
        check(new int[] {3, 4}, new int[][] {{1, 2}, {2, 3}, {2, 4}, {3, 4}});

        refuse(new int[][] {{1, 2}, {1, 2}});
        refuse(new int[][] {{1, 2}, {1, 3}, {1, 2}});
        refuse(new int[][] {{1, 2}, {1, 3}, {3, 2}});
        refuse(new int[][] {{1, 2}, {1, 3}, {2, 4}});
        refuse(new int[][] {{1, 2}, {1, 3}, {2, 3}, {5, 6}, {4, 5}, {4, 6}});

        Random rnd = new Random(31);
        for (int t = 0; t < 1_500; t++) {
            int n = 3 + rnd.nextInt(t < 1_000 ? 7 : 30);
            random(rnd, n, 3 + rnd.nextInt(n - 2));
        }

        int n = 1_000;
        int[][] ring = new int[n][], early = new int[n][], star = new int[n][];
        for (int i = 0; i < n - 1; i++) {
            ring[i] = new int[] {i + 1, i + 2};
            star[i] = new int[] {1, i + 2};
        }
        ring[n - 1] = new int[] {1, n};
        star[n - 1] = new int[] {n - 1, n};
        check(new int[] {1, n}, ring);
        check(new int[] {n - 1, n}, star);
        early[0] = new int[] {1, 2};
        early[1] = new int[] {2, 3};
        early[2] = new int[] {1, 3};
        for (int i = 3; i < n; i++) early[i] = new int[] {i, i + 1};
        check(new int[] {1, 3}, early);
        Collections.reverse(Arrays.asList(ring));
        check(new int[] {1, 2}, ring);
        for (int t = 0; t < 40; t++) random(rnd, n, 3 + rnd.nextInt(n - 2));
        System.out.println("PASS " + cases + " cases");
    }
}
