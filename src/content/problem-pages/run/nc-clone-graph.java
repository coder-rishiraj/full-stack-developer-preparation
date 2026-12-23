// Run-panel harness for nc-clone-graph (see scripts/build-java-runner.mjs).
// Input: adjList = [[2, 4], [1, 3], [2, 4], [1, 3]]. Prints the copy as an adjacency list; list i holds the neighbours of node i + 1.
// It also checks that the copy shares no node or list with the original, that no node was copied twice, and that the original is unchanged.

class Node {
    public int val;
    public java.util.List<Node> neighbors;

    public Node() {
        val = 0;
        neighbors = new java.util.ArrayList<Node>();
    }

    public Node(int _val) {
        val = _val;
        neighbors = new java.util.ArrayList<Node>();
    }

    public Node(int _val, java.util.ArrayList<Node> _neighbors) {
        val = _val;
        neighbors = _neighbors;
    }
}

class Harness {
    static void run(java.util.List<Object> in) {
        java.util.List<Object> rows = runner.In.list(runner.In.arg(in, 0, "adjList"));
        int n = rows.size();
        Node[] nodes = new Node[n];
        for (int i = 0; i < n; i++) nodes[i] = new Node(i + 1);
        for (int i = 0; i < n; i++) {
            for (Object next : runner.In.list(rows.get(i))) {
                int value = runner.In.toInt(next);
                if (value < 1 || value > n) throw new IllegalArgumentException("node " + (i + 1) + " has the neighbour " + value + ", but the nodes are 1 to " + n);
                nodes[i].neighbors.add(nodes[value - 1]);
            }
        }
        java.util.List<java.util.List<Node>> lists = new java.util.ArrayList<>();
        for (Node node : nodes) lists.add(node.neighbors);
        String before = show(nodes);

        Node copy = new Solution().cloneGraph(n == 0 ? null : nodes[0]);

        for (int i = 0; i < n; i++) {
            if (nodes[i].val != i + 1 || nodes[i].neighbors != lists.get(i)) throw new IllegalStateException("the original graph was changed");
        }
        if (!show(nodes).equals(before)) throw new IllegalStateException("the original graph was changed");
        if (copy == null) {
            if (n > 0) throw new IllegalStateException("the copy is null, but the graph has " + n + " nodes");
            System.out.println("[]");
            return;
        }
        if (copy.val != 1) throw new IllegalStateException("the returned node has the value " + copy.val + " instead of 1");

        java.util.Map<Node, Boolean> original = new java.util.IdentityHashMap<>();
        for (Node node : nodes) original.put(node, true);
        Node[] copies = new Node[n];
        java.util.ArrayDeque<Node> queue = new java.util.ArrayDeque<>();
        queue.add(copy);
        while (!queue.isEmpty()) {
            Node node = queue.remove();
            if (original.containsKey(node)) throw new IllegalStateException("the copy contains node " + node.val + " of the original graph");
            if (node.val < 1 || node.val > n) throw new IllegalStateException("the copy has a node with the value " + node.val);
            if (copies[node.val - 1] == node) continue;
            if (copies[node.val - 1] != null) throw new IllegalStateException("there are two copies of node " + node.val);
            copies[node.val - 1] = node;
            for (java.util.List<Node> list : lists) {
                if (node.neighbors == list) throw new IllegalStateException("the copy of node " + node.val + " shares its list with the original");
            }
            queue.addAll(node.neighbors);
        }
        for (int i = 0; i < n; i++) {
            if (copies[i] == null) throw new IllegalStateException("the copy has no node " + (i + 1) + " that can be reached");
        }
        System.out.println(show(copies));
    }

    static String show(Node[] nodes) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < nodes.length; i++) {
            sb.append(i == 0 ? "[" : ", [");
            for (int j = 0; j < nodes[i].neighbors.size(); j++) {
                sb.append(j == 0 ? "" : ", ").append(nodes[i].neighbors.get(j).val);
            }
            sb.append(']');
        }
        return sb.append(']').toString();
    }
}
