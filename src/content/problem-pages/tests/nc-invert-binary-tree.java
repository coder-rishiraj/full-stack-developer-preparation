import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.IntUnaryOperator;

/**
 * Tests for every "class Solution" on the Invert Binary Tree page (run by `npm run problems:verify`).
 * The expected tree comes from an independent description: every node is written down as the way from the root
 * to it ("LLR"). In the mirror image each L becomes R and each R becomes L. So shape and values are both checked.
 *
 * A solution may swap the links in place or build a new tree, but not mix the two. In place: the result must hold
 * exactly the original node objects with their original values. New tree: no node may be shared with the input, and
 * the input must be unchanged. No approach is slow (at most 100 nodes), so all of them run every case.
 */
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

class Tests {
    static final int MAX_NODES = 100;
    static final int MAX_VALUE = 100;
    static int cases = 0;

    public static void main(String[] args) {
        // Examples in section 1. The second one is also the dry run of every approach.
        check("example 1", tree(4, 2, 7, 1, 3, 6, 9), tree(4, 7, 2, 9, 6, 3, 1));
        check("example 2", tree(5, 2, 8, 1, null, 6, 9), tree(5, 8, 2, 9, 6, null, 1));
        check("official example 2", tree(2, 1, 3), tree(2, 3, 1));

        // Edge cases from sections 3 and 7
        check("empty tree", null, null);
        check("one node", tree(1), tree(1));
        check("only a left child", tree(1, 2), tree(1, null, 2));
        check("only a right child", tree(1, null, 2), tree(1, 2));
        check("own mirror image", tree(1, 2, 2, 3, null, null, 3), tree(1, 2, 2, 3, null, null, 3));
        check("equal values, uneven shape", tree(1, 1, 1, 1), tree(1, 1, 1, null, null, null, 1));
        check("value limits", tree(-100, 100, -100, null, 100), tree(-100, -100, 100, null, null, 100));

        // Constraint extremes: 100 nodes as deep and as flat as possible
        check("left chain", chain('L', MAX_NODES, i -> i), chain('R', MAX_NODES, i -> i));
        check("right chain", chain('R', MAX_NODES, i -> i), chain('L', MAX_NODES, i -> i));
        check("zigzag chain", chain('Z', MAX_NODES, i -> i));
        check("100 nodes, filled levels", complete(MAX_NODES, i -> i - 50));

        // Random trees; few different values, so that equal values are common
        Random random = new Random(20261222L);
        for (int t = 0; t < 3_000; t++) {
            int span = t % 2 == 0 ? 2 : MAX_VALUE;
            check("random " + t, randomTree(random, random.nextInt(t % 10 == 0 ? MAX_NODES + 1 : 12),
                    i -> random.nextInt(2 * span + 1) - span));
        }

        // The guard itself must reject invalid cases
        rejects("101 nodes", complete(MAX_NODES + 1, i -> 0));
        rejects("value 101", tree(101));
        rejects("value -101", tree(1, -101));
        TreeNode shared = new TreeNode(3);
        rejects("shared node", new TreeNode(2, shared, shared));

        System.out.println("PASS " + cases + " cases");
    }

    static void check(String label, TreeNode root, TreeNode expected) {
        if (!mirrored(paths(root)).equals(paths(expected))) {
            throw new IllegalStateException(label + ": bad test case, wrong expected tree");
        }
        check(label, root);
    }

