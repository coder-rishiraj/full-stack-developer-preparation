// Run-panel harness for nc-lca-of-a-bst (see scripts/build-java-runner.mjs).
// Input: root = [6, 2, 8, 0, 4, 7, 9], p = 2, q = 8. Prints the value of the lowest common ancestor.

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
        TreeNode p = find(root, runner.In.toInt(runner.In.arg(in, 1, "p")), "p");
        TreeNode q = find(root, runner.In.toInt(runner.In.arg(in, 2, "q")), "q");
        TreeNode lowest = new Solution().lowestCommonAncestor(root, p, q);
        System.out.println(lowest == null ? "null" : runner.Show.of(lowest.val));
    }

    /** The node with this value. Looks at every node, so it also works if the input is not a search tree. */
    static TreeNode find(TreeNode root, int value, String name) {
        java.util.ArrayDeque<TreeNode> open = new java.util.ArrayDeque<>();
        if (root != null) open.add(root);
        while (!open.isEmpty()) {
            TreeNode node = open.remove();
            if (node.val == value) return node;
            if (node.left != null) open.add(node.left);
            if (node.right != null) open.add(node.right);
        }
        throw new IllegalArgumentException(name + " = " + value + " is not in the tree");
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
