import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Clone Graph page (run by `npm run problems:verify`).
 * A graph is given as LeetCode's adjacency list: entry i holds the neighbours of the node with value i + 1.
 * The checks compare node objects, not only values: the copy must have exactly one new node per original, its
 * neighbour lists must hold the right copies in the same order, no original node or list may appear in the copy,
 * and the original graph must be unchanged after the call.
 * Slow approach: the index search takes at most about 2 * 9,900 * 100 steps on the complete graph with 100 nodes,
 * so every approach runs every case. The longest path makes the recursion 100 deep.
 */
class Node {
    public int val;
    public List<Node> neighbors;

    public Node() {
        val = 0;
        neighbors = new ArrayList<Node>();
    }

    public Node(int _val) {
        val = _val;
        neighbors = new ArrayList<Node>();
    }

    public Node(int _val, ArrayList<Node> _neighbors) {
        val = _val;
        neighbors = _neighbors;
    }
}

class Tests {
    static int cases = 0;

    static void validate(int[][] adj) {
        int n = adj.length;
        if (n > 100) throw new IllegalStateException("more than 100 nodes");
        boolean[][] joined = new boolean[n + 1][n + 1];
        for (int i = 1; i <= n; i++) {
            for (int next : adj[i - 1]) {
                if (next < 1 || next > n || next == i || joined[i][next]) throw new IllegalStateException("bad or repeated neighbour");
                joined[i][next] = true;
            }
        }
        boolean[] seen = new boolean[n + 1];
        List<Integer> order = new ArrayList<>();
        if (n > 0) order.add(1);
        if (n > 0) seen[1] = true;
        for (int i = 0; i < order.size(); i++) {
            for (int next = 1; next <= n; next++) {
                if (joined[order.get(i)][next] != joined[next][order.get(i)]) throw new IllegalStateException("one-way edge");
                if (joined[order.get(i)][next] && !seen[next]) {
                    seen[next] = true;
                    order.add(next);
                }
            }
        }
        if (order.size() != n) throw new IllegalStateException("not connected");
    }

    static void check(int[][] adj) {
        validate(adj);
        int n = adj.length;
        Node[] originals = new Node[n + 1];
        for (int i = 1; i <= n; i++) originals[i] = new Node(i);
        for (int i = 1; i <= n; i++) for (int next : adj[i - 1]) originals[i].neighbors.add(originals[next]);
        List<List<Node>> lists = new ArrayList<>();
        for (int i = 1; i <= n; i++) lists.add(originals[i].neighbors);

        Node copy = new Solution().cloneGraph(n == 0 ? null : originals[1]);
        if (n == 0) {
            if (copy != null) throw new AssertionError("the copy of an empty graph is null");
            cases++;
            return;
        }
        Map<Node, Integer> known = new IdentityHashMap<>();
        for (int i = 1; i <= n; i++) known.put(originals[i], -1);
        Node[] copies = new Node[n + 1];
        List<Node> order = new ArrayList<>();
        if (copy == null || copy.val != 1) throw new AssertionError("the answer is not a node with value 1");
        order.add(copy);
        for (int i = 0; i < order.size(); i++) {
            Node node = order.get(i);
            Integer before = known.put(node, node.val);
            if (before != null && before == -1) throw new AssertionError("the copy contains the original node " + node.val);
            if (before != null) continue;
            if (node.val < 1 || node.val > n || copies[node.val] != null) throw new AssertionError("a wrong value or two copies of node " + node.val);
            copies[node.val] = node;
            order.addAll(node.neighbors);
        }
        for (int i = 1; i <= n; i++) {
            if (copies[i] == null) throw new AssertionError("node " + i + " is missing in the copy");
            same("copy", copies[i], adj[i - 1], copies);
            if (originals[i].val != i || originals[i].neighbors != lists.get(i - 1)) throw new AssertionError("an original node was changed");
            same("original", originals[i], adj[i - 1], originals);
            for (List<Node> list : lists) if (copies[i].neighbors == list) throw new AssertionError("the copy shares a list");
        }
        cases++;
    }

    static void same(String where, Node node, int[] expected, Node[] nodes) {
        if (node.neighbors.size() != expected.length) throw new AssertionError(where + ": node " + node.val + " has " + node.neighbors.size() + " neighbours instead of " + expected.length);
        for (int j = 0; j < expected.length; j++) {
            if (node.neighbors.get(j) != nodes[expected[j]]) throw new AssertionError(where + ": neighbour " + j + " of node " + node.val + " is wrong");
        }
    }

    static void refuse(int[][] adj) {
        try {
            validate(adj);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        check(new int[][] {{2, 4}, {1, 3}, {2, 4}, {1, 3}});           // example 1, also the dry run
        check(new int[][] {{}});
        check(new int[0][]);
        // Edge cases of sections 3 and 7
        check(new int[][] {{2}, {1}});
        check(new int[][] {{2, 3}, {3, 1}, {1, 2}});
        check(new int[][] {{2}, {1, 3}, {2}});
        check(new int[][] {{4, 2, 3}, {1}, {1}, {1}});

        refuse(new int[][] {{1}});
        refuse(new int[][] {{2, 2}, {1, 1}});
        refuse(new int[][] {{2}, {}});
        refuse(new int[][] {{}, {}});
        refuse(new int[101][0]);

        int n = 100;
        int[][] path = new int[n][], ring = new int[n][], star = new int[n][], complete = new int[n][n - 1];
        for (int i = 1; i <= n; i++) {
            path[i - 1] = i == 1 ? new int[] {2} : i == n ? new int[] {n - 1} : new int[] {i - 1, i + 1};
            ring[i - 1] = new int[] {i % n + 1, (i + n - 2) % n + 1};
            star[i - 1] = new int[] {1};
            for (int j = 0; j < n - 1; j++) complete[i - 1][j] = j + 1 < i ? j + 1 : j + 2;
        }
        star[0] = new int[n - 1];
        for (int j = 0; j < n - 1; j++) star[0][j] = n - j;
        check(path);
        check(ring);
        check(star);
        check(complete);

        Random rnd = new Random(29);
        for (int t = 0; t < 1_500; t++) {
            int size = 1 + rnd.nextInt(t < 1_000 ? 8 : 100);
            boolean[][] joined = new boolean[size + 1][size + 1];
            for (int i = 2; i <= size; i++) {
                int j = 1 + rnd.nextInt(i - 1);
                joined[i][j] = joined[j][i] = true;
            }
            for (int extra = rnd.nextInt(2 * size); extra > 0; extra--) {
                int a = 1 + rnd.nextInt(size), b = 1 + rnd.nextInt(size);
                if (a != b) joined[a][b] = joined[b][a] = true;
            }
            int[][] adj = new int[size][];
            for (int i = 1; i <= size; i++) {
                List<Integer> row = new ArrayList<>();
                for (int j = 1; j <= size; j++) if (joined[i][j]) row.add(rnd.nextInt(row.size() + 1), j);
                adj[i - 1] = row.stream().mapToInt(Integer::intValue).toArray();
            }
            check(adj);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
