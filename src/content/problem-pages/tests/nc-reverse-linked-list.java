import java.util.Arrays;
import java.util.Random;

/** The judge's node type, with LeetCode's constructors. */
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

/**
 * Tests for every "class Solution" on the Reverse Linked List page (run by `npm run problems:verify`).
 * The expected order comes from index arithmetic on an array, never from links.
 * Checked on every case: the values, the node objects, unchanged values, and that the list ends.
 *
 * Slow rungs: none. Every rung is O(n), so all run at n = 5000. The recursion really goes 5000 calls deep there.
 */
class Tests {
    static int cases = 0;

    /** True for the rung that copies values between nodes (it has a helper named overwriteValues). */
    static final boolean MOVES_VALUES = Arrays.stream(Solution.class.getDeclaredMethods())
            .anyMatch(m -> m.getName().equals("overwriteValues"));

    static void guard(String label, int[] values) {
        if (values.length > 5000) {
            throw new IllegalStateException(label + ": bad test case, more than 5000 nodes");
        }
        for (int v : values) {
            if (v < -5000 || v > 5000) {
                throw new IllegalStateException(label + ": bad test case, value " + v);
            }
        }
    }

    static int[] expectedOrder(int n) {
        int[] order = new int[n];
        for (int i = 0; i < n; i++) {
            order[i] = n - 1 - i;
        }
        return order;
    }

    static void check(String label, int[] values) {
        guard(label, values);
        ListNode[] nodes = build(values);
        ListNode result = new Solution().reverseList(nodes.length == 0 ? null : nodes[0]);
        verify(label, nodes, values, expectedOrder(values.length), result);
    }

    /** A hand-written expected answer, which must agree with the brute force as well. */
    static void example(String label, int[] values, int[] expected) {
        int[] order = expectedOrder(values.length);
        if (order.length != expected.length) {
            throw new IllegalStateException(label + ": bad expected answer");
        }
        for (int i = 0; i < order.length; i++) {
            if (values[order[i]] != expected[i]) {
                throw new IllegalStateException(label + ": bad expected answer at place " + i);
            }
        }
        check(label, values);
    }

    /**
     * Walks the returned list. order[i] is the original index of the node that must stand at place i.
     * Relinking rungs must return those very nodes with their values unchanged. The rung that moves
     * values must leave every node where it was. The walk is bounded, so a cycle is reported.
     */
    static void verify(String label, ListNode[] nodes, int[] values, int[] order, ListNode result) {
        int n = nodes.length;
        ListNode curr = result;
        for (int i = 0; i < n; i++) {
            if (curr == null) {
                throw new AssertionError(label + ": the list ends after " + i + " of " + n + " nodes");
            }
            if (curr.val != values[order[i]]) {
                throw new AssertionError(label + ": place " + i + " expected " + values[order[i]] + " but got " + curr.val);
            }
            if (curr != nodes[MOVES_VALUES ? i : order[i]]) {
                throw new AssertionError(label + ": place " + i + " holds the wrong node object");
            }
            curr = curr.next;
        }
        if (curr != null) {
            throw new AssertionError(label + ": the list does not end after " + n + " nodes (extra node or cycle)");
        }
        if (!MOVES_VALUES) {
            for (int i = 0; i < n; i++) {
                if (nodes[i].val != values[i]) {
                    throw new AssertionError(label + ": the value of node " + i + " was changed");
                }
            }
        }
        cases++;
    }

    static ListNode[] build(int[] values) {
        ListNode[] nodes = new ListNode[values.length];
        for (int i = values.length - 1; i >= 0; i--) {
            nodes[i] = new ListNode(values[i], i + 1 < values.length ? nodes[i + 1] : null);
        }
        return nodes;
    }

    static int[] range(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = i + 1;
        }
        return a;
    }

    static int[] random(Random random, int n, int min, int max) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = min + random.nextInt(max - min + 1);
        }
        return a;
    }

    static int[] filled(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    static void mustReject(String what, Runnable badCase) {
        try {
            badCase.run();
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted an invalid case: " + what);
    }

    public static void main(String[] args) {
        // Section 1
        example("example 1", new int[] {1, 2, 3, 4, 5}, new int[] {5, 4, 3, 2, 1});
        example("example 2", new int[] {1, 2}, new int[] {2, 1});
        example("example 3, empty", new int[] {}, new int[] {});
        // Dry runs in section 4
        example("dry run", new int[] {1, 2, 3, 4}, new int[] {4, 3, 2, 1});
        // Edge cases in sections 3 and 7
        example("one node", new int[] {7}, new int[] {7});
        example("equal values", new int[] {3, 3, 1}, new int[] {1, 3, 3});
        // Constraint extremes
        check("n = 5000", range(5000));
        check("n = 5000, all equal", filled(5000, -5000));
        check("value limits", new int[] {-5000, 5000, 0, 5000, -5000});
        // Every small length, then random lists (small ranges make equal values frequent)
        for (int n = 0; n <= 50; n++) {
            check("length " + n, range(n));
        }
        Random random = new Random(20261222L);
        for (int t = 0; t < 2000; t++) {
            boolean wide = t % 2 == 0;
            check("random " + t, random(random, random.nextInt(60), wide ? -5000 : -2, wide ? 5000 : 2));
        }
        check("random, n = 5000", random(random, 5000, -5000, 5000));

        mustReject("5001 nodes", () -> check("bad", new int[5001]));
        mustReject("value 5001", () -> check("bad", new int[] {5001}));
        mustReject("value -5001", () -> check("bad", new int[] {-5001}));
        System.out.println("PASS " + cases + " cases");
    }
}
