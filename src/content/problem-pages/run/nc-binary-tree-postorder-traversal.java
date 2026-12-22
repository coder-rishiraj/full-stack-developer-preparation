// Run-panel harness for nc-binary-tree-postorder-traversal (see scripts/build-java-runner.mjs).
// Input: root = [1, null, 2, 3]. Prints the values in postorder.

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
        java.util.List<Object> values = runner.In.list(runner.In.arg(in, 0, "root"));
        int nodes = 0;
        for (Object value : values) if (value != null) nodes++;
        if (nodes > 100) throw new IllegalArgumentException("the tree may have at most 100 nodes");
        System.out.println(runner.Show.of(new Solution().postorderTraversal(build(values))));
    }

    /** Builds a tree from LeetCode's level order, for example [1, null, 2, 3]. */
    static TreeNode build(java.util.List<Object> values) {
        if (values.isEmpty() || values.get(0) == null) return null;
        TreeNode root = new TreeNode(runner.In.toInt(values.get(0)));
        java.util.ArrayDeque<TreeNode> parents = new java.util.ArrayDeque<>();
        parents.add(root);
        int i = 1;
        while (!parents.isEmpty() && i < values.size()) {
            TreeNode parent = parents.remove();
            if (values.get(i) != null) {
                parent.left = new TreeNode(runner.In.toInt(values.get(i)));
                parents.add(parent.left);
            }
            i++;
            if (i < values.size() && values.get(i) != null) {
                parent.right = new TreeNode(runner.In.toInt(values.get(i)));
                parents.add(parent.right);
            }
            i++;
        }
        return root;
    }
}
