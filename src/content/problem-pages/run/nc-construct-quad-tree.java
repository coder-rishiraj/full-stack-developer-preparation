// Run-panel harness for nc-construct-quad-tree (see scripts/build-java-runner.mjs).
// Input: grid = [[0, 1], [1, 0]]. Prints the tree level by level as [isLeaf, val] pairs, like LeetCode.
// The val of a node with children may be anything, so it is always printed as 1.

class Node {
    public boolean val;
    public boolean isLeaf;
    public Node topLeft;
    public Node topRight;
    public Node bottomLeft;
    public Node bottomRight;

    public Node() {
    }

    public Node(boolean val, boolean isLeaf) {
        this.val = val;
        this.isLeaf = isLeaf;
    }

    public Node(boolean val, boolean isLeaf, Node topLeft, Node topRight, Node bottomLeft, Node bottomRight) {
        this.val = val;
        this.isLeaf = isLeaf;
        this.topLeft = topLeft;
        this.topRight = topRight;
        this.bottomLeft = bottomLeft;
        this.bottomRight = bottomRight;
    }
}

class Harness {
    static void run(java.util.List<Object> in) {
        java.util.List<Object> rows = runner.In.list(runner.In.arg(in, 0, "grid"));
        int n = rows.size();
        if (n == 0 || n > 64 || (n & (n - 1)) != 0) throw new IllegalArgumentException("the side of the grid must be 1, 2, 4, 8, 16, 32 or 64");
        int[][] grid = new int[n][];
        for (int r = 0; r < n; r++) {
            grid[r] = runner.In.toIntArray(rows.get(r));
            if (grid[r].length != n) throw new IllegalArgumentException("the grid must be square");
            for (int v : grid[r]) if (v != 0 && v != 1) throw new IllegalArgumentException("every cell must be 0 or 1");
        }
        System.out.println(show(new Solution().construct(grid)));
    }

    static String show(Node root) {
        java.util.List<Node> queue = new java.util.ArrayList<>();
        java.util.List<String> parts = new java.util.ArrayList<>();
        queue.add(root);
        for (int i = 0; i < queue.size(); i++) {
            Node node = queue.get(i);
            if (node == null) {
                parts.add("null");
                continue;
            }
            parts.add(node.isLeaf ? (node.val ? "[1, 1]" : "[1, 0]") : "[0, 1]");
            queue.add(node.topLeft);
            queue.add(node.topRight);
            queue.add(node.bottomLeft);
            queue.add(node.bottomRight);
            if (queue.size() > 100_000) throw new IllegalStateException("the tree is far too large");
        }
        int end = parts.size();
        while (end > 0 && parts.get(end - 1).equals("null")) end--;
        return "[" + String.join(", ", parts.subList(0, end)) + "]";
    }
}
