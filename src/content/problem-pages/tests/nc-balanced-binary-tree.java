import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.IntUnaryOperator;

/** LeetCode's tree node. */
class TreeNode {
    int val;
    TreeNode left;
    TreeNode right;

    TreeNode() {}

    TreeNode(int val) {
        this.val = val;
    }

    TreeNode(int val, TreeNode left, TreeNode right) {
        this.val = val;
        this.left = left;
        this.right = right;
    }
}

/**
 * Tests for every "class Solution" on the Balanced Binary Tree page (run by `npm run problems:verify`).
 * The reference measures the two sides of each node by counting levels, node by node, without recursion. Every tree shape
 * with up to 8 nodes is tested, and the tree must be unchanged after the call.
 *
 * Slow approach: measuring the height at every node is slowest on a "staircase", where every node on a long
 * path passes the test. With about 5000 nodes that is about 330,000 calls, so every approach runs every case.
 * The chains with 5000 nodes make the recursion 5000 calls deep, on the normal stack of the main thread.
 */
class Tests {
    static final int MIN_NODES = 0, MAX_NODES = 5_000, MIN_VAL = -10000, MAX_VAL = 10000;
    static int cases = 0;

    /** A tree from LeetCode's level order; null marks a missing child. */
    static TreeNode tree(Integer... v) {
        if (v.length == 0 || v[0] == null) return null;
        TreeNode root = new TreeNode(v[0]);
        ArrayDeque<TreeNode> parents = new ArrayDeque<>();
        parents.add(root);
        for (int i = 1; i < v.length; ) {
            TreeNode parent = parents.remove();
            if (v[i] != null) parents.add(parent.left = new TreeNode(v[i]));
            i++;
            if (i < v.length && v[i] != null) parents.add(parent.right = new TreeNode(v[i]));
            i++;
        }
        return root;
    }

    /** The nodes level by level. Refuses a node that is reached twice, so shared nodes and cycles are caught. */
    static List<TreeNode> nodesOf(TreeNode root) {
        List<TreeNode> nodes = new ArrayList<>();
        Set<TreeNode> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        if (root != null) nodes.add(root);
        for (int i = 0; i < nodes.size(); i++) {
            TreeNode node = nodes.get(i);
            if (!seen.add(node)) throw new IllegalStateException("bad test case: a node has two parents");
            if (node.left != null) nodes.add(node.left);
            if (node.right != null) nodes.add(node.right);
        }
        return nodes;
    }

    /** parent[i] is the position of node i's parent in the level order, -1 for the root. */
    static int[] parentsOf(List<TreeNode> nodes) {
        int[] parent = new int[nodes.size()];
        if (parent.length > 0) parent[0] = -1;
        int next = 1;
        for (int i = 0; i < parent.length; i++) {
            if (nodes.get(i).left != null) parent[next++] = i;
            if (nodes.get(i).right != null) parent[next++] = i;
        }
        return parent;
    }

    /** One child per node. kind 0: all left, 1: all right, 2: left and right in turn. */
    static TreeNode chain(int n, int kind, IntUnaryOperator val) {
        TreeNode root = new TreeNode(val.applyAsInt(0)), last = root;
        for (int i = 1; i < n; i++) {
            TreeNode node = new TreeNode(val.applyAsInt(i));
            if (kind == 0 || kind == 2 && i % 2 == 1) last.left = node;
            else last.right = node;
            last = node;
        }
        return root;
    }

    /** All levels full, the last one filled from the left. */
    static TreeNode complete(int n, IntUnaryOperator val) {
        TreeNode[] nodes = new TreeNode[n];
        for (int i = 0; i < n; i++) {
            nodes[i] = new TreeNode(val.applyAsInt(i));
            if (i > 0 && i % 2 == 1) nodes[(i - 1) / 2].left = nodes[i];
            if (i > 0 && i % 2 == 0) nodes[(i - 1) / 2].right = nodes[i];
        }
        return nodes[0];
    }

    /** Every node goes to a free place below one of the last `reach` nodes: a small reach gives a tall tree. */
    static TreeNode random(Random random, int n, int reach, IntUnaryOperator val) {
        List<TreeNode> nodes = new ArrayList<>();
        nodes.add(new TreeNode(val.applyAsInt(0)));
        while (nodes.size() < n) {
            TreeNode parent = nodes.get(nodes.size() - 1 - random.nextInt(Math.min(reach, nodes.size())));
            TreeNode node = new TreeNode(val.applyAsInt(nodes.size()));
            if (random.nextBoolean()) {
                if (parent.left != null) continue;
                parent.left = node;
            } else {
                if (parent.right != null) continue;
                parent.right = node;
            }
            nodes.add(node);
        }
        return nodes.get(0);
    }

    /** All trees with n nodes, one per shape, with fresh nodes. */
    static List<TreeNode> shapes(int n) {
        List<TreeNode> result = new ArrayList<>();
        if (n == 0) {
            result.add(null);
            return result;
        }
        for (int left = 0; left < n; left++) {
            for (TreeNode l : shapes(left)) {
                for (TreeNode r : shapes(n - 1 - left)) result.add(new TreeNode(1, copy(l), copy(r)));
            }
        }
        return result;
    }

    static TreeNode copy(TreeNode node) {
        return node == null ? null : new TreeNode(node.val, copy(node.left), copy(node.right));
    }

    /** The guard: refuses a case outside the constraints. */
    static List<TreeNode> valid(TreeNode root) {
        List<TreeNode> nodes = nodesOf(root);
        if (nodes.size() < MIN_NODES || nodes.size() > MAX_NODES) throw new IllegalStateException("bad test case: " + nodes.size() + " nodes");
        for (TreeNode node : nodes) {
            if (node.val < MIN_VAL || node.val > MAX_VAL) throw new IllegalStateException("bad test case: value " + node.val);
        }
        return nodes;
    }

