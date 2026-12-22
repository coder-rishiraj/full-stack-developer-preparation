// Run-panel harness for nc-serialize-deserialize-tree (see scripts/build-java-runner.mjs).
// Input: root = [1, 2, 3, null, null, 4, 5]. One Codec writes the tree and a second one reads the text.
// Prints the tree that comes back, in LeetCode's level order. It must equal the input. The text itself
// is not printed, because every approach has its own format.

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
        String data = new Codec().serialize(root);
        System.out.println(show(new Codec().deserialize(data)));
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
