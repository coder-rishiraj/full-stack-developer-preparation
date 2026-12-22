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
 * Tests for every "class Solution" on the Subtree of Another Tree page (run by `npm run problems:verify`).
 * The expected answer comes from an independent method: every node is written down as the way from the root to it
 * ("LLR") with its value. The subtree at a node is every entry that starts with that node's way. One of these
 * collections, with the start cut off, must equal the collection of subRoot. Both inputs must stay unchanged.
 *
 * Slow approaches: comparing at every node and the built-in text search need a few million steps on the worst
 * inputs of the allowed size (2000 and 1000 nodes), which is fast, so all approaches run every case. The independent
 * method is much slower and is used for small trees only. The large cases state their answer.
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
    static final int MAX_ROOT = 2_000;
    static final int MAX_SUB = 1_000;
    static final int MAX_VALUE = 10_000;
    static int cases = 0;

    public static void main(String[] args) {
        // Examples in section 1 and the dry run of every approach
        check("example 1", tree(3, 4, 5, 1, 2), tree(4, 1, 2), true);
        check("example 2", tree(3, 4, 5, 1, 2, null, null, null, null, 0), tree(4, 1, 2), false);
        check("dry run", tree(3, 4, 4, 1, 2, 1, 2, null, null, 0), tree(4, 1, 2), true);

        // Edge cases from sections 3 and 7
        check("the whole tree", tree(1, 2, 3), tree(1, 2, 3), true);
        check("one node each, equal", tree(1), tree(1), true);
        check("one node each, different", tree(1), tree(2), false);
        check("a leaf", tree(1, 2, 3), tree(3), true);
        check("the value of an inner node", tree(1, 2), tree(1), false);
        check("same value above the match", tree(1, 1), tree(1), true);
        check("subRoot is larger", tree(1), tree(1, 2), false);
        check("2 against 12", tree(12), tree(2), false);
        check("2 against 12, lower", tree(1, 12, 3), tree(2), false);
        check("1 against 12", tree(12), tree(1), false);
        check("2 against -2", tree(-2), tree(2), false);
        check("same values, mirrored", tree(3, 4, 5, 1, 2), tree(4, 2, 1), false);
        check("only a left against only a right child", tree(3, 4, null, 1), tree(4, null, 1), false);
        check("a gap in the match", tree(1, 5, 3, 2), tree(1, 2, 3), false);
        check("match at the very bottom", tree(5, 5, null, 5, null, 5, 7), tree(5, 5, 7), true);
        check("value limits", tree(MAX_VALUE, -MAX_VALUE), tree(-MAX_VALUE), true);
        TreeNode root = tree(3, 4, 5, 1, 2);
        check("subRoot is a node of root", root, root.left, true);

        // Constraint extremes: chains of 2000 and 1000 nodes in every shape
        for (char shape : new char[] {'L', 'R', 'Z'}) {
            // Equal values everywhere; the difference is the last node, so every comparison runs long.
            check("chain " + shape + ", last value differs", chain(shape, MAX_ROOT, i -> 1),
                    chain(shape, MAX_SUB, i -> i == MAX_SUB - 1 ? 2 : 1), false);
            check("chain " + shape + ", match at the bottom", chain(shape, MAX_ROOT, i -> 1),
                    chain(shape, MAX_SUB, i -> 1), true);
            check("chain " + shape + ", different values", chain(shape, MAX_ROOT, i -> i),
                    chain(shape, MAX_SUB, i -> i + 1_000), true);
        }
        check("left against right chain", chain('L', MAX_ROOT, i -> 1), chain('R', MAX_SUB, i -> 1), false);
        check("subRoot 1000 nodes, root 1 node", tree(1), chain('L', MAX_SUB, i -> 1), false);
        check("filled levels, equal values", complete(MAX_ROOT, i -> 1), complete(MAX_SUB, i -> 1), false);
        check("filled levels, match", complete(1_999, i -> 1), complete(511, i -> 1), true);

        // One object must be able to answer several questions
        Solution reused = new Solution();
        if (!reused.isSubtree(tree(1, 2, 3), tree(3)) || reused.isSubtree(tree(1, 2, 3), tree(4))
                || !reused.isSubtree(tree(1, 2, 3), tree(2)) || reused.isSubtree(tree(1, 2), tree(3))) {
            throw new AssertionError("a second call on the same object gives a wrong answer");
        }
        cases++;

        // Random trees with few different values; half of the patterns are copied out of the tree
        Random random = new Random(20261222L);
        int yes = 0;
        int no = 0;
        for (int t = 0; t < 4_000; t++) {
            int span = t % 3 == 0 ? 1 : t % 3 == 1 ? 2 : 25;
            TreeNode big = randomTree(random, 1 + random.nextInt(14), i -> random.nextInt(span) + 1);
            TreeNode small;
            if (t % 2 == 0) {
                List<TreeNode> nodes = nodesOf(big);
                small = copy(nodes.get(random.nextInt(nodes.size())));
                List<TreeNode> copied = nodesOf(small);
                TreeNode node = copied.get(random.nextInt(copied.size()));
                if (t % 4 == 0) {                 // cut something off or change one value
                    if (random.nextBoolean()) {
                        node.left = null;
                    } else {
                        node.val++;
                    }
                }
            } else {
                small = randomTree(random, 1 + random.nextInt(4), i -> random.nextInt(span) + 1);
            }
            boolean expected = bruteForce(big, small);
            if (expected) {
                yes++;
            } else {
                no++;
            }
            check("random " + t, big, small, expected);
        }
        if (yes < 500 || no < 500) {
            throw new IllegalStateException("random cases are one-sided: " + yes + " true, " + no + " false");
        }

        // The guard itself must reject invalid cases
        rejects("root empty", null, tree(1));
        rejects("subRoot empty", tree(1), null);
        rejects("2001 nodes in root", complete(MAX_ROOT + 1, i -> 0), tree(1));
        rejects("1001 nodes in subRoot", tree(1), complete(MAX_SUB + 1, i -> 0));
        rejects("value 10001", tree(MAX_VALUE + 1), tree(1));
        TreeNode child = new TreeNode(3);
        rejects("shared node", new TreeNode(2, child, child), tree(1));

        System.out.println("PASS " + cases + " cases");
    }

    static void check(String label, TreeNode root, TreeNode subRoot, boolean expected) {
        guard(label, root, subRoot);
        Snapshot beforeRoot = new Snapshot(root);
        Snapshot beforeSub = new Snapshot(subRoot);
        if (beforeRoot.nodes.size() <= 20 && bruteForce(root, subRoot) != expected) {
            throw new IllegalStateException(label + ": bad test case, wrong expected answer");
        }
        if (new Solution().isSubtree(root, subRoot) != expected) {
            throw new AssertionError(label + ": expected " + expected);
        }
        beforeRoot.assertUnchanged(label);
        beforeSub.assertUnchanged(label);
        cases++;
    }

    static boolean bruteForce(TreeNode root, TreeNode subRoot) {
        Map<String, Integer> all = paths(root);
        Map<String, Integer> wanted = paths(subRoot);
        for (String start : all.keySet()) {
            Map<String, Integer> below = new HashMap<>();
            for (Map.Entry<String, Integer> entry : all.entrySet()) {
                if (entry.getKey().startsWith(start)) {
                    below.put(entry.getKey().substring(start.length()), entry.getValue());
                }
            }
            if (below.equals(wanted)) {
                return true;
            }
        }
        return false;
    }

    static TreeNode copy(TreeNode node) {
        return node == null ? null : new TreeNode(node.val, copy(node.left), copy(node.right));
    }

    static void guard(String label, TreeNode root, TreeNode subRoot) {
        guard(label + ", root", root, MAX_ROOT);
        guard(label + ", subRoot", subRoot, MAX_SUB);
    }

    static void guard(String label, TreeNode root, int maxNodes) {
        List<TreeNode> nodes = nodesOf(root);
        if (nodes.isEmpty() || nodes.size() > maxNodes) {
            throw new IllegalStateException(label + ": bad test case, " + nodes.size() + " nodes");
        }
        for (TreeNode node : nodes) {
            if (Math.abs(node.val) > MAX_VALUE) {
                throw new IllegalStateException(label + ": bad test case, value " + node.val);
            }
        }
    }

    static void rejects(String label, TreeNode root, TreeNode subRoot) {
        try {
            guard(label, root, subRoot);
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
