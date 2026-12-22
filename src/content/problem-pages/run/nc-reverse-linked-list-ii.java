// Run-panel harness for nc-reverse-linked-list-ii (see scripts/build-java-runner.mjs).
// Input: head = [1, 2, 3, 4, 5], left = 2, right = 4. Prints the new list.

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
        ListNode head = build(runner.In.toIntArray(runner.In.arg(in, 0, "head")));
        int left = runner.In.toInt(runner.In.arg(in, 1, "left"));
        int right = runner.In.toInt(runner.In.arg(in, 2, "right"));
        System.out.println(show(new Solution().reverseBetween(head, left, right)));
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
