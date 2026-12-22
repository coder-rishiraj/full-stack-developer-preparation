import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Linked List Cycle page (run by `npm run problems:verify`).
 * The list is built from its values and `pos`, the index the last node links back to (-1 for none), so the
 * expected answer is known from the construction: there is a cycle exactly when pos is not -1. For random
 * cases it is checked again by an independent walk that numbers the nodes with an identity map.
 * After each call the values and the links must be what they were before it.
 *
 * Slow approach: comparing each node with all earlier ones takes about 5*10^7 steps at the largest size
 * (10^4 nodes). That is a fraction of a second, so every approach runs every case, with only a handful
 * of cases at that size.
 */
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

class Tests {
    static final int MAX_NODES = 10_000;
    static final int MAX_VALUE = 100_000;
    static int cases = 0;

    public static void main(String[] args) {
        // Examples in section 1. The first one is also the dry run of every approach.
        check("example 1", new int[] {3, 2, 0, -4}, 1, true);
        check("example 2", new int[] {1, 2}, 0, true);
        check("example 3", new int[] {1}, -1, false);

        // Edge cases from sections 3 and 7
        check("empty list", new int[] {}, -1, false);
        check("one node linked to itself", new int[] {1}, 0, true);
        check("two nodes, no cycle", new int[] {1, 2}, -1, false);
        check("equal values, no cycle", new int[] {1, 1, 1, 1}, -1, false);
        check("equal values, cycle", new int[] {1, 1, 1, 1}, 2, true);
        check("last node linked to itself", new int[] {1, 2, 3}, 2, true);
        check("the whole list is the cycle", new int[] {1, 2, 3, 4, 5}, 0, true);
        check("odd length, no cycle", new int[] {1, 2, 3}, -1, false);
        check("a repeated value before the end", new int[] {1, 2, 1}, -1, false);
        check("value limits, no cycle", new int[] {-MAX_VALUE, MAX_VALUE, 0, MAX_VALUE}, -1, false);
        check("value limits, cycle", new int[] {MAX_VALUE, -MAX_VALUE, MAX_VALUE}, 1, true);

        // Constraint extremes
        int[] big = new int[MAX_NODES];
        for (int i = 0; i < big.length; i++) {
            big[i] = i % 2 == 0 ? MAX_VALUE - i : i - MAX_VALUE;
        }
        check("10^4 nodes, no cycle", big, -1, false);
        check("10^4 nodes, cycle back to the head", big, 0, true);
        check("10^4 nodes, last node linked to itself", big, MAX_NODES - 1, true);
        check("10^4 nodes, cycle from the middle", big, MAX_NODES / 2, true);
        check("9999 nodes, no cycle", Arrays.copyOf(big, MAX_NODES - 1), -1, false);

        // Every shape up to 12 nodes: all lengths, all positions of the entry
        for (int n = 1; n <= 12; n++) {
            int[] values = new int[n];
            for (int i = 0; i < n; i++) {
                values[i] = i % 3;
            }
            for (int pos = -1; pos < n; pos++) {
                check("n = " + n + ", pos = " + pos, values, pos, pos != -1);
            }
        }

        // Random lists, checked against the identity-map walk
        Random random = new Random(20261222L);
        for (int t = 0; t < 3_000; t++) {
            int n = 1 + random.nextInt(60);
            int[] values = new int[n];
            for (int i = 0; i < n; i++) {
                values[i] = random.nextInt(4) == 0 ? random.nextInt(2 * MAX_VALUE + 1) - MAX_VALUE : random.nextInt(5);
            }
            int pos = random.nextBoolean() ? -1 : random.nextInt(n);
            check("random " + t, values, pos, bruteForce(build(values, pos)[0]));
        }

        // The guard itself must reject invalid cases
        rejects("pos outside the list", new int[] {1, 2}, 2, true);
        rejects("empty list with a cycle", new int[] {}, 0, true);
        rejects("too many nodes", new int[MAX_NODES + 1], -1, false);
        rejects("value out of range", new int[] {MAX_VALUE + 1}, -1, false);
        rejects("wrong expected answer", new int[] {1, 2}, 0, false);

        System.out.println("PASS " + cases + " cases");
    }

    static void check(String label, int[] values, int pos, boolean expected) {
        guard(label, values, pos, expected);
        ListNode[] nodes = build(values, pos);
        boolean got = new Solution().hasCycle(nodes[0]);
        if (got != expected) {
            throw new AssertionError(label + ": expected " + expected + " but got " + got);
        }
        for (int i = 0; i < values.length; i++) {
            ListNode next = i + 1 < values.length ? nodes[i + 1] : pos == -1 ? null : nodes[pos];
            if (nodes[i].val != values[i] || nodes[i].next != next) {
                throw new AssertionError(label + ": node " + i + " was changed");
            }
        }
        cases++;
    }

    static void guard(String label, int[] values, int pos, boolean expected) {
        if (values.length > MAX_NODES) {
            throw new IllegalStateException(label + ": bad test case, too many nodes");
        }
        if (pos < -1 || pos >= values.length) {
            throw new IllegalStateException(label + ": bad test case, pos is not an index of the list");
        }
        for (int v : values) {
            if (v < -MAX_VALUE || v > MAX_VALUE) {
                throw new IllegalStateException(label + ": bad test case, value " + v + " out of range");
            }
        }
        if (expected != (pos != -1)) {
            throw new IllegalStateException(label + ": bad test case, the expected answer contradicts pos");
        }
    }

    static void rejects(String label, int[] values, int pos, boolean expected) {
        try {
            guard(label, values, pos, expected);
        } catch (IllegalStateException e) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid case: " + label);
    }

    /** The nodes in list order; for an empty list one null, so that [0] is always the head. */
    static ListNode[] build(int[] values, int pos) {
        if (values.length == 0) {
            return new ListNode[] {null};
        }
        ListNode[] nodes = new ListNode[values.length];
        for (int i = values.length - 1; i >= 0; i--) {
            nodes[i] = new ListNode(values[i], i + 1 < values.length ? nodes[i + 1] : null);
        }
        if (pos != -1) {
            nodes[values.length - 1].next = nodes[pos];
        }
        return nodes;
    }

    static boolean bruteForce(ListNode head) {
        java.util.Map<ListNode, Integer> number = new java.util.IdentityHashMap<>();
        ListNode node = head;
        while (node != null && !number.containsKey(node)) {
            number.put(node, number.size());
            node = node.next;
        }
        return node != null;
    }
}
