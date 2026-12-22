// Run-panel harness for nc-linked-list-cycle (see scripts/build-java-runner.mjs).
// Input: head = [3, 2, 0, -4], pos = 1. Prints true or false. pos is the index the last node links back to, or -1.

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
        int[] values = runner.In.toIntArray(runner.In.arg(in, 0, "head"));
        int pos = runner.In.toInt(runner.In.arg(in, 1, "pos"));
        if (pos < -1 || pos >= values.length) throw new IllegalArgumentException("pos must be -1 or an index of the list");
        ListNode dummy = new ListNode();
        ListNode tail = dummy;
        ListNode entry = null;
        for (int i = 0; i < values.length; i++) {
            tail.next = new ListNode(values[i]);
            tail = tail.next;
            if (i == pos) entry = tail;
        }
        tail.next = entry;                       // null when pos is -1: no cycle
        System.out.println(new Solution().hasCycle(values.length == 0 ? null : dummy.next));
    }
}
