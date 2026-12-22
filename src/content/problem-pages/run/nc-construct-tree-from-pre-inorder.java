// Run-panel harness for nc-construct-tree-from-pre-inorder (see scripts/build-java-runner.mjs).
// Input: preorder = [3, 9, 20, 15, 7], inorder = [9, 3, 15, 20, 7]. Prints the tree in LeetCode's level order.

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

class Harness {
    static void run(java.util.List<Object> in) {
        int[] preorder = runner.In.toIntArray(runner.In.arg(in, 0, "preorder"));
        int[] inorder = runner.In.toIntArray(runner.In.arg(in, 1, "inorder"));
        validate(preorder, inorder);
        System.out.println(show(new Solution().buildTree(preorder, inorder)));
    }

    /** The two lists must have different values and belong to one tree. */
    static void validate(int[] preorder, int[] inorder) {
        int n = preorder.length;
        if (n == 0 || inorder.length != n) throw new IllegalArgumentException("both lists need the same length, at least 1");
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int v : preorder) if (!seen.add(v)) throw new IllegalArgumentException("the value " + v + " appears twice");
        // A stack that receives preorder can give out inorder exactly when both belong to one tree.
        int[] stack = new int[n];
        int size = 0;
        int next = 0;
        for (int v : inorder) {
            while (size == 0 || stack[size - 1] != v) {
                if (next == n) throw new IllegalArgumentException("no tree has these two traversals");
                stack[size++] = preorder[next++];
            }
            size--;
        }
    }

    /** Prints a tree in LeetCode's level order without trailing nulls. */
    static String show(TreeNode root) {
        java.util.List<Object> values = new java.util.ArrayList<>();
        java.util.List<TreeNode> order = new java.util.ArrayList<>();
        order.add(root);
        for (int i = 0; i < order.size(); i++) {
            if (order.size() > 400_000) throw new IllegalStateException("the returned tree never ends: its links form a cycle");
            TreeNode node = order.get(i);
            values.add(node == null ? null : (Object) node.val);
            if (node != null) {
                order.add(node.left);
                order.add(node.right);
            }
        }
        while (!values.isEmpty() && values.get(values.size() - 1) == null) values.remove(values.size() - 1);
        return runner.Show.of(values);
    }
}
