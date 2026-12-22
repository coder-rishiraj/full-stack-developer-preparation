import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Reorder List page (run by `npm run problems:verify`).
 * The expected order of node positions comes from a deque that gives its front and its back in turn. The
 * checks compare node objects, not only values: the list must hold the original nodes in that order, every
 * node must keep its value, and the last node must link to null (so no cycle is left behind).
 *
 * Slow approach: walking to the last node again for each move takes about 6*10^8 steps at the largest size
 * (5*10^4 nodes). Every approach runs that size, but only once.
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
    static final int MAX_NODES = 50_000;
    static final int MAX_VALUE = 1_000;
    static int cases = 0;

    public static void main(String[] args) {
        // Examples in section 1. The second one is also the dry run of every approach.
        check("example 1", new int[] {1, 2, 3, 4}, new int[] {1, 4, 2, 3});
        check("example 2", new int[] {1, 2, 3, 4, 5}, new int[] {1, 5, 2, 4, 3});

        // Edge cases from sections 3 and 7
        check("one node", new int[] {1}, new int[] {1});
        check("two nodes", new int[] {1, 2}, new int[] {1, 2});
        check("three nodes", new int[] {1, 2, 3}, new int[] {1, 3, 2});
        check("six nodes", new int[] {1, 2, 3, 4, 5, 6}, new int[] {1, 6, 2, 5, 3, 4});
        check("equal values", new int[] {7, 7, 7, 7}, new int[] {7, 7, 7, 7});
        check("value limits", new int[] {1, MAX_VALUE, 1, MAX_VALUE, 1}, new int[] {1, 1, MAX_VALUE, MAX_VALUE, 1});

        // Constraint extremes: the largest length, and a large odd one
        int[] big = new int[MAX_NODES];
        for (int i = 0; i < big.length; i++) {
            big[i] = 1 + i % MAX_VALUE;
        }
        check("5*10^4 nodes", big);
        check("9,999 nodes", Arrays.copyOf(big, 9_999));

        // Every length up to 60
        for (int n = 1; n <= 60; n++) {
            check("length " + n, Arrays.copyOf(big, n));
        }

        // Random lists, few different values so that equal values are common
        Random random = new Random(20261222L);
        for (int t = 0; t < 2_000; t++) {
            int[] values = new int[1 + random.nextInt(80)];
            for (int i = 0; i < values.length; i++) {
                values[i] = random.nextInt(4) == 0 ? 1 + random.nextInt(MAX_VALUE) : 1 + random.nextInt(4);
            }
            check("random " + t, values);
        }

        // The guard itself must reject invalid cases
        rejects("empty list", new int[] {});
        rejects("too many nodes", new int[MAX_NODES + 1]);
        rejects("value 0", new int[] {1, 0});
        rejects("value 1001", new int[] {MAX_VALUE + 1});

        System.out.println("PASS " + cases + " cases");
    }

    static void check(String label, int[] values, int[] expected) {
        int[] order = expectedOrder(values.length);
        for (int i = 0; i < order.length; i++) {
            if (values[order[i]] != expected[i]) {
                throw new IllegalStateException(label + ": bad test case, wrong expected list");
            }
        }
        check(label, values);
    }

    static void check(String label, int[] values) {
        guard(label, values);
        int n = values.length;
        ListNode[] nodes = new ListNode[n];
        for (int i = n - 1; i >= 0; i--) {
            nodes[i] = new ListNode(values[i], i + 1 < n ? nodes[i + 1] : null);
        }
        new Solution().reorderList(nodes[0]);
        int[] order = expectedOrder(n);
        ListNode node = nodes[0];
        for (int i = 0; i < n; i++) {
            if (node != nodes[order[i]]) {
                throw new AssertionError(label + ": place " + i + " must hold original node " + order[i]
                        + (node == null ? ", but the list ended" : ", but holds another node with value " + node.val));
            }
            node = node.next;
        }
        if (node != null) {
            throw new AssertionError(label + ": the last node must link to null");
        }
        for (int i = 0; i < n; i++) {
            if (nodes[i].val != values[i]) {
                throw new AssertionError(label + ": the value of node " + i + " was changed");
            }
        }
        cases++;
    }

    /** Original positions in their new order: front, back, front, back, ... */
    static int[] expectedOrder(int n) {
        Deque<Integer> left = new ArrayDeque<>();
        for (int i = 0; i < n; i++) {
            left.addLast(i);
        }
        int[] order = new int[n];
        for (int i = 0; i < n; i++) {
            order[i] = i % 2 == 0 ? left.pollFirst() : left.pollLast();
        }
        return order;
    }

    static void guard(String label, int[] values) {
        if (values.length < 1 || values.length > MAX_NODES) {
            throw new IllegalStateException(label + ": bad test case, " + values.length + " nodes");
        }
        for (int v : values) {
            if (v < 1 || v > MAX_VALUE) {
                throw new IllegalStateException(label + ": bad test case, value " + v + " out of range");
            }
        }
    }

    static void rejects(String label, int[] values) {
        try {
            guard(label, values);
        } catch (IllegalStateException e) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid case: " + label);
    }
}
