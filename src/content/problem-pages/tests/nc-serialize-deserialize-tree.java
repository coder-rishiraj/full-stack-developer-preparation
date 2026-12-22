import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Codec" on the Serialize/Deserialize Tree page (run by `npm run
 * problems:verify`). The text format is free, so only the round trip is judged: the tree that comes
 * back must be equal node by node, made of new nodes, and the original must be unchanged. One object
 * writes and another one reads. Different trees must also give different texts.
 * The first approach writes O(n * h) characters. For chains of 10,000 nodes that is about 50
 * million, which takes a fraction of a second, so it runs every case, a few of them that long.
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
    static final int MAX = 10_000;
    static int cases = 0;
    static final Random random = new Random(297);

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

    /** Values and gaps, level by level, without trailing gaps. Works for any depth. */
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

    static List<TreeNode> nodes(TreeNode root) {
        List<TreeNode> order = new ArrayList<>();
        if (root != null) order.add(root);
        for (int i = 0; i < order.size(); i++) {
            TreeNode node = order.get(i);
            if (node.left != null) order.add(node.left);
            if (node.right != null) order.add(node.right);
        }
        return order;
    }

    static void validate(TreeNode root) {
        List<TreeNode> all = nodes(root);
        if (all.size() > MAX) throw new IllegalStateException("too many nodes");
        for (TreeNode node : all) if (node.val < -1000 || node.val > 1000) throw new IllegalStateException("value out of range: " + node.val);
    }

    static void compare(TreeNode got, List<Integer> want) {
        List<Integer> values = levels(got);
        if (!values.equals(want)) {
            throw new AssertionError(want.size() > 30 ? "wrong tree for " + want.size() + " entries" : "got " + values + ", want " + want);
        }
    }

    static String check(TreeNode root) {
        validate(root);
        List<Integer> want = levels(root);
        String data = new Codec().serialize(root);
        if (data == null) throw new AssertionError("the text is null");
        compare(root, want);                                              // the original is unchanged
        TreeNode back = new Codec().deserialize(data);
        compare(back, want);
        List<TreeNode> before = nodes(root);
        List<TreeNode> after = nodes(back);
        for (int i = 0; i < before.size(); i++) if (before.get(i) == after.get(i)) throw new AssertionError("an old node was reused");
        cases++;
        return data;
    }

    static void rejects(TreeNode root) {
        boolean refused = false;
        try {
            validate(root);
        } catch (IllegalStateException e) {
            refused = true;
        }
        if (!refused) throw new AssertionError("an invalid tree was not refused");
    }

    static List<TreeNode> shapes(int n) {
        List<TreeNode> all = new ArrayList<>();
        if (n == 0) {
            all.add(null);
            return all;
        }
        for (int left = 0; left < n; left++) {
            for (TreeNode l : shapes(left)) for (TreeNode r : shapes(n - 1 - left)) all.add(new TreeNode(7, copy(l), copy(r)));
        }
        return all;
    }

    static TreeNode copy(TreeNode node) {
        return node == null ? null : new TreeNode(node.val, copy(node.left), copy(node.right));
    }

    static int value() {
        int pick = random.nextInt(10);
        return pick == 0 ? -1000 : pick == 1 ? 1000 : pick == 2 ? 0 : random.nextInt(2001) - 1000;
    }

    /** direction: 0 left chain, 1 right chain, 2 zigzag, 3 random turns. */
    static TreeNode chain(int n, int direction) {
        TreeNode root = new TreeNode(value());
        TreeNode node = root;
        for (int i = 1; i < n; i++) {
            boolean left = direction == 0 || direction == 2 && i % 2 == 0 || direction == 3 && random.nextBoolean();
            TreeNode child = new TreeNode(value());
            if (left) node.left = child;
            else node.right = child;
            node = child;
        }
        return root;
    }

    static TreeNode complete(int n) {
        TreeNode[] all = new TreeNode[n];
        for (int i = n - 1; i >= 0; i--) {
            all[i] = new TreeNode(value(), 2 * i + 1 < n ? all[2 * i + 1] : null, 2 * i + 2 < n ? all[2 * i + 2] : null);
        }
        return all[0];
    }

    /** Hangs each new node into a random free place. */
    static TreeNode randomTree(int n) {
        if (n == 0) return null;
        List<TreeNode> all = new ArrayList<>();
        all.add(new TreeNode(value()));
        while (all.size() < n) {
            TreeNode parent = all.get(random.nextInt(all.size()));
            TreeNode child = new TreeNode(value());
            if (random.nextBoolean()) {
                if (parent.left != null) continue;
                parent.left = child;
            } else {
                if (parent.right != null) continue;
                parent.right = child;
            }
            all.add(child);
        }
        return all.get(0);
    }

    public static void main(String[] args) {
        rejects(new TreeNode(1001));
        rejects(new TreeNode(0, new TreeNode(-1001), null));
        TreeNode tooLong = chain(MAX, 0);
        rejects(new TreeNode(0, tooLong, null));

        // Official examples, the dry run, the small cases of section 7
        check(tree(1, 2, 3, null, null, 4, 5));
        check(tree());
        check(tree(5, -2, 13, null, 5));
        check(tree(0));
        check(tree(-1000, 1000));
        check(tree(1, 2, null, 3));
        check(tree(1, null, 2, null, 3));
        check(tree(1, 1, 1, null, 1, 1));
        if (check(tree(1, 2)).equals(check(tree(1, null, 2)))) throw new AssertionError("two trees, one text");

        // Every shape with up to 7 nodes and equal values: the texts must all be different
        Set<String> texts = new HashSet<>();
        int shapes = 0;
        for (int n = 0; n <= 7; n++) {
            for (TreeNode shape : shapes(n)) {
                texts.add(check(shape));
                shapes++;
            }
        }
        if (texts.size() != shapes) throw new AssertionError(shapes + " shapes gave only " + texts.size() + " texts");

        // No state between calls: write two trees, then read them in the other order, on one object
        Codec one = new Codec();
        String a = one.serialize(tree(1, 2, 3));
        String b = one.serialize(tree(4, null, 5));
        compare(one.deserialize(b), Arrays.asList(4, null, 5));
        compare(one.deserialize(a), Arrays.asList(1, 2, 3));
        compare(one.deserialize(a), Arrays.asList(1, 2, 3));

        for (int round = 0; round < 300; round++) check(randomTree(random.nextInt(60)));
        // The largest inputs
        for (int direction = 0; direction < 4; direction++) check(chain(MAX, direction));
        check(complete(MAX));
        for (int round = 0; round < 3; round++) check(randomTree(MAX));
        System.out.println("PASS " + cases + " cases");
    }
}
