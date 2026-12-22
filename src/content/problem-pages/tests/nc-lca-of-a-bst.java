import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

/**
 * Tests for every "class Solution" on the LCA of a BST page (run by `npm run problems:verify`).
 * The expected node comes from parent links: collect all ancestors of p, then climb from q until
 * one of them is met. The answer must be that very node, not a copy with the same value, and the
 * tree must stay unchanged. No approach is too slow for n = 100,000, but the recursive ones need
 * one call per level: a chain of 100,000 nodes overflows a default stack (the page says so).
 * Therefore all tests run in a thread that asks for a 1 GB stack.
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
    static final int LIMIT = 1_000_000_000;
    static int cases = 0;

    /** A tree from LeetCode's level order, for example tree(1, null, 2, 3). */
    static TreeNode tree(Integer... values) {
        if (values.length == 0) return null;
        TreeNode root = new TreeNode(values[0]);
        Deque<TreeNode> parents = new ArrayDeque<>();
        parents.add(root);
        for (int i = 1; i < values.length; i += 2) {
            TreeNode parent = parents.remove();
            if (values[i] != null) parents.add(parent.left = new TreeNode(values[i]));
            if (i + 1 < values.length && values[i + 1] != null) parents.add(parent.right = new TreeNode(values[i + 1]));
        }
        return root;
    }

    /** The values from left to right, without recursion, so that a chain of any length works. */
    static List<Integer> inorder(TreeNode root) {
        List<Integer> values = new ArrayList<>();
        Deque<TreeNode> open = new ArrayDeque<>();
        TreeNode node = root;
        while (node != null || !open.isEmpty()) {
            if (values.size() > 200_000) throw new AssertionError("the tree never ends: its links form a cycle");
            if (node != null) {
                open.push(node);
                node = node.left;
            } else {
                node = open.pop();
                values.add(node.val);
                node = node.right;
            }
        }
        return values;
    }

    /** Strictly increasing from left to right: exactly the valid search trees. */
    static boolean increasing(List<Integer> values) {
        for (int i = 1; i < values.size(); i++) if (values.get(i - 1) >= values.get(i)) return false;
        return true;
    }

    /** The sorted values as a tree. shape 0: left chain, 1: right chain, 2: zigzag, 3: balanced, other: random. */
    static TreeNode shaped(int[] sorted, int shape, Random random) {
        int n = sorted.length;
        TreeNode root = null;
        if (shape == 0) for (int v : sorted) root = new TreeNode(v, root, null);
        else if (shape == 1) for (int i = n - 1; i >= 0; i--) root = new TreeNode(sorted[i], null, root);
        else if (shape == 2) {
            // From the top: smallest, largest, second smallest, second largest, …
            for (int i = n - 1; i >= 0; i--) {
                boolean low = i % 2 == 0;
                int v = low ? sorted[i / 2] : sorted[n - 1 - i / 2];
                root = low ? new TreeNode(v, null, root) : new TreeNode(v, root, null);
            }
        } else root = split(sorted, 0, n, shape == 3 ? null : random);
        return root;
    }

    static TreeNode split(int[] sorted, int from, int to, Random random) {
        if (from == to) return null;
        int top = random == null ? (from + to) >>> 1 : from + random.nextInt(to - from);
        return new TreeNode(sorted[top], split(sorted, from, top, random), split(sorted, top + 1, to, random));
    }

    /** n different values between low and high, ascending. */
    static int[] values(int n, int low, int high, Random random) {
        TreeSet<Integer> set = new TreeSet<>();
        while (set.size() < n) set.add((int) (low + (long) (random.nextDouble() * ((long) high - low + 1))));
        int[] sorted = new int[n];
        int i = 0;
        for (int v : set) sorted[i++] = v;
        return sorted;
    }

    static TreeNode find(TreeNode root, int value) {
        TreeNode node = root;
        while (node != null && node.val != value) node = value < node.val ? node.left : node.right;
        if (node == null) throw new IllegalStateException(value + " is not in the tree");
        return node;
    }

    static Map<TreeNode, TreeNode> parents(TreeNode root) {
        Map<TreeNode, TreeNode> parent = new IdentityHashMap<>();
        Deque<TreeNode> open = new ArrayDeque<>();
        open.push(root);
        while (!open.isEmpty()) {
            TreeNode node = open.pop();
            for (TreeNode child : new TreeNode[] {node.left, node.right}) {
                if (child != null) {
                    parent.put(child, node);
                    open.push(child);
                }
            }
        }
        return parent;
    }

    static TreeNode expected(TreeNode root, TreeNode p, TreeNode q) {
        Map<TreeNode, TreeNode> parent = parents(root);
        Map<TreeNode, Boolean> above = new IdentityHashMap<>();
        for (TreeNode node = p; node != null; node = parent.get(node)) above.put(node, true);
        TreeNode node = q;
        while (!above.containsKey(node)) node = parent.get(node);
        return node;
    }

    static void check(TreeNode root, int pValue, int qValue) {
        List<Integer> before = inorder(root);
        int n = before.size();
        if (n < 2 || n > 100_000 || pValue == qValue) throw new IllegalStateException("bad size, or p equals q");
        if (!increasing(before) || before.get(0) < -LIMIT || before.get(n - 1) > LIMIT) throw new IllegalStateException("not a legal search tree");
        TreeNode p = find(root, pValue), q = find(root, qValue);
        TreeNode want = expected(root, p, q);
        TreeNode got = new Solution().lowestCommonAncestor(root, p, q);
        if (got != want) {
            throw new AssertionError("p = " + pValue + ", q = " + qValue + ": expected the node " + want.val + " but got "
                    + (got == null ? "null" : got.val == want.val ? "a copy of it" : "the node " + got.val));
        }
        if (!inorder(root).equals(before) || p.val != pValue || q.val != qValue) throw new AssertionError("the tree was changed");
        cases++;
    }

    static void check(TreeNode root, int p, int q, int expected) {
        if (expected(root, find(root, p), find(root, q)).val != expected) throw new IllegalStateException("wrong expected value " + expected);
        check(root, p, q);
        check(root, q, p);
    }

    static void refuse(Runnable test) {
        try {
            test.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was accepted");
    }

    static void all() {
        refuse(() -> check(tree(6, 2, 8), 2, 2));                  // p and q must differ
        refuse(() -> check(tree(6, 2, 8), 2, 7));                  // q is missing
        refuse(() -> check(tree(6), 6, 6));                        // too few nodes
        refuse(() -> check(tree(6, 2, 8, 0, 7), 0, 8));            // 7 is on the wrong side of 6
        refuse(() -> check(tree(6, 2, 8), 2, 8, 2));               // wrong expected value

        // Examples, dry runs, edge cases and traces on the page, each in both orders
        TreeNode example = tree(6, 2, 8, 0, 4, 7, 9, null, null, 3, 5);
        check(example, 2, 8, 6);
        check(example, 2, 4, 2);
        check(example, 3, 5, 4);
        check(example, 7, 9, 8);
        check(example, 0, 5, 2);
        check(example, 6, 5, 6);
        check(tree(2, 1), 2, 1, 2);
        check(tree(1, null, 2), 1, 2, 1);
        check(tree(0, -LIMIT, LIMIT), -LIMIT, LIMIT, 0);

        Random random = new Random(22);
        for (int t = 0; t < 1500; t++) {
            int n = 2 + random.nextInt(9);
            int[] values = values(n, t % 2 == 0 ? -9 : -LIMIT, t % 2 == 0 ? 9 : LIMIT, random);
            TreeNode root = shaped(values, t % 6, random);
            for (int p : values) for (int q : values) if (p != q) check(root, p, q);
        }
        // The largest input: chains to the left and to the right, a zigzag, balanced, random
        for (int shape = 0; shape < 5; shape++) {
            int n = 100_000;
            int[] sorted = new int[n];
            for (int i = 0; i < n; i++) sorted[i] = i * 20_000 - LIMIT;
            TreeNode root = shaped(sorted, shape, random);
            check(root, sorted[n / 2], sorted[n / 2 - 1]);         // the two deepest of the zigzag
            check(root, sorted[0], sorted[1]);
            check(root, sorted[n - 1], sorted[n - 2]);
        }
    }

    public static void main(String[] args) throws InterruptedException {
        Throwable[] failure = new Throwable[1];
        Thread deep = new Thread(null, Tests::all, "deep", 1L << 30);
        deep.setUncaughtExceptionHandler((thread, error) -> failure[0] = error);
        deep.start();
        deep.join();
        if (failure[0] != null) throw new AssertionError(failure[0]);
        System.out.println("PASS " + cases + " cases");
    }
}
