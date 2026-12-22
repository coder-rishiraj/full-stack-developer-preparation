import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

/**
 * Tests for every "class Solution" on the Kth Smallest Element in a BST page (run by
 * `npm run problems:verify`). The expected value comes from the sorted input values, not from a
 * traversal. No approach is too slow for the largest input (n = 10,000), so all of them run every
 * case, including chains of 10,000 nodes on the default stack. The tree must stay unchanged.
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

    static List<Integer> preorder(TreeNode root) {
        List<Integer> values = new ArrayList<>();
        Deque<TreeNode> open = new ArrayDeque<>();
        if (root != null) open.push(root);
        while (!open.isEmpty()) {
            TreeNode node = open.pop();
            values.add(node.val);
            if (node.right != null) open.push(node.right);
            if (node.left != null) open.push(node.left);
        }
        return values;
    }

    static void check(TreeNode root, int k) {
        List<Integer> before = inorder(root);
        if (before.isEmpty() || before.size() > 10_000 || k < 1 || k > before.size()) throw new IllegalStateException("bad n or k: " + k);
        if (!increasing(before) || before.get(0) < 0 || before.get(before.size() - 1) > 10_000) throw new IllegalStateException("not a legal search tree");
        List<Integer> shape = preorder(root);
        List<Integer> sorted = new ArrayList<>(shape);
        Collections.sort(sorted);
        int want = sorted.get(k - 1);
        int got = new Solution().kthSmallest(root, k);
        if (got != want) throw new AssertionError("preorder " + shape + ", k = " + k + ": expected " + want + " but got " + got);
        if (!inorder(root).equals(before) || !preorder(root).equals(shape)) throw new AssertionError("the tree was changed");
        cases++;
    }

    static void check(TreeNode root, int k, int expected) {
        if (inorder(root).get(k - 1) != expected) throw new IllegalStateException("wrong expected value " + expected);
        check(root, k);
    }

    static void refuse(Runnable test) {
        try {
            test.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was accepted");
    }

    public static void main(String[] args) {
        refuse(() -> check(null, 1));
        refuse(() -> check(tree(3, 1, 4), 0));
        refuse(() -> check(tree(3, 1, 4), 4));
        refuse(() -> check(tree(5, 4, 6, null, null, 3, 7), 1));   // not a search tree
        refuse(() -> check(tree(3, 1, 4), 1, 3));                  // wrong expected value

        // Examples, dry runs, edge cases and traces on the page
        check(tree(3, 1, 4, null, 2), 1, 1);
        check(tree(3, 1, 4, null, 2), 2, 2);
        check(tree(5, 3, 6, 2, 4, null, null, 1), 3, 3);
        check(tree(5, 3, 6, 2, 4, null, null, 1), 4, 4);
        check(tree(5, 3, 6, 2, 4, null, null, 1), 6, 6);
        check(tree(7), 1, 7);
        check(tree(3, 2, null, 1), 3, 3);
        check(tree(1, null, 2, null, 3), 2, 2);
        check(tree(0, null, 10_000), 1, 0);
        check(tree(0, null, 10_000), 2, 10_000);

        Random random = new Random(20);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(12);
            TreeNode root = shaped(values(n, 0, t % 2 == 0 ? 15 : 10_000, random), t % 6, random);
            for (int k = 1; k <= n; k++) check(root, k);
        }
        // The largest input: chains to the left and to the right, a zigzag, balanced, random
        for (int shape = 0; shape < 5; shape++) {
            TreeNode root = shaped(values(10_000, 0, 10_000, random), shape, random);
            for (int k : new int[] {1, 2, 4999, 5000, 9999, 10_000}) check(root, k);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
