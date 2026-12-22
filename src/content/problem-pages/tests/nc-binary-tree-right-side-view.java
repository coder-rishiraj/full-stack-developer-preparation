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
 * Tests for every "class Solution" on the Binary Tree Right Side View page (run by `npm run problems:verify`).
 * The expected view comes from another idea than the solutions: each node gets its path from the root as a
 * string of L and R. On one level all paths have the same length, and the node furthest to the right has the
 * path that is last in alphabetical order. No approach is slow: the largest tree has 100 nodes.
 */
class Tests {
    static int cases = 0;

    static List<Integer> bruteForce(Shape s) {
        String[] path = new String[s.n];
        List<String> best = new ArrayList<>();
        List<Integer> view = new ArrayList<>();
        for (int i = 0; i < s.n; i++) {
            path[i] = i == 0 ? "" : path[s.parent[i]] + (s.left[s.parent[i]] == i ? "L" : "R");
            int depth = path[i].length();
            while (best.size() <= depth) {
                best.add("");
                view.add(null);
            }
            if (view.get(depth) == null || path[i].compareTo(best.get(depth)) > 0) {
                best.set(depth, path[i]);
                view.set(depth, s.val[i]);
            }
        }
        return view;
    }

    static void guard(Shape s) {
        if (s.n > 100) throw new IllegalStateException("bad test case: " + s.n + " nodes");
        for (int v : s.val) if (v < -100 || v > 100) throw new IllegalStateException("bad test case: value " + v);
    }

    static void check(String label, Shape s) {
        guard(s);
        TreeNode root = s.build();
        List<Integer> got = new Solution().rightSideView(root);
        List<Integer> expected = bruteForce(s);
        if (!expected.equals(got)) throw new AssertionError(label + ": expected " + expected + ", got " + got);
        unchanged(label, s);
        if (new Solution().rightSideView(root) == got) throw new AssertionError(label + ": two calls share one list");
        cases++;
    }

    static void check(String label, Shape s, Integer... expected) {
        if (!bruteForce(s).equals(Arrays.asList(expected))) throw new IllegalStateException(label + ": wrong expected view");
        check(label, s);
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

    public static void main(String[] args) {
        // The four official examples, then the dry run
        check("example 1", Shape.of(1, 2, 3, null, 5, null, 4), 1, 3, 4);
        check("example 2", Shape.of(1, 2, 3, 4, null, null, null, 5), 1, 3, 4, 5);
        check("example 3", Shape.of(1, null, 3), 1, 3);
        check("example 4", Shape.of());
        check("dry run", Shape.of(5, 2, 9, 4, 7, null, 1, null, null, 3), 5, 9, 1, 3);

        // Edge cases from sections 3 and 7
        check("one node", Shape.of(7), 7);
        check("only left children", Shape.of(1, 2, null, 3), 1, 2, 3);
        check("equal values", Shape.of(1, 1, 1, 1), 1, 1, 1);
        check("value limits", Shape.of(-100, 100, -100, 100), -100, -100, 100);

        // The largest size in the extreme shapes
        for (String kind : new String[] {"left", "right", "zigzag", "full"}) {
            Shape s = Shape.big(kind, 100);
            for (int i = 0; i < 100; i++) s.val[i] = i - 50;
            check("100 nodes, " + kind, s);
        }

        // Every shape with up to 8 nodes, with different values
        for (int n = 0; n <= 8; n++) {
            for (Shape s : Shape.all(n)) {
                for (int i = 0; i < n; i++) s.val[i] = i;
                check("every shape", s);
            }
        }

        Random random = new Random(20);
        for (int t = 0; t < 5_000; t++) {
            int n = 1 + random.nextInt(100);
            Shape s = Shape.random(random, n, 1 + random.nextInt(n));
            for (int i = 0; i < n; i++) s.val[i] = random.nextInt(201) - 100;
            check("random " + t, s);
        }

        refuse(() -> check("too many nodes", Shape.big("full", 101)));
        refuse(() -> check("value 101", Shape.of(101)));
        refuse(() -> check("value -101", Shape.of(1, -101)));
        refuse(() -> check("no parent", Shape.of(1, null, null, 2)));
        refuse(() -> check("null root", Shape.of((Integer) null)));
        System.out.println("PASS " + cases + " cases");
    }
}
