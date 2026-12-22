import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** LeetCode's node class. */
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

/** A test tree as arrays: node 0 is the root, -1 means "no child", and a parent comes before its children. */
class Shape {
    final int n;
    final int[] val, left, right, parent;
    final TreeNode[] nodes;

    Shape(int n) {
        this.n = n;
        val = new int[n];
        left = new int[n];
        right = new int[n];
        parent = new int[n];
        nodes = new TreeNode[n];
        Arrays.fill(left, -1);
        Arrays.fill(right, -1);
        Arrays.fill(parent, -1);
    }

    void link(int p, int child, boolean isLeft) {
        if (isLeft) left[p] = child;
        else right[p] = child;
        parent[child] = p;
    }

    /** Creates the node objects and returns the root (null for an empty tree). */
    TreeNode build() {
        for (int i = 0; i < n; i++) nodes[i] = new TreeNode(val[i]);
        for (int i = 0; i < n; i++) {
            nodes[i].left = left[i] < 0 ? null : nodes[left[i]];
            nodes[i].right = right[i] < 0 ? null : nodes[right[i]];
        }
        return n == 0 ? null : nodes[0];
    }

    /** Reads LeetCode's level order, for example (1, null, 2, 3). */
    static Shape of(Integer... values) {
        int n = 0;
        for (Integer v : values) if (v != null) n++;
        Shape s = new Shape(n);
        if (values.length == 0) return s;
        if (values[0] == null) throw new IllegalStateException("bad test case: the root is null");
        s.val[0] = values[0];
        int next = 1;
        for (int i = 1; i < values.length; i++) {
            int p = (i - 1) / 2;
            if (p >= next) throw new IllegalStateException("bad test case: a value without a parent");
            if (values[i] == null) continue;
            s.val[next] = values[i];
            s.link(p, next++, i % 2 == 1);
        }
        return s;
    }

    /** kind: "left", "right" or "zigzag" for a chain, "full" for a tree filled level by level. */
    static Shape big(String kind, int n) {
        Shape s = new Shape(n);
        for (int i = 1; i < n; i++) {
            if (kind.equals("full")) s.link((i - 1) / 2, i, i % 2 == 1);
            else s.link(i - 1, i, kind.equals("left") || kind.equals("zigzag") && i % 2 == 1);
        }
        return s;
    }

    /** Hangs each node under a random earlier one. A small window makes deep trees, a large one bushy trees. */
    static Shape random(Random random, int n, int window) {
        Shape s = new Shape(n);
        for (int i = 1; i < n; i++) {
            while (true) {
                int p = i - 1 - random.nextInt(Math.min(i, window));
                boolean isLeft = random.nextBoolean();
                if ((isLeft ? s.left[p] : s.right[p]) >= 0) {
                    window++;
                    continue;
                }
                s.link(p, i, isLeft);
                break;
            }
        }
        return s;
    }

    /** Every tree shape with n nodes. */
    static List<Shape> all(int n) {
        List<Shape> result = new ArrayList<>();
        if (n == 0) {
            result.add(new Shape(0));
            return result;
        }
        for (int l = 0; l < n; l++) {
            for (Shape a : all(l)) {
                for (Shape b : all(n - 1 - l)) {
                    Shape s = new Shape(n);
                    s.copy(a, 1, true);
                    s.copy(b, 1 + l, false);
                    result.add(s);
                }
            }
        }
        return result;
    }

    private void copy(Shape a, int offset, boolean isLeft) {
        if (a.n > 0) link(0, offset, isLeft);
        for (int i = 0; i < a.n; i++) {
            if (a.left[i] >= 0) link(offset + i, offset + a.left[i], true);
            if (a.right[i] >= 0) link(offset + i, offset + a.right[i], false);
        }
    }
}

/**
 * Tests for every "class Solution" on the Delete Leaves With Given Value page (run by `npm run problems:verify`).
 * Expected result: a node disappears exactly if every value in its subtree is the target. For trees with up to
 * 200 nodes the rule of the statement is also played round by round, and both must agree. The checks compare
 * node objects: the nodes that stay must be the original ones, with their values and on their old side.
 *
 * Slow approach: repeated passes make about n * n / 2 = 4.5 * 10^6 calls for a chain of 3000 targets. That is
 * fast enough, so every approach runs every case, on the main thread and its default stack.
 */
class Tests {
    static int cases = 0;

    static boolean[] removed(Shape s, int target) {
        boolean[] gone = new boolean[s.n];
        for (int i = s.n - 1; i >= 0; i--) {
            gone[i] = s.val[i] == target && (s.left[i] < 0 || gone[s.left[i]]) && (s.right[i] < 0 || gone[s.right[i]]);
        }
        if (s.n <= 200 && !Arrays.equals(gone, playRounds(s, target))) throw new IllegalStateException("the two expected results differ");
        return gone;
    }

