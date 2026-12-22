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
 * Tests for every "class Solution" on the Same Tree page (run by `npm run problems:verify`).
 * The expected answer comes from an independent method: every node is written down as the way from the root to it
 * ("LLR") with its value, and the two collections are compared. Both inputs must stay unchanged, and swapping the
 * two arguments must give the same answer. No approach is slow (at most 100 nodes), so all run every case.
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
    static final int MAX_VALUE = 10_000;
    static int cases = 0;

    public static void main(String[] args) {
        // Examples in section 1 and the dry run of every approach
        check("example 1", tree(1, 2, 3), tree(1, 2, 3), true);
        check("example 2", tree(1, 2), tree(1, null, 2), false);
        check("example 3", tree(1, 2, 1), tree(1, 1, 2), false);
        check("dry run", tree(5, 3, 8, 1), tree(5, 3, 8, null, 1), false);

        // Edge cases from sections 3 and 7
        check("both empty", null, null, true);
        check("one empty", null, tree(0), false);
        check("one node, equal", tree(7), tree(7), true);
        check("one node, different", tree(7), tree(-7), false);
        check("digits glued together", tree(1, 23), tree(12, 3), false);
        check("one tree goes on", tree(1, 2, 3), tree(1, 2, 3, 4), false);
        check("last node differs", tree(1, 2, 3, 4, 5, 6, 7), tree(1, 2, 3, 4, 5, 6, 8), false);
        check("equal values, other shape", tree(1, 1, 1, 1), tree(1, 1, 1, null, null, 1), false);
        check("value limits", tree(-10_000, 10_000), tree(-10_000, 10_000), true);
        TreeNode shared = tree(1, 2, 3);
        check("the same object twice", shared, shared, true);

        // Constraint extremes: 100 nodes in every shape, equal and with a difference at the very end
        for (char shape : new char[] {'L', 'R', 'Z'}) {
            check("chain " + shape, chain(shape, MAX_NODES, i -> i), chain(shape, MAX_NODES, i -> i), true);
            check("chain " + shape + ", last value differs", chain(shape, MAX_NODES, i -> 1),
                    chain(shape, MAX_NODES, i -> i == MAX_NODES - 1 ? 2 : 1), false);
            check("chain " + shape + ", one node shorter", chain(shape, MAX_NODES, i -> 1),
                    chain(shape, MAX_NODES - 1, i -> 1), false);
        }
        check("left against right chain", chain('L', MAX_NODES, i -> 1), chain('R', MAX_NODES, i -> 1), false);
        check("100 nodes, filled levels", complete(MAX_NODES, i -> i), complete(MAX_NODES, i -> i), true);

        // Random trees: a copy, a copy with one change, and two independent small trees
        Random random = new Random(20261222L);
        for (int t = 0; t < 2_000; t++) {
            int span = t % 2 == 0 ? 1 : 150;
            TreeNode p = randomTree(random, random.nextInt(t % 10 == 0 ? MAX_NODES : 12), i -> random.nextInt(span) + 1);
            check("copy " + t, p, copy(p), true);
            TreeNode changed = copy(p);
            List<TreeNode> nodes = nodesOf(changed);
            if (!nodes.isEmpty()) {
                TreeNode node = nodes.get(random.nextInt(nodes.size()));
                if (random.nextBoolean()) {
                    node.val++;
                } else {
                    TreeNode oldLeft = node.left;
                    node.left = node.right;
                    node.right = oldLeft;
                }
                check("changed copy " + t, p, changed);
            }
            check("two trees " + t, randomTree(random, random.nextInt(5), i -> 1 + random.nextInt(2)),
                    randomTree(random, random.nextInt(5), i -> 1 + random.nextInt(2)));
        }

        // The guard itself must reject invalid cases
        rejects("101 nodes", complete(MAX_NODES + 1, i -> 0));
        rejects("value 10001", tree(MAX_VALUE + 1));
        rejects("value -10001", tree(1, -MAX_VALUE - 1));
        TreeNode child = new TreeNode(3);
        rejects("shared node", new TreeNode(2, child, child));

        System.out.println("PASS " + cases + " cases");
    }

    static void check(String label, TreeNode p, TreeNode q, boolean expected) {
        if (paths(p).equals(paths(q)) != expected) {
            throw new IllegalStateException(label + ": bad test case, wrong expected answer");
        }
        check(label, p, q);
    }

    static void check(String label, TreeNode p, TreeNode q) {
        guard(label, p);
        guard(label, q);
        boolean expected = paths(p).equals(paths(q));
        Snapshot beforeP = new Snapshot(p);
        Snapshot beforeQ = new Snapshot(q);
        if (new Solution().isSameTree(p, q) != expected) {
            throw new AssertionError(label + ": expected " + expected);
        }
        if (new Solution().isSameTree(q, p) != expected) {
            throw new AssertionError(label + ", arguments swapped: expected " + expected);
        }
        beforeP.assertUnchanged(label);
        beforeQ.assertUnchanged(label);
        cases++;
    }

    static TreeNode copy(TreeNode node) {
        return node == null ? null : new TreeNode(node.val, copy(node.left), copy(node.right));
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
