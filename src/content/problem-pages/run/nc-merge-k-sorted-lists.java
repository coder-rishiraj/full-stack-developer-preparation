// Run-panel harness for nc-merge-k-sorted-lists (see scripts/build-java-runner.mjs).
// Input: lists = [[1, 4, 5], [1, 3, 4], [2, 6]]. Prints the merged list.

class ListNode {
    int val;
    ListNode next;

    ListNode() {}

    ListNode(int val) {
        this.val = val;
    }

    ListNode(int val, ListNode next) {
        this.val = val;
        this.next = next;
    }
}

class Harness {
    static void run(java.util.List<Object> in) {
        java.util.List<Object> values = runner.In.list(runner.In.arg(in, 0, "lists"));
        ListNode[] lists = new ListNode[values.size()];
        for (int i = 0; i < lists.length; i++) {
            lists[i] = build(runner.In.toIntArray(values.get(i)));
        }
        System.out.println(show(new Solution().mergeKLists(lists)));
    }

    /** Builds a list from [1, 2, 3]. */
    static ListNode build(int[] values) {
        ListNode dummy = new ListNode();
        ListNode tail = dummy;
        for (int v : values) {
            tail.next = new ListNode(v);
            tail = tail.next;
        }
        return dummy.next;
    }

    /** Prints a list as [1, 2, 3]; stops with an error if the links form a cycle. */
    static String show(ListNode head) {
        java.util.List<Integer> values = new java.util.ArrayList<>();
        for (ListNode n = head; n != null; n = n.next) {
            if (values.size() == 200_000) throw new IllegalStateException("the returned list never ends: its links form a cycle");
            values.add(n.val);
        }
        return runner.Show.of(values);
    }
}
