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
 * Tests for every "class Solution" on the Reverse Linked List II page (run by `npm run problems:verify`).
 * The expected order comes from index arithmetic on an array, never from links.
 * Checked on every case: the values, the node objects, unchanged values, and that the list ends.
 *
 * Slow rungs: none. Every rung is O(n) and n is at most 500.
 */
class Tests {
    static int cases = 0;

    /** True for the rung that copies values between nodes (it has a helper named overwriteValues). */
    static final boolean MOVES_VALUES = Arrays.stream(Solution.class.getDeclaredMethods())
            .anyMatch(m -> m.getName().equals("overwriteValues"));

    static void guard(String label, int[] values, int left, int right) {
        int n = values.length;
        if (n < 1 || n > 500) {
            throw new IllegalStateException(label + ": bad test case, n = " + n);
        }
        if (left < 1 || right < left || right > n) {
            throw new IllegalStateException(label + ": bad test case, left = " + left + ", right = " + right);
        }
        for (int v : values) {
            if (v < -500 || v > 500) {
                throw new IllegalStateException(label + ": bad test case, value " + v);
            }
        }
    }

    /** Position p (1-based) inside [left, right] receives the node from position left + right - p. */
    static int[] expectedOrder(int n, int left, int right) {
        int[] order = new int[n];
        for (int p = 1; p <= n; p++) {
            order[p - 1] = (p < left || p > right ? p : left + right - p) - 1;
        }
        return order;
    }

    static void check(String label, int[] values, int left, int right) {
        guard(label, values, left, right);
        ListNode[] nodes = build(values);
        ListNode result = new Solution().reverseBetween(nodes[0], left, right);
        verify(label, nodes, values, expectedOrder(values.length, left, right), result);
    }

    /** A hand-written expected answer, which must agree with the brute force as well. */
    static void example(String label, int[] values, int left, int right, int[] expected) {
        int[] order = expectedOrder(values.length, left, right);
        if (order.length != expected.length) {
            throw new IllegalStateException(label + ": bad expected answer");
        }
        for (int i = 0; i < order.length; i++) {
            if (values[order[i]] != expected[i]) {
                throw new IllegalStateException(label + ": bad expected answer at place " + i);
            }
        }
        check(label, values, left, right);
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
        int[] five = {1, 2, 3, 4, 5};
        // Section 1; example 1 is also every dry run
        example("example 1", five, 2, 4, new int[] {1, 4, 3, 2, 5});
        example("example 2", new int[] {5}, 1, 1, new int[] {5});
        // Edge cases in sections 3 and 7
        example("left = 1", five, 1, 3, new int[] {3, 2, 1, 4, 5});
        example("right = n", five, 3, 5, new int[] {1, 2, 5, 4, 3});
        example("whole list", new int[] {1, 2, 3}, 1, 3, new int[] {3, 2, 1});
        example("left = right", new int[] {1, 2, 3}, 2, 2, new int[] {1, 2, 3});
        // Inputs used in sections 9 and 11
        example("two neighbours", five, 2, 3, new int[] {1, 3, 2, 4, 5});
        example("right = n, longer", five, 2, 5, new int[] {1, 5, 4, 3, 2});
        // Every (left, right) for every length up to 12
        for (int n = 1; n <= 12; n++) {
            for (int left = 1; left <= n; left++) {
                for (int right = left; right <= n; right++) {
                    check("n = " + n + ", " + left + ".." + right, range(n), left, right);
                }
            }
        }
        // Constraint extremes
        check("n = 500, whole list", range(500), 1, 500);
        check("n = 500, inside", range(500), 2, 499);
        check("n = 500, last node", range(500), 500, 500);
        check("n = 500, last two", range(500), 499, 500);
        check("n = 500, all equal", filled(500, -500), 100, 400);
        check("value limits", new int[] {-500, 500, 0, 500, -500}, 1, 4);

        Random random = new Random(20261222L);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(t % 50 == 0 ? 500 : 30);
            int a = 1 + random.nextInt(n);
            int b = 1 + random.nextInt(n);
            boolean wide = t % 2 == 0;
            check("random " + t, random(random, n, wide ? -500 : -1, wide ? 500 : 1), Math.min(a, b), Math.max(a, b));
        }

        mustReject("empty list", () -> check("bad", new int[] {}, 1, 1));
        mustReject("501 nodes", () -> check("bad", new int[501], 1, 1));
        mustReject("left = 0", () -> check("bad", five, 0, 2));
        mustReject("left > right", () -> check("bad", five, 3, 2));
        mustReject("right > n", () -> check("bad", five, 2, 6));
        mustReject("value 501", () -> check("bad", new int[] {501}, 1, 1));
        System.out.println("PASS " + cases + " cases");
    }
}