    static void refuse(TreeNode root) {
        try {
            valid(root);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid tree was accepted");
    }

    static void refuseInvalid() {
        TreeNode shared = new TreeNode(1);
        refuse(new TreeNode(1, shared, shared));
        TreeNode loop = new TreeNode(1);
        loop.left = loop;
        refuse(loop);
        refuse(new TreeNode(MIN_VAL - 1));
        refuse(new TreeNode(MAX_VAL + 1));
        refuse(chain(MAX_NODES + 1, 0, i -> 1));
        if (MIN_NODES > 0) refuse(null);
    }

    static void unchanged(List<TreeNode> nodes, int[] values, TreeNode[] links) {
        for (int i = 0; i < nodes.size(); i++) {
            TreeNode node = nodes.get(i);
            if (node.val != values[i] || node.left != links[2 * i] || node.right != links[2 * i + 1]) throw new AssertionError("the tree was changed");
        }
    }

    static void check(TreeNode root, boolean expected) {
        List<TreeNode> nodes = valid(root);
        int[] values = new int[nodes.size()];
        TreeNode[] links = new TreeNode[2 * values.length];
        for (int i = 0; i < values.length; i++) {
            values[i] = nodes.get(i).val;
            links[2 * i] = nodes.get(i).left;
            links[2 * i + 1] = nodes.get(i).right;
        }
        Solution solution = new Solution();
        for (int round = 0; round < (values.length > 100 ? 1 : 2); round++) {     // twice: no state may survive a call
            boolean got = solution.isBalanced(root);
            if (got != expected) throw new AssertionError("got " + got + ", expected " + expected + " for " + values.length + " nodes " + (values.length > 40 ? "" : Arrays.toString(values)));
        }
        unchanged(nodes, values, links);
        cases++;
    }

    /** Levels in the subtree of node. */
    static int levels(TreeNode node) {
        int levels = 0;
        List<TreeNode> level = new ArrayList<>();
        if (node != null) level.add(node);
        while (!level.isEmpty()) {
            levels++;
            List<TreeNode> next = new ArrayList<>();
            for (TreeNode t : level) {
                if (t.left != null) next.add(t.left);
                if (t.right != null) next.add(t.right);
            }
            level = next;
        }
        return levels;
    }

    static boolean reference(TreeNode root) {
        for (TreeNode node : nodesOf(root)) if (Math.abs(levels(node.left) - levels(node.right)) > 1) return false;
        return true;
    }

    /** The balanced tree with the fewest nodes for this height: the sides differ by one at every inner node. */
    static TreeNode sparse(int height) {
        return height <= 0 ? null : new TreeNode(0, sparse(height - 1), sparse(height - 2));
    }

    /** A path to the left; the right child of each node starts a chain that is one shorter than the path below. */
    static TreeNode staircase(int height) {
        TreeNode below = null;
        for (int h = 1; h <= height; h++) below = new TreeNode(0, below, h < 3 ? null : chain(h - 2, 1, i -> 0));
        return below;
    }

    public static void main(String[] args) {
        refuseInvalid();

        // Examples, dry run, edge cases and traces on the page
        check(tree(3, 9, 20, null, null, 15, 7), true);
        check(tree(1, 2, 2, 3, 3, null, null, 4, 4), false);
        check(tree(), true);
        check(tree(1, 2, 3, 4, null, null, 5, 6, null, null, 7), false);
        check(tree(1), true);
        check(tree(1, 2), true);
        check(tree(1, null, 2), true);
        check(tree(1, 2, null, 3), false);
        check(tree(1, null, 2, 3), false);
        check(tree(5, 5, 5), true);
        check(tree(1, 2, 3, 4, 5, 6, null, 7), true);
        check(tree(1, 2, 2, 3, null, null, 3, 4, null, null, 4), false);

        check(tree(1, null, 2, null, 3), false);
        check(tree(1, 2, null, 3, null, 4), false);
        check(sparse(5), true);

        // Every shape with up to 8 nodes
        int balanced = 0;
        for (int n = 0; n <= 8; n++) {
            for (TreeNode root : shapes(n)) {
                boolean expected = reference(root);
                check(root, expected);
                if (expected) balanced++;
            }
        }
        if (balanced != 1 + 1 + 2 + 1 + 4 + 6 + 4 + 17 + 32) throw new IllegalStateException("balanced shapes: " + balanced);

        // The largest sizes: chains, a complete tree, the sparsest balanced tree, the staircase, limits of the values
        for (int kind = 0; kind < 3; kind++) check(chain(MAX_NODES, kind, i -> i % 2 == 0 ? MIN_VAL : MAX_VAL), false);
        check(complete(MAX_NODES, i -> i % 2 == 0 ? MIN_VAL : MAX_VAL), true);
        check(complete(4095, i -> 0), true);
        check(sparse(17), true);
        check(staircase(100), false);

        Random random = new Random(188);
        for (int t = 0; t < 3_000; t++) {
            TreeNode root = random(random, 1 + random.nextInt(40), 1 + random.nextInt(40), i -> random.nextInt(20_001) - 10_000);
            check(root, reference(root));
        }
        // A balanced tree with one leaf too many or not: the wrong node is deep down
        for (int t = 0; t < 300; t++) {
            TreeNode root = complete(1 + random.nextInt(300), i -> i % 7);
            List<TreeNode> nodes = nodesOf(root);
            for (int extra = random.nextInt(3); extra > 0; extra--) {
                TreeNode node = nodes.get(random.nextInt(nodes.size()));
                if (node.left == null) node.left = new TreeNode(1);
                else if (node.right == null) node.right = new TreeNode(1);
            }
            check(root, reference(root));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
