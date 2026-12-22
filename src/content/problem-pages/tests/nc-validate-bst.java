import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

/**
 * Tests for every "class Solution" on the Validate BST page (run by `npm run problems:verify`).
 * The expected answer comes from the definition: compare every pair of an ancestor and a node
 * below it. That is done for trees with up to 300 nodes; large trees are built to be valid, or
 * valid except for one value. Approach 1 compares up to n(n - 1)/2 pairs, about 50 million for a
 * chain of 10,000 nodes, so it runs every case too. The tree must stay unchanged.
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
    static final int MIN = Integer.MIN_VALUE, MAX = Integer.MAX_VALUE;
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

    /** The definition, pair by pair. */
    static boolean slowlyValid(TreeNode root) {
        return root == null || (below(root.left, root.val, true) && below(root.right, root.val, false)
                && slowlyValid(root.left) && slowlyValid(root.right));
    }

    /** Is every value under node smaller (or larger) than the value of the ancestor? */
    static boolean below(TreeNode node, int ancestor, boolean smaller) {
        Deque<TreeNode> open = new ArrayDeque<>();
        if (node != null) open.push(node);
        while (!open.isEmpty()) {
            TreeNode next = open.pop();
            if (smaller ? next.val >= ancestor : next.val <= ancestor) return false;
            if (next.left != null) open.push(next.left);
            if (next.right != null) open.push(next.right);
        }
        return true;
    }

    static void check(TreeNode root, boolean expected) {
        List<Integer> before = inorder(root);
        if (before.isEmpty() || before.size() > 10_000) throw new IllegalStateException("bad size: " + before.size());
        if (before.size() <= 300 && slowlyValid(root) != expected) throw new IllegalStateException("wrong expected answer for " + before);
        boolean got = new Solution().isValidBST(root);
        if (got != expected) throw new AssertionError("from left to right " + (before.size() > 50 ? before.size() + " nodes" : before) + ": expected " + expected + " but got " + got);
        if (!inorder(root).equals(before)) throw new AssertionError("the tree was changed");
        cases++;
    }

    static void refuse(Runnable test) {
        try {
            test.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was accepted");
    }

    /** A tree of any shape with values from a small range, seldom valid. */
    static TreeNode anyTree(int n, int range, Random random) {
        if (n == 0) return null;
        int left = random.nextInt(n);
        return new TreeNode(random.nextInt(range), anyTree(left, range, random), anyTree(n - 1 - left, range, random));
    }

    public static void main(String[] args) {
        refuse(() -> check(null, true));
        refuse(() -> check(tree(2, 1, 3), false));
        refuse(() -> check(tree(5, 4, 6, null, null, 3, 7), true));

        // Examples, dry runs, edge cases and traces on the page
        check(tree(2, 1, 3), true);
        check(tree(5, 1, 4, null, null, 3, 6), false);
        check(tree(5, 4, 6, null, null, 3, 7), false);
        check(tree(8, 3, 10, 1, 6, null, 14, null, null, 4, 7), true);
        check(tree(3, 1, 5, 0, 4), false);
        check(tree(5, 2, 8, 1, 6), false);
        check(tree(1), true);
        check(tree(2, 2, 2), false);
        check(tree(2, 2), false);
        check(tree(2, null, 2), false);
        check(tree(3, 2, null, 1), true);
        check(tree(MIN), true);
        check(tree(MAX), true);
        check(tree(MIN, null, MAX), true);
        check(tree(MAX, MIN), true);
        check(tree(MIN, MIN), false);
        check(tree(MAX, null, MAX), false);
        check(tree(MIN, null, MAX, MIN), false);

        Random random = new Random(24);
        int valid = 0;
        for (int t = 0; t < 40_000; t++) {
            TreeNode root = anyTree(1 + random.nextInt(6), 2 + random.nextInt(9), random);
            boolean expected = slowlyValid(root);
            if (expected) valid++;
            check(root, expected);
        }
        if (valid < 1000) throw new AssertionError("the random trees are too seldom valid: " + valid);
        for (int t = 0; t < 3000; t++) {
            // A valid tree, then the same tree with one value changed
            int[] sorted = values(1 + random.nextInt(40), t % 2 == 0 ? 0 : MIN, t % 2 == 0 ? 60 : MAX, random);
            check(shaped(sorted, t % 6, random), true);
            sorted[random.nextInt(sorted.length)] = t % 2 == 0 ? random.nextInt(61) : random.nextInt();
            TreeNode changed = shaped(sorted, t % 6, random);
            check(changed, slowlyValid(changed));
        }
        // The largest input: chains to the left and to the right, a zigzag, balanced, random
        for (int shape = 0; shape < 5; shape++) {
            int[] sorted = new int[10_000];
            for (int i = 0; i < sorted.length; i++) sorted[i] = i;
            check(shaped(sorted, shape, random), true);
            sorted[5000] = 4999;                                   // one equal pair in the middle
            check(shaped(sorted, shape, random), false);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
