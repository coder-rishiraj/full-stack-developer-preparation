import java.lang.reflect.Method;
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
 * Tests for every "class Solution" on the Diameter of Binary Tree page (run by `npm run problems:verify`).
 * The reference takes every pair of nodes and climbs from both to their meeting point. Every tree shape with
 * up to 8 nodes is tested, and the tree must be unchanged after the call.
 *
 * Slow approaches: at 10^4 nodes, a walk from every node visits 10^8 nodes, and measuring heights at every
 * node of a chain makes about 10^8 calls. Both finish, so every approach runs every case, but the walk from
 * every node is given only two trees of the largest size. It is recognised by its return type for `farthest`.
 * The chains with 10^4 nodes make the recursion 10^4 calls deep. The tests run in a thread with a 64 MB stack, so
 * that the result does not depend on the default stack size.
 */
class Tests {
    static final int MIN_NODES = 1, MAX_NODES = 10_000, MIN_VAL = -100, MAX_VAL = 100;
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

    static void check(TreeNode root, int expected) {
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
            int got = solution.diameterOfBinaryTree(root);
            if (got != expected) throw new AssertionError("got " + got + ", expected " + expected + " for " + values.length + " nodes " + (values.length > 40 ? "" : Arrays.toString(values)));
        }
        unchanged(nodes, values, links);
        cases++;
    }

    static int reference(TreeNode root) {
        List<TreeNode> nodes = nodesOf(root);
        int[] parent = parentsOf(nodes);
        int best = 0;
        for (int i = 0; i < parent.length; i++) {
            for (int j = 0; j < i; j++) {
                int edges = 0;
                for (int a = i, b = j; a != b; edges++) {       // a larger number is never higher up
                    if (a > b) a = parent[a];
                    else b = parent[b];
                }
                best = Math.max(best, edges);
            }
        }
        return best;
    }

    static boolean walksFromEveryNode() {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("farthest") && m.getReturnType() == int.class) return true;
        }
        return false;
    }

    /** Two chains of the given lengths below one node, which hangs at the end of a chain of `above` nodes. */
    static TreeNode bent(int left, int right, int above) {
        TreeNode node = new TreeNode(0, chain(left, 0, i -> 1), chain(right, 1, i -> 1));
        for (int i = 0; i < above; i++) node = new TreeNode(2, null, node);
        return node;
    }

    /** Runs everything in a thread with a large stack: a chain makes the recursion as deep as the tree has nodes. */
    public static void main(String[] args) throws InterruptedException {
        Throwable[] failure = {null};
        Thread thread = new Thread(null, Tests::all, "tests", 64L << 20);
        thread.setUncaughtExceptionHandler((t, e) -> failure[0] = e);
        thread.start();
        thread.join();
        if (failure[0] != null) throw new AssertionError(failure[0]);
        System.out.println("PASS " + cases + " cases");
    }

    static void all() {
        refuseInvalid();

        // Examples, dry run, edge cases and traces on the page
        check(tree(1, 2, 3, 4, 5), 3);
        check(tree(1, 2), 1);
        check(tree(1, 2, null, 3, 4, 5, null, null, 6), 4);
        check(tree(1), 0);
        check(tree(1, null, 2), 1);
        check(tree(1, 2, null, 3, null, 4), 3);
        check(tree(1, null, 2, null, 3, null, 4), 3);
        check(tree(1, 2, 3), 2);
        check(tree(7, 7, 7, 7, 7), 3);

        for (int n = 1; n <= 8; n++) for (TreeNode root : shapes(n)) check(root, reference(root));

        // The largest sizes
        check(chain(MAX_NODES, 0, i -> MIN_VAL), MAX_NODES - 1);
        check(complete(MAX_NODES, i -> MAX_VAL), 25);
        if (!walksFromEveryNode()) {
            check(chain(MAX_NODES, 1, i -> MAX_VAL), MAX_NODES - 1);
            check(chain(MAX_NODES, 2, i -> i % 101), MAX_NODES - 1);
            check(bent(4_000, 4_000, 1_999), 8_000);          // the longest path stays far from the root
            check(bent(1_000, 3_000, 5_999), 9_000 - 1);      // the longest path starts at the root
        }

        Random random = new Random(192);
        for (int t = 0; t < 3_000; t++) {
            TreeNode root = random(random, 1 + random.nextInt(40), 1 + random.nextInt(40), i -> random.nextInt(201) - 100);
            check(root, reference(root));
        }
    }
}
