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
 * Tests for every "class Solution" on the Reverse Nodes In K Group page (run by `npm run problems:verify`).
 * The expected order comes from index arithmetic on an array, never from links.
 * Checked on every case: the values, the node objects, unchanged values, and that the list ends.
 *
 * Slow rungs: none. Every rung is O(n), so all run at n = 5000. With k = 1 the recursion really makes 5001 nested calls.
 * The rung that rewrites values breaks the statement, so its nodes are checked for staying in place instead.
 */
class Tests {
    static int cases = 0;

    /** True for the rung that copies values between nodes (it has a helper named overwriteValues). */
    static final boolean MOVES_VALUES = Arrays.stream(Solution.class.getDeclaredMethods())
            .anyMatch(m -> m.getName().equals("overwriteValues"));

    static void guard(String label, int[] values, int k) {
        int n = values.length;
        if (n < 1 || n > 5000 || k < 1 || k > n) {
            throw new IllegalStateException(label + ": bad test case, n = " + n + ", k = " + k);
        }
        for (int v : values) {
            if (v < 0 || v > 1000) {
                throw new IllegalStateException(label + ": bad test case, value " + v);
            }
        }
    }

    /** Index i of a full group receives the node mirrored inside that group; the rest stay. */
    static int[] expectedOrder(int n, int k) {
        int[] order = new int[n];
        for (int i = 0; i < n; i++) {
            int start = i / k * k;
            order[i] = start + k <= n ? start + k - 1 - (i - start) : i;
        }
        return order;
    }

    static void check(String label, int[] values, int k) {
        guard(label, values, k);
        ListNode[] nodes = build(values);
        ListNode result = new Solution().reverseKGroup(nodes[0], k);
        verify(label, nodes, values, expectedOrder(values.length, k), result);
    }

    /** A hand-written expected answer, which must agree with the brute force as well. */
    static void example(String label, int[] values, int k, int[] expected) {
        int[] order = expectedOrder(values.length, k);
        if (order.length != expected.length) {
            throw new IllegalStateException(label + ": bad expected answer");
        }
        for (int i = 0; i < order.length; i++) {
            if (values[order[i]] != expected[i]) {
                throw new IllegalStateException(label + ": bad expected answer at place " + i);
            }
        }
        check(label, values, k);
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

    /** 0, 1, …, 1000, 0, 1, …: long lists whose values stay inside the limits. */
    static int[] repeating(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = i % 1001;
        }
        return a;
    }

    public static void main(String[] args) {
        int[] five = {1, 2, 3, 4, 5};
        // Section 1; example 1 is also every dry run
        example("example 1", five, 2, new int[] {2, 1, 4, 3, 5});
        example("example 2", five, 3, new int[] {3, 2, 1, 4, 5});
        // Edge cases in sections 3 and 7
        example("no leftover", new int[] {1, 2, 3, 4}, 2, new int[] {2, 1, 4, 3});
        example("k = n", new int[] {1, 2, 3}, 3, new int[] {3, 2, 1});
        example("k = 1", new int[] {1, 2, 3}, 1, new int[] {1, 2, 3});
        example("one node", new int[] {7}, 1, new int[] {7});
        // Every k for every length up to 40
        for (int n = 1; n <= 40; n++) {
            for (int k = 1; k <= n; k++) {
                check("n = " + n + ", k = " + k, range(n), k);
            }
        }
        // Constraint extremes
        for (int k : new int[] {1, 2, 3, 7, 2500, 2501, 4999, 5000}) {
            check("n = 5000, k = " + k, repeating(5000), k);
        }
        check("n = 5000, all equal", filled(5000, 1000), 3);
        check("value limits", new int[] {0, 1000, 1000, 0, 0}, 2);

        Random random = new Random(20261222L);
        for (int t = 0; t < 2000; t++) {
            int n = 1 + random.nextInt(60);
            check("random " + t, random(random, n, 0, t % 2 == 0 ? 1000 : 2), 1 + random.nextInt(n));
        }
        for (int t = 0; t < 30; t++) {
            int n = 4000 + random.nextInt(1001);
            check("random long " + t, random(random, n, 0, 1000), 1 + random.nextInt(t % 2 == 0 ? 10 : n));
        }

        mustReject("empty list", () -> check("bad", new int[] {}, 1));
        mustReject("k = 0", () -> check("bad", five, 0));
        mustReject("k > n", () -> check("bad", five, 6));
        mustReject("5001 nodes", () -> check("bad", new int[5001], 2));
        mustReject("value 1001", () -> check("bad", new int[] {1001}, 1));
        mustReject("value -1", () -> check("bad", new int[] {-1}, 1));
        System.out.println("PASS " + cases + " cases");
    }
}
