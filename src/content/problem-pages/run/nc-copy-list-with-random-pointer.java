// Run-panel harness for nc-copy-list-with-random-pointer (see scripts/build-java-runner.mjs).
// Input: head = [[7, null], [13, 0], [11, 4], [10, 2], [1, 0]]. Prints the copy as [value, index of random] pairs.
// It also checks that the copy shares no node with the original, and that the original is unchanged.

class Node {
    int val;
    Node next;
    Node random;

    public Node(int val) {
        this.val = val;
        this.next = null;
        this.random = null;
    }
}

class Harness {
    static void run(java.util.List<Object> in) {
        java.util.List<Object> pairs = runner.In.list(runner.In.arg(in, 0, "head"));
        int n = pairs.size();
        Node[] nodes = new Node[n];
        for (int i = 0; i < n; i++) nodes[i] = new Node(runner.In.toInt(runner.In.list(pairs.get(i)).get(0)));
        for (int i = 0; i < n; i++) {
            if (i + 1 < n) nodes[i].next = nodes[i + 1];
            Object random = runner.In.list(pairs.get(i)).get(1);
            if (random != null) nodes[i].random = nodes[runner.In.toInt(random)];
        }
        Node head = n == 0 ? null : nodes[0];
        String before = show(head);
        Node copy = new Solution().copyRandomList(head);
        java.util.Map<Node, Boolean> original = new java.util.IdentityHashMap<>();
        for (Node node : nodes) original.put(node, true);
        int steps = 0;
        for (Node c = copy; c != null; c = c.next) {
            if (original.containsKey(c)) throw new IllegalStateException("the copy contains a node of the original list");
            if (++steps > 200_000) throw new IllegalStateException("the copy never ends: its links form a cycle");
        }
        if (!show(head).equals(before)) throw new IllegalStateException("the original list was changed");
        System.out.println(show(copy));
    }

    static String show(Node head) {
        java.util.Map<Node, Integer> index = new java.util.IdentityHashMap<>();
        int n = 0;
        for (Node c = head; c != null && !index.containsKey(c); c = c.next) index.put(c, n++);
        StringBuilder sb = new StringBuilder("[");
        Node c = head;
        for (int i = 0; i < n; i++, c = c.next) {
            if (c.random != null && !index.containsKey(c.random)) throw new IllegalStateException("a random pointer leaves the list");
            sb.append(i == 0 ? "" : ", ").append('[').append(c.val).append(", ").append(c.random == null ? "null" : index.get(c.random)).append(']');
        }
        return sb.append(']').toString();
    }
}
