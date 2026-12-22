import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.IntUnaryOperator;

/**
 * Tests for every "class Solution" on the Maximum Depth of Binary Tree page (run by `npm run problems:verify`).
 * The expected depth comes from an independent method that uses no recursion and no levels: remember the parent of
 * every node, then climb from each node to the root and count the steps. The input must stay unchanged.
 *
 * No approach is slow: all of them are O(n) and run every case, including chains of 10^4 nodes in three shapes.
 * The climbing itself is O(n * h), 5 * 10^7 steps on such a chain, so the chains state their depth instead.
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
    static final int MAX_NODES = 10_000;
    static final int MAX_VALUE = 100;
    static int cases = 0;

    public static void main(String[] args) {
        // Examples in section 1, and the dry run of every approach
        check("example 1", tree(3, 9, 20, null, null, 15, 7), 3);
        check("example 2", tree(1, null, 2), 2);
        check("dry run", tree(5, 3, 8, 1, 4, null, 9, null, null, 2), 4);

        // Edge cases from sections 3 and 7
        check("empty tree", null, 0);
        check("one node", tree(0), 1);
        check("only a left child", tree(1, 2), 2);
        check("deepest node on the left", tree(1, 2, 3, 4, null, null, null, 5), 4);
        check("deepest node on the right", tree(1, 2, 3, null, null, null, 4, null, 5), 4);
        check("full tree", tree(1, 2, 3, 4, 5, 6, 7), 3);
        check("value limits", tree(-100, 100, -100), 2);

        // Constraint extremes: 10^4 nodes, as deep as possible in three shapes, and as flat as possible
        check("left chain", chain('L', MAX_NODES, i -> i % 101), MAX_NODES);
        check("right chain", chain('R', MAX_NODES, i -> i % 101), MAX_NODES);
        check("zigzag chain", chain('Z', MAX_NODES, i -> -(i % 101)), MAX_NODES);
        check("10^4 nodes, filled levels", complete(MAX_NODES, i -> 7), 14);
        check("8191 nodes, full tree", complete(8_191, i -> 7), 13);
        check("8192 nodes, one more level", complete(8_192, i -> 7), 14);

        // One object must be able to answer several questions
        Solution reused = new Solution();
        if (reused.maxDepth(chain('L', 50, i -> 1)) != 50 || reused.maxDepth(tree(1, 2)) != 2
                || reused.maxDepth(null) != 0) {
            throw new AssertionError("a second call on the same object gives a wrong answer");
        }
        cases++;

        // Random trees
        Random random = new Random(20261222L);
        for (int t = 0; t < 2_000; t++) {
            TreeNode root = randomTree(random, random.nextInt(t % 10 == 0 ? 300 : 15), i -> random.nextInt(201) - 100);
            check("random " + t, root, depthByClimbing(root));
        }

        // The guard itself must reject invalid cases
        rejects("too many nodes", complete(MAX_NODES + 1, i -> 0));
        rejects("value 101", tree(101));
        rejects("value -101", tree(1, null, -101));
        TreeNode loop = new TreeNode(1);
        loop.left = loop;
        rejects("a loop", loop);

        System.out.println("PASS " + cases + " cases");
    }

    static void check(String label, TreeNode root, int expected) {
        guard(label, root);
        Snapshot before = new Snapshot(root);
        if (before.nodes.size() <= 300 && depthByClimbing(root) != expected) {
            throw new IllegalStateException(label + ": bad test case, wrong expected depth");
        }
        int actual = new Solution().maxDepth(root);
        if (actual != expected) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual);
        }
        before.assertUnchanged(label);
        cases++;
    }

    static int depthByClimbing(TreeNode root) {
        List<TreeNode> nodes = nodesOf(root);
        Map<TreeNode, TreeNode> parent = new IdentityHashMap<>();
        for (TreeNode node : nodes) {
            if (node.left != null) {
                parent.put(node.left, node);
            }
            if (node.right != null) {
                parent.put(node.right, node);
            }
        }
        int best = 0;
        for (TreeNode node : nodes) {
            int steps = 0;
            for (TreeNode at = node; at != null; at = parent.get(at)) {
                steps++;
            }
            best = Math.max(best, steps);
        }
        return best;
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
