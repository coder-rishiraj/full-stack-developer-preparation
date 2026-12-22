// Run-panel harness for nc-binary-tree-right-side-view (see scripts/build-java-runner.mjs).
// Input: root = [1, 2, 3, null, 5, null, 4]. Prints the visible values from top to bottom.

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
        TreeNode root = build(runner.In.list(runner.In.arg(in, 0, "root")));
        System.out.println(runner.Show.of(new Solution().rightSideView(root)));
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