    static void check(String label, TreeNode root) {
        guard(label, root);
        Map<String, Integer> expected = mirrored(paths(root));
        Snapshot before = new Snapshot(root);
        TreeNode result = new Solution().invertTree(root);
        List<TreeNode> after;
        try {
            after = nodesOf(result);
        } catch (IllegalStateException e) {
            throw new AssertionError(label + ": the result is " + e.getMessage());
        }
        Map<String, Integer> actual = paths(result);
        if (!actual.equals(expected)) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual);
        }
        if (result != null && result == root) {
            Set<TreeNode> originals = Collections.newSetFromMap(new IdentityHashMap<>());
            originals.addAll(before.nodes);
            for (int i = 0; i < before.nodes.size(); i++) {
                if (before.nodes.get(i).val != (Integer) before.fields.get(i)[0]) {
                    throw new AssertionError(label + ": the value of a node was changed instead of its links");
                }
            }
            if (!originals.containsAll(after)) {
                throw new AssertionError(label + ": the result mixes old and new nodes");
            }
        } else {
            before.assertUnchanged(label);
            Set<TreeNode> originals = Collections.newSetFromMap(new IdentityHashMap<>());
            originals.addAll(before.nodes);
            for (TreeNode node : after) {
                if (originals.contains(node)) {
                    throw new AssertionError(label + ": the new tree shares a node with the input");
                }
            }
        }
        cases++;
    }

    static Map<String, Integer> mirrored(Map<String, Integer> paths) {
        Map<String, Integer> result = new HashMap<>();
        for (Map.Entry<String, Integer> entry : paths.entrySet()) {
            result.put(entry.getKey().replace('L', 'x').replace('R', 'L').replace('x', 'R'), entry.getValue());
        }
        return result;
    }

    static void guard(String label, TreeNode root) {
        List<TreeNode> nodes = nodesOf(root);
        if (nodes.size() > MAX_NODES) {
            throw new IllegalStateException(label + ": bad test case, " + nodes.size() + " nodes");
        }
        for (TreeNode node : nodes) {
            if (Math.abs(node.val) > MAX_VALUE) {
                throw new IllegalStateException(label + ": bad test case, value " + node.val);
            }
        }
    }

    static void rejects(String label, TreeNode root) {
        try {
            guard(label, root);
        } catch (IllegalStateException e) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid case: " + label);
    }

    /** Builds a tree from LeetCode's level order, for example tree(1, null, 2, 3). */
    static TreeNode tree(Integer... values) {
        if (values.length == 0) {
            return null;
        }
        TreeNode root = new TreeNode(values[0]);
        Deque<TreeNode> parents = new ArrayDeque<>();
        parents.add(root);
        for (int i = 1; i < values.length; i += 2) {
            TreeNode parent = parents.remove();
            if (values[i] != null) {
                parent.left = new TreeNode(values[i]);
                parents.add(parent.left);
            }
            if (i + 1 < values.length && values[i + 1] != null) {
                parent.right = new TreeNode(values[i + 1]);
                parents.add(parent.right);
            }
        }
        return root;
    }

    /** A chain of n nodes. Shape 'L': only left children, 'R': only right children, 'Z': alternating. */
    static TreeNode chain(char shape, int n, IntUnaryOperator valueAt) {
        TreeNode below = null;
        for (int i = n - 1; i >= 0; i--) {
            boolean left = shape == 'L' || shape == 'Z' && i % 2 == 0;
            below = new TreeNode(valueAt.applyAsInt(i), left ? below : null, left ? null : below);
        }
        return below;
    }

    /** A tree of n nodes whose levels are filled from the left; valueAt gets the level-order index. */
    static TreeNode complete(int n, IntUnaryOperator valueAt) {
        TreeNode[] nodes = new TreeNode[n];
        for (int i = n - 1; i >= 0; i--) {
            nodes[i] = new TreeNode(valueAt.applyAsInt(i),
                    2 * i + 1 < n ? nodes[2 * i + 1] : null, 2 * i + 2 < n ? nodes[2 * i + 2] : null);
        }
        return n == 0 ? null : nodes[0];
    }

    /** A random tree of n nodes: every new node goes to a random free place. */
    static TreeNode randomTree(Random random, int n, IntUnaryOperator valueAt) {
        if (n == 0) {
            return null;
        }
        List<TreeNode> nodes = new ArrayList<>();
        nodes.add(new TreeNode(valueAt.applyAsInt(0)));
        while (nodes.size() < n) {
            TreeNode parent = nodes.get(random.nextInt(nodes.size()));
            boolean left = random.nextBoolean();
            if ((left ? parent.left : parent.right) != null) {
                continue;
            }
            TreeNode node = new TreeNode(valueAt.applyAsInt(nodes.size()));
            if (left) {
                parent.left = node;
            } else {
                parent.right = node;
            }
            nodes.add(node);
        }
        return nodes.get(0);
    }

    /** All nodes, without recursion. Throws if a node can be reached twice (then it is not a tree). */
    static List<TreeNode> nodesOf(TreeNode root) {
        List<TreeNode> nodes = new ArrayList<>();
        Set<TreeNode> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        if (root != null) {
            nodes.add(root);
            seen.add(root);
        }
        for (int i = 0; i < nodes.size(); i++) {
            for (TreeNode child : new TreeNode[] {nodes.get(i).left, nodes.get(i).right}) {
                if (child != null) {
                    if (!seen.add(child)) {
                        throw new IllegalStateException("not a tree: node " + child.val + " is reached twice");
                    }
                    nodes.add(child);
                }
            }
        }
        return nodes;
    }

    /** Every node as path -> value, where the path is the way down from the root, such as "LR". */
    static Map<String, Integer> paths(TreeNode root) {
        Map<String, Integer> result = new HashMap<>();
        Deque<TreeNode> nodes = new ArrayDeque<>();
        Deque<String> ways = new ArrayDeque<>();
        if (root != null) {
            nodes.push(root);
            ways.push("");
        }
        while (!nodes.isEmpty()) {
            TreeNode node = nodes.pop();
            String way = ways.pop();
            result.put(way, node.val);
            if (node.left != null) {
                nodes.push(node.left);
                ways.push(way + "L");
            }
            if (node.right != null) {
                nodes.push(node.right);
                ways.push(way + "R");
            }
        }
        return result;
    }

    /** The links and values of a tree, so that a later change can be noticed. */
    static class Snapshot {
        final List<TreeNode> nodes;
        final List<Object[]> fields = new ArrayList<>();

        Snapshot(TreeNode root) {
            nodes = nodesOf(root);
            for (TreeNode node : nodes) {
                fields.add(new Object[] {node.val, node.left, node.right});
            }
        }

        void assertUnchanged(String label) {
            for (int i = 0; i < nodes.size(); i++) {
                TreeNode node = nodes.get(i);
                Object[] old = fields.get(i);
                if (node.val != (Integer) old[0] || node.left != old[1] || node.right != old[2]) {
                    throw new AssertionError(label + ": the solution changed the input tree");
                }
            }
        }
    }
}
