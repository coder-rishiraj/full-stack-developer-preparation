// Run-panel harness for nc-add-two-numbers (see scripts/build-java-runner.mjs).
// Input: l1 = [2, 4, 3], l2 = [5, 6, 4]. Prints the sum as a list.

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
        ListNode l1 = build(runner.In.toIntArray(runner.In.arg(in, 0, "l1")));
        ListNode l2 = build(runner.In.toIntArray(runner.In.arg(in, 1, "l2")));
        System.out.println(show(new Solution().addTwoNumbers(l1, l2)));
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