    /** The statement word for word: find all target leaves, remove them, and start again. */
    static boolean[] playRounds(Shape s, int target) {
        boolean[] gone = new boolean[s.n];
        while (true) {
            List<Integer> leaves = new ArrayList<>();
            for (int i = 0; i < s.n; i++) {
                boolean leaf = (s.left[i] < 0 || gone[s.left[i]]) && (s.right[i] < 0 || gone[s.right[i]]);
                if (!gone[i] && leaf && s.val[i] == target) leaves.add(i);
            }
            if (leaves.isEmpty()) return gone;
            for (int i : leaves) gone[i] = true;
        }
    }

    static void guard(Shape s, int target) {
        if (s.n < 1 || s.n > 3000) throw new IllegalStateException("bad test case: " + s.n + " nodes");
        if (target < 1 || target > 1000) throw new IllegalStateException("bad test case: target " + target);
        for (int v : s.val) if (v < 1 || v > 1000) throw new IllegalStateException("bad test case: value " + v);
    }

    /** Returns the number of nodes that stay. */
    static int check(String label, Shape s, int target) {
        guard(s, target);
        boolean[] gone = removed(s, target);
        TreeNode root = s.build();
        TreeNode got = new Solution().removeLeafNodes(root, target);
        if (got != (gone[0] ? null : root)) throw new AssertionError(label + ": wrong root");
        int stay = 0;
        for (int i = 0; i < s.n; i++) {
            if (gone[i]) continue;
            stay++;
            TreeNode node = s.nodes[i];
            if (node.val != s.val[i]) throw new AssertionError(label + ": a value was changed");
            if (node.left != expected(s, gone, s.left[i])) throw new AssertionError(label + ": wrong left child of node " + i);
            if (node.right != expected(s, gone, s.right[i])) throw new AssertionError(label + ": wrong right child of node " + i);
        }
        cases++;
        return stay;
    }

    static TreeNode expected(Shape s, boolean[] gone, int child) {
        return child < 0 || gone[child] ? null : s.nodes[child];
    }

    static void check(String label, Shape s, int target, int nodesLeft) {
        int stay = check(label, s, target);
        if (stay != nodesLeft) throw new IllegalStateException(label + ": the page says " + nodesLeft + " nodes, there are " + stay);
    }

    static void refuse(Runnable invalid) {
        try {
            invalid.run();
        } catch (IllegalStateException e) {
            cases++;
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        // The three official examples, then the dry run
        check("example 1", Shape.of(1, 2, 3, 2, null, 2, 4), 2, 3);
        check("example 2", Shape.of(1, 3, 3, 3, 2), 3, 3);
        check("example 3", Shape.of(1, 2, null, 2, null, 2), 2, 1);
        check("dry run", Shape.of(1, 2, 2, 2, null, 2, 3, null, 2), 2, 3);

        // Edge cases from sections 3 and 7, and the small trees of section 11
        check("the whole tree goes", Shape.of(2, 2, 2), 2, 0);
        check("one node, target", Shape.of(5), 5, 0);
        check("one node, other value", Shape.of(5), 4, 1);
        check("target does not occur", Shape.of(1, 2, 3), 9, 3);
        check("target with a child that stays", Shape.of(2, null, 3), 2, 2);
        check("value limits", Shape.of(1, 1000, 1000), 1000, 1);

        // The largest size in the extreme shapes: all targets, and all but the root or all but the last node
        for (String kind : new String[] {"left", "right", "zigzag", "full"}) {
            Shape s = Shape.big(kind, 3000);
            Arrays.fill(s.val, 7);
            check("3000 targets, " + kind, s, 7, 0);
            s.val[0] = 1;
            check("3000 nodes, the root stays, " + kind, s, 7, 1);
            s.val[2999] = 1;
            check("3000 nodes, the last one stays too, " + kind, s, 7);
        }

        // Every shape with up to 6 nodes, with every choice of target and other value
        for (int n = 1; n <= 6; n++) {
            for (Shape s : Shape.all(n)) {
                for (int bits = 0; bits < 1 << n; bits++) {
                    for (int i = 0; i < n; i++) s.val[i] = 1 + (bits >> i & 1);
                    check("every small tree", s, 2);
                }
            }
        }

        Random random = new Random(21);
        for (int t = 0; t < 4_000; t++) {
            int n = 1 + random.nextInt(t % 100 == 0 ? 3000 : 120);
            Shape s = Shape.random(random, n, 1 + random.nextInt(n));
            int others = 1 + random.nextInt(12);
            for (int i = 0; i < n; i++) s.val[i] = random.nextInt(others + 1) == 0 ? 1 + random.nextInt(1000) : 9;
            check("random " + t, s, 9);
        }

        refuse(() -> check("empty tree", Shape.of(), 1));
        refuse(() -> check("too many nodes", Shape.big("full", 3001), 1));
        refuse(() -> check("value 0", Shape.of(0), 1));
        refuse(() -> check("value 1001", Shape.of(1001), 1));
        refuse(() -> check("target 0", Shape.of(1), 0));
        refuse(() -> check("target 1001", Shape.of(1), 1001));
        System.out.println("PASS " + cases + " cases");
    }
}
