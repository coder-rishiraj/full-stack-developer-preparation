import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

/**
 * Tests for every "class Solution" on the Delete Node in a BST page (run by `npm run
 * problems:verify`). Every valid answer is accepted: the result must be a search tree that holds
 * the old values without the key, whatever its shape. No approach is too slow for the largest
 * input (n = 10,000), so all of them run every case, including chains on the default stack.
 * The page says that two versions move nodes and never write a value. They are recognized by
 * their helper methods "joinChildren" and "replacementFor", and for them this is checked too.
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
    static final int LIMIT = 100_000;
    static int cases = 0;
    static boolean movesNodes = false;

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

    /** Every node with the value it holds now. */
    static Map<TreeNode, Integer> nodes(TreeNode root) {
        Map<TreeNode, Integer> held = new IdentityHashMap<>();
        Deque<TreeNode> open = new ArrayDeque<>();
        if (root != null) open.push(root);
        while (!open.isEmpty()) {
            TreeNode node = open.pop();
            held.put(node, node.val);
            if (node.left != null) open.push(node.left);
            if (node.right != null) open.push(node.right);
        }
        return held;
    }

    /** Null if the tree is a valid answer, otherwise what is wrong with it. */
    static String problem(TreeNode result, List<Integer> before, int key) {
        List<Integer> want = new ArrayList<>(before);
        want.remove(Integer.valueOf(key));
        List<Integer> got = inorder(result);
        if (!increasing(got)) return "not a search tree, from left to right: " + got;
        return got.equals(want) ? null : "expected the values " + want + " but got " + got;
    }

    static void check(TreeNode root, int key) {
        List<Integer> before = inorder(root);
        if (before.size() > 10_000 || !increasing(before)) throw new IllegalStateException("not a legal search tree");
        if (Math.abs(key) > LIMIT || (!before.isEmpty() && (before.get(0) < -LIMIT || before.get(before.size() - 1) > LIMIT))) throw new IllegalStateException("value out of range");
        Map<TreeNode, Integer> held = nodes(root);
        TreeNode result = new Solution().deleteNode(root, key);
        String problem = problem(result, before, key);
        if (problem != null) throw new AssertionError("delete " + key + " from " + before + ": " + problem);
        if (movesNodes) {
            for (Map.Entry<TreeNode, Integer> now : nodes(result).entrySet()) {
                if (!now.getValue().equals(held.get(now.getKey()))) throw new AssertionError("delete " + key + " from " + before + ": a value was copied");
            }
        }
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

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("joinChildren") || m.getName().equals("replacementFor")) movesNodes = true;
        }
        refuse(() -> check(tree(5, 3, 6, 2, 7), 3));               // 7 is on the wrong side of 5
        refuse(() -> check(tree(5, 5), 5));
        refuse(() -> check(tree(5), LIMIT + 1));
        // The checker accepts different shapes, but no lost value, no key left and no wrong place
        List<Integer> old = inorder(tree(5, 3, 6, 2, 4, null, 7));
        if (problem(tree(5, 4, 6, 2, null, null, 7), old, 3) != null) throw new AssertionError("a valid answer was refused");
        if (problem(tree(5, 2, 6, null, 4, null, 7), old, 3) != null) throw new AssertionError("the other valid answer was refused");
        if (problem(tree(5, 4, 6, null, null, null, 7), old, 3) == null) throw new AssertionError("a lost value was accepted");
        if (problem(tree(5, 3, 6, 2, 4, null, 7), old, 3) == null) throw new AssertionError("a key that is still there was accepted");
        if (problem(tree(5, 2, 6, 4, null, null, 7), old, 3) == null) throw new AssertionError("a wrong place was accepted");

        // Examples, dry runs, edge cases and traces on the page
        check(tree(5, 3, 6, 2, 4, null, 7), 3);
        check(tree(5, 3, 6, 2, 4, null, 7), 0);
        check(tree(), 0);
        check(tree(5), 5);
        check(tree(5, 3, 6, 2, 4, null, 7), 2);
        check(tree(5, 3, 6, 2, 4, null, 7), 6);
        check(tree(5, 3, 6, 2, 4, null, 7), 5);
        check(tree(5, 3), 5);
        check(tree(5, null, 8), 5);
        Integer[] dryRun = {10, 5, 50, null, null, 30, 70, 20, 40, 60, 80, null, null, null, null, null, 65};
        for (int key : new int[] {5, 10, 20, 30, 40, 50, 60, 65, 70, 80, 45}) check(tree(dryRun), key);
        check(tree(-LIMIT, null, LIMIT), -LIMIT);
        check(tree(-LIMIT, null, LIMIT), LIMIT);

        Random random = new Random(23);
        for (int t = 0; t < 20_000; t++) {
            int n = random.nextInt(12);
            int range = t % 2 == 0 ? 8 : LIMIT;
            int[] sorted = values(n, -range, range, random);
            int key = n == 0 || t % 5 == 0 ? random.nextInt(2 * range + 1) - range : sorted[random.nextInt(n)];
            check(shaped(sorted, t % 6, random), key);
        }
        // The largest input in every shape; the key first, in the middle, last and missing
        for (int shape = 0; shape < 5; shape++) {
            int[] even = new int[10_000];
            for (int i = 0; i < even.length; i++) even[i] = 2 * i;
            for (int key : new int[] {0, 9998, 10_000, 19_998, 9999, -1}) check(shaped(even, shape, random), key);
        }
        // Two children, and the next larger value sits at the bottom of a chain
        int[] right = new int[9998];
        for (int i = 0; i < right.length; i++) right[i] = i + 1;
        check(new TreeNode(0, new TreeNode(-1), shaped(right, 0, random)), 0);
        check(new TreeNode(0, new TreeNode(-1), shaped(right, 1, random)), 0);
        // Delete everything, one key after the other
        TreeNode root = shaped(values(200, -LIMIT, LIMIT, random), 9, random);
        while (root != null) {
            List<Integer> left = inorder(root);
            int key = left.get(random.nextInt(left.size()));
            root = new Solution().deleteNode(root, key);
            String problem = problem(root, left, key);
            if (problem != null) throw new AssertionError(problem);
        }
        cases++;
        System.out.println("PASS " + cases + " cases");
    }
}
