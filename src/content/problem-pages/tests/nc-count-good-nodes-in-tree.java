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
 * Tests for every "class Solution" on the Count Good Nodes In Tree page (run by `npm run problems:verify`).
 * The expected count climbs from each node to the root and looks for a greater value. For the largest trees
 * the count follows from how the tree is built.
 *
 * Slow approach: the one with the helper `countWithPath` compares each node with its whole path, 5 * 10^9
 * comparisons for a chain of 10^5 equal values. It gets chains of 5,000 nodes instead, and the full 10^5
 * only for a bushy tree and for a falling chain, where its loop stops at once.
 *
 * Deep recursion: a chain of 10^5 nodes overflows the default stack of the recursive approaches. Those with a
 * helper named `countWithPath` or `countWithMax` therefore get a thread that asks for a very large stack.
 * All others must manage the same trees in a thread that asks for only 256 KB.
 */
class Tests {
    static final int MAX = 100_000;
    static int cases = 0;
    static boolean slow = false;
    static boolean recursive = false;

    static int bruteForce(Shape s) {
        int good = 0;
        for (int i = 0; i < s.n; i++) {
            int a = i;
            while (a >= 0 && s.val[a] <= s.val[i]) a = s.parent[a];
            if (a < 0) good++;
        }
        return good;
    }

    static void guard(Shape s) {
        if (s.n < 1 || s.n > MAX) throw new IllegalStateException("bad test case: " + s.n + " nodes");
        for (int v : s.val) if (v < -10_000 || v > 10_000) throw new IllegalStateException("bad test case: value " + v);
    }

    static void check(String label, Shape s, int expected) {
        guard(s);
        if (s.n <= 5_000 && bruteForce(s) != expected) throw new IllegalStateException(label + ": wrong expected count");
        TreeNode root = s.build();
        int got = new Solution().goodNodes(root);
        if (got != expected) throw new AssertionError(label + ": expected " + expected + ", got " + got);
        unchanged(label, s);
        cases++;
    }

    static void check(String label, Shape s) {
        check(label, s, bruteForce(s));
    }

    /** The task only reads the tree, so every value and every link must be as before. */
    static void unchanged(String label, Shape s) {
        for (int i = 0; i < s.n; i++) {
            TreeNode node = s.nodes[i];
            if (node.val != s.val[i] || node.left != (s.left[i] < 0 ? null : s.nodes[s.left[i]])
                    || node.right != (s.right[i] < 0 ? null : s.nodes[s.right[i]])) {
                throw new AssertionError(label + ": the tree was changed at node " + i);
            }
        }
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

    static void deep() {
        int n = slow ? 5_000 : MAX;
        for (String kind : new String[] {"left", "right", "zigzag"}) {
            Shape s = Shape.big(kind, n);
            check(n + " equal values, " + kind, s, n);
            for (int i = 0; i < n; i++) s.val[i] = i / 10 - 5_000;
            check(n + " rising values, " + kind, s, n);
            Shape falling = Shape.big(kind, MAX);
            for (int i = 0; i < MAX; i++) falling.val[i] = 10_000 - i / 5;
            check(MAX + " falling values, " + kind, falling, 5);
        }
        // A long spine of left children, each spine node with a right leaf (the most waiting nodes)
        for (int side = 0; side < 2; side++) {
            Shape s = new Shape(n - 1);
            for (int i = 1, spine = 0; i + 1 < s.n; i += 2) {
                s.link(spine, i, side == 0);
                s.link(spine, i + 1, side == 1);
                spine = i;
            }
            check("spine with leaves", s, s.n);
        }
    }

    public static void main(String[] args) throws Exception {
        for (java.lang.reflect.Method m : Solution.class.getDeclaredMethods()) {
            slow |= m.getName().equals("countWithPath");
            recursive |= slow || m.getName().equals("countWithMax");
        }

        // The three official examples, then the dry run
        check("example 1", Shape.of(3, 1, 4, 3, null, 1, 5), 4);
        check("example 2", Shape.of(3, 3, null, 4, 2), 3);
        check("example 3", Shape.of(1), 1);
        check("dry run", Shape.of(5, 8, 3, 6, null, 5, 1, 9), 4);

        // Edge cases from sections 3 and 7, and the small trees of sections 9 and 11
        check("one negative node", Shape.of(-1), 1);
        check("negative values", Shape.of(-3, -5, -2, null, null, -2, -4), 3);
        check("equal values", Shape.of(2, 2, 2, 2), 4);
        check("only the root is good", Shape.of(3, 2, null, 1), 1);
        check("larger than its parent, but not good", Shape.of(5, 1, null, 3), 1);
        check("value limits", Shape.of(-10_000, 10_000, -10_000, 9_999), 3);

        // The largest size: a full tree with equal values, and chains
        Shape full = Shape.big("full", MAX);
        check("full tree, equal values", full, MAX);
        for (int i = 0; i < MAX; i++) full.val[i] = 10_000 - i / 5;
        check("full tree, falling values", full, 5);

        Throwable[] failure = new Throwable[1];
        Thread thread = new Thread(null, () -> {
            try {
                deep();
            } catch (Throwable t) {
                failure[0] = t;
            }
        }, "deep trees", recursive ? 1L << 30 : 1L << 18);
        thread.start();
        thread.join();
        if (failure[0] != null) throw new AssertionError("deep trees", failure[0]);

        // Every shape with up to 6 nodes, with every choice of the values -1, 0 and 1
        for (int n = 1; n <= 6; n++) {
            int choices = (int) Math.round(Math.pow(3, n));
            for (Shape s : Shape.all(n)) {
                for (int code = 0; code < choices; code++) {
                    for (int i = 0, c = code; i < n; i++, c /= 3) s.val[i] = c % 3 - 1;
                    check("every small tree", s);
                }
            }
        }

        Random random = new Random(22);
        for (int t = 0; t < 2_000; t++) {
            int n = 1 + random.nextInt(t % 100 == 0 ? 3_000 : 150);
            Shape s = Shape.random(random, n, 1 + random.nextInt(n));
            int range = random.nextBoolean() ? 3 : 10_000;
            for (int i = 0; i < n; i++) s.val[i] = random.nextInt(2 * range + 1) - range;
            check("random " + t, s);
        }

        refuse(() -> check("empty tree", Shape.of()));
        refuse(() -> check("too many nodes", Shape.big("full", MAX + 1)));
        refuse(() -> check("value 10001", Shape.of(10_001)));
        refuse(() -> check("value -10001", Shape.of(-10_001)));
        System.out.println("PASS " + cases + " cases");
    }
}
