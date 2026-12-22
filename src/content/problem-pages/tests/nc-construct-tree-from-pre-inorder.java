import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Construct Tree from Pre/Inorder page (run by `npm run
 * problems:verify`). A tree is made first, its two traversals are written down without recursion,
 * and the answer must be the same tree again, node by node. All shapes with up to 7 nodes are tried.
 * The slow approaches need O(n^2) steps; with n = 3000 that is a few million, so they run every
 * case, including chains of 3000 nodes on the default stack.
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
    static final int MAX = 3000;
    static int cases = 0;
    static final Random random = new Random(22);

    static List<Integer> preorder(TreeNode root) {
        List<Integer> values = new ArrayList<>();
        Deque<TreeNode> todo = new ArrayDeque<>();
        if (root != null) todo.push(root);
        while (!todo.isEmpty()) {
            TreeNode node = todo.pop();
            values.add(node.val);
            if (node.right != null) todo.push(node.right);
            if (node.left != null) todo.push(node.left);
        }
        return values;
    }

    static List<Integer> inorder(TreeNode root) {
        List<Integer> values = new ArrayList<>();
        Deque<TreeNode> open = new ArrayDeque<>();
        TreeNode node = root;
        while (node != null || !open.isEmpty()) {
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

    /** LeetCode's level order without trailing nulls; stops if the tree has too many nodes. */
    static List<Integer> levels(TreeNode root) {
        List<Integer> values = new ArrayList<>();
        List<TreeNode> order = new ArrayList<>();
        order.add(root);
        for (int i = 0; i < order.size(); i++) {
            if (order.size() > 4 * MAX) throw new AssertionError("the tree has too many nodes or a cycle");
            TreeNode node = order.get(i);
            values.add(node == null ? null : node.val);
            if (node != null) {
                order.add(node.left);
                order.add(node.right);
            }
        }
        while (!values.isEmpty() && values.get(values.size() - 1) == null) values.remove(values.size() - 1);
        return values;
    }

    static int[] array(List<Integer> values) {
        return values.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Rejects inputs that the statement excludes: size, range, repeated values, lists of no common tree. */
    static void validate(int[] pre, int[] in) {
        if (pre.length < 1 || pre.length > MAX || in.length != pre.length) throw new IllegalStateException("bad length");
        Set<Integer> seen = new HashSet<>();
        for (int v : pre) {
            if (v < -3000 || v > 3000) throw new IllegalStateException("value out of range: " + v);
            if (!seen.add(v)) throw new IllegalStateException("value twice: " + v);
        }
        // The two lists belong to one tree exactly when a stack that receives pre can give out in.
        Deque<Integer> stack = new ArrayDeque<>();
        int next = 0;
        for (int v : in) {
            if (!seen.contains(v)) throw new IllegalStateException("not in preorder: " + v);
            while (stack.isEmpty() || stack.peek() != v) {
                if (next == pre.length) throw new IllegalStateException("the lists belong to no common tree");
                stack.push(pre[next++]);
            }
            stack.pop();
        }
    }

    static void check(int[] pre, int[] in, List<Integer> want) {
        validate(pre, in);
        int[] preCopy = pre.clone();
        int[] inCopy = in.clone();
        List<Integer> got = levels(new Solution().buildTree(pre, in));
        if (!got.equals(want)) {
            throw new AssertionError(pre.length > 20 ? "wrong tree for n = " + pre.length
                    : "pre " + Arrays.toString(preCopy) + ", in " + Arrays.toString(inCopy) + ": got " + got + ", want " + want);
        }
        if (!Arrays.equals(pre, preCopy) || !Arrays.equals(in, inCopy)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void check(TreeNode root) {
        check(array(preorder(root)), array(inorder(root)), levels(root));
    }

    static void rejects(int[] pre, int[] in) {
        boolean refused = false;
        try {
            validate(pre, in);
        } catch (IllegalStateException e) {
            refused = true;
        }
        if (!refused) throw new AssertionError("an invalid case was not refused: " + Arrays.toString(pre));
    }

    /** All shapes with n nodes, every value 0. */
    static List<TreeNode> shapes(int n) {
        List<TreeNode> all = new ArrayList<>();
        if (n == 0) {
            all.add(null);
            return all;
        }
        for (int left = 0; left < n; left++) {
            for (TreeNode l : shapes(left)) for (TreeNode r : shapes(n - 1 - left)) all.add(new TreeNode(0, copy(l), copy(r)));
        }
        return all;
    }

    static TreeNode copy(TreeNode node) {
        return node == null ? null : new TreeNode(node.val, copy(node.left), copy(node.right));
    }

    /** Writes different values from -3000..3000 into the nodes. */
    static TreeNode label(TreeNode root) {
        List<Integer> values = new ArrayList<>();
        for (int v = -3000; v <= 3000; v++) values.add(v);
        Collections.shuffle(values, random);
        Deque<TreeNode> todo = new ArrayDeque<>();
        todo.push(root);
        for (int i = 0; !todo.isEmpty(); i++) {
            TreeNode node = todo.pop();
            node.val = values.get(i);
            if (node.left != null) todo.push(node.left);
            if (node.right != null) todo.push(node.right);
        }
        return root;
    }

    /** direction: 0 left chain, 1 right chain, 2 zigzag, 3 random turns. */
    static TreeNode chain(int n, int direction) {
        TreeNode root = new TreeNode(0);
        TreeNode node = root;
        for (int i = 1; i < n; i++) {
            boolean left = direction == 0 || direction == 2 && i % 2 == 0 || direction == 3 && random.nextBoolean();
            TreeNode child = new TreeNode(0);
            if (left) node.left = child;
            else node.right = child;
            node = child;
        }
        return root;
    }

    /** Hangs each new node into a random free place. */
    static TreeNode randomTree(int n) {
        List<TreeNode> nodes = new ArrayList<>();
        nodes.add(new TreeNode(0));
        while (nodes.size() < n) {
            TreeNode parent = nodes.get(random.nextInt(nodes.size()));
            TreeNode child = new TreeNode(0);
            if (random.nextBoolean()) {
                if (parent.left != null) continue;
                parent.left = child;
            } else {
                if (parent.right != null) continue;
                parent.right = child;
            }
            nodes.add(child);
        }
        return nodes.get(0);
    }

    static TreeNode complete(int n) {
        TreeNode[] nodes = new TreeNode[n];
        for (int i = n - 1; i >= 0; i--) {
            nodes[i] = new TreeNode(0, 2 * i + 1 < n ? nodes[2 * i + 1] : null, 2 * i + 2 < n ? nodes[2 * i + 2] : null);
        }
        return nodes[0];
    }

    public static void main(String[] args) {
        // The guard: a repeated value, a value out of range, different values, lists of no common tree
        rejects(new int[] {1, 1}, new int[] {1, 1});
        rejects(new int[] {3001}, new int[] {3001});
        rejects(new int[] {1, 2}, new int[] {1, 3});
        rejects(new int[] {1, 2, 3}, new int[] {3, 1, 2});
        rejects(new int[] {}, new int[] {});

        // Official examples, the dry run, the small cases of section 7
        check(new int[] {3, 9, 20, 15, 7}, new int[] {9, 3, 15, 20, 7}, Arrays.asList(3, 9, 20, null, null, 15, 7));
        check(new int[] {-1}, new int[] {-1}, Arrays.asList(-1));
        check(new int[] {5, 2, 8, 4, 9, 7}, new int[] {8, 2, 4, 5, 9, 7}, Arrays.asList(5, 2, 9, 8, 4, null, 7));
        check(new int[] {1, 2, 3}, new int[] {3, 2, 1}, Arrays.asList(1, 2, null, 3));
        check(new int[] {1, 2, 3}, new int[] {1, 2, 3}, Arrays.asList(1, null, 2, null, 3));
        check(new int[] {1, 2, 3}, new int[] {2, 3, 1}, Arrays.asList(1, 2, null, null, 3));
        check(new int[] {-3000, 3000}, new int[] {3000, -3000}, Arrays.asList(-3000, 3000));

        // Every shape with up to 7 nodes
        for (int n = 1; n <= 7; n++) for (TreeNode shape : shapes(n)) check(label(shape));
        // Random trees, and one object used for several calls
        for (int round = 0; round < 300; round++) check(label(randomTree(1 + random.nextInt(60))));
        Solution same = new Solution();
        same.buildTree(new int[] {1, 2}, new int[] {2, 1});
        if (!levels(same.buildTree(new int[] {4, 5}, new int[] {4, 5})).equals(Arrays.asList(4, null, 5))) {
            throw new AssertionError("a second call on the same object fails");
        }
        // The largest inputs
        for (int direction = 0; direction < 4; direction++) check(label(chain(MAX, direction)));
        check(label(complete(MAX)));
        for (int round = 0; round < 5; round++) check(label(randomTree(MAX)));
        System.out.println("PASS " + cases + " cases");
    }
}
