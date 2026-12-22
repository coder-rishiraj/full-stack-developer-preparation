import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Copy List With Random Pointer page (run by `npm run problems:verify`).
 * A list is described by its values and, for each node, the index its random link points to (-1 for null).
 * That description is the expected answer: the copy must match it node by node. The checks compare node
 * objects: no node of the copy may be an original one, all links of the copy must stay inside the copy, and
 * after the call the original must have the same values, next links and random links as before.
 *
 * Slow approach: finding each random target by position takes at most about 10^6 steps at the largest size
 * (1000 nodes), so every approach runs every case.
 */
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

class Tests {
    static final int MAX_NODES = 1_000;
    static final int MAX_VALUE = 10_000;
    static int cases = 0;

    public static void main(String[] args) {
        // Examples in section 1
        check("example 1", new int[] {7, 13, 11, 10, 1}, new int[] {-1, 0, 4, 2, 0});
        check("example 2", new int[] {1, 2}, new int[] {1, 1});
        check("example 3", new int[] {3, 3, 3}, new int[] {-1, 0, -1});

        // The dry run of every approach: a forward, a backward, a self and an empty random link
        check("dry run", new int[] {7, 13, 11, 10}, new int[] {2, 0, 2, -1});

        // Edge cases from sections 3 and 7
        check("empty list", new int[] {}, new int[] {});
        check("one node, random null", new int[] {5}, new int[] {-1});
        check("one node, random to itself", new int[] {5}, new int[] {0});
        check("all random null", new int[] {1, 2, 3}, new int[] {-1, -1, -1});
        check("all random to one node", new int[] {1, 2, 3, 4}, new int[] {2, 2, 2, 2});
        check("random to the next node", new int[] {1, 2, 3}, new int[] {1, 2, -1});
        check("random links form a loop", new int[] {1, 2, 3}, new int[] {2, 0, 1});
        check("value limits", new int[] {-MAX_VALUE, MAX_VALUE, 0}, new int[] {1, 2, 0});

        // Constraint extremes: 1000 nodes
        int[] values = new int[MAX_NODES];
        int[] toLast = new int[MAX_NODES];
        int[] toFirst = new int[MAX_NODES];
        int[] toSelf = new int[MAX_NODES];
        int[] mirror = new int[MAX_NODES];
        for (int i = 0; i < MAX_NODES; i++) {
            values[i] = i % 2 == 0 ? MAX_VALUE - i : i - MAX_VALUE;
            toLast[i] = MAX_NODES - 1;
            toSelf[i] = i;
            mirror[i] = MAX_NODES - 1 - i;
        }
        check("1000 nodes, random to the last", values, toLast);
        check("1000 nodes, random to the first", values, toFirst);
        check("1000 nodes, random to itself", values, toSelf);
        check("1000 nodes, random to the mirror node", values, mirror);
        check("1000 equal values", new int[MAX_NODES], mirror);

        // Every random-link choice for up to 4 nodes, all values equal
        for (int n = 1; n <= 4; n++) {
            all(new int[n], 0);
        }

        // Random lists, few different values so that equal values are common
        Random random = new Random(20261222L);
        for (int t = 0; t < 3_000; t++) {
            int n = random.nextInt(t % 100 == 0 ? MAX_NODES + 1 : 40);
            int[] vals = new int[n];
            int[] targets = new int[n];
            for (int i = 0; i < n; i++) {
                vals[i] = random.nextInt(4) == 0 ? random.nextInt(2 * MAX_VALUE + 1) - MAX_VALUE : random.nextInt(4);
                targets[i] = random.nextInt(n + 1) - 1;
            }
            check("random " + t, vals, targets);
        }

        // The guard itself must reject invalid cases
        rejects("random index outside the list", new int[] {1, 2}, new int[] {0, 2});
        rejects("lengths differ", new int[] {1, 2}, new int[] {0});
        rejects("value out of range", new int[] {MAX_VALUE + 1}, new int[] {-1});
        rejects("too many nodes", new int[MAX_NODES + 1], new int[MAX_NODES + 1]);

        System.out.println("PASS " + cases + " cases");
    }

    static void check(String label, int[] values, int[] targets) {
        guard(label, values, targets);
        int n = values.length;
        Node[] nodes = new Node[n];
        Map<Node, Integer> original = new IdentityHashMap<>();
        for (int i = 0; i < n; i++) {
            nodes[i] = new Node(values[i]);
            original.put(nodes[i], i);
        }
        for (int i = 0; i < n; i++) {
            nodes[i].next = i + 1 < n ? nodes[i + 1] : null;
            nodes[i].random = targets[i] == -1 ? null : nodes[targets[i]];
        }

        Node copyHead = new Solution().copyRandomList(n == 0 ? null : nodes[0]);

        // Collect the copy first, so that links can be compared by position
        Node[] copies = new Node[n];
        Node c = copyHead;
        for (int i = 0; i < n; i++) {
            if (c == null) {
                throw new AssertionError(label + ": the copy ends after " + i + " nodes instead of " + n);
            }
            if (original.containsKey(c)) {
                throw new AssertionError(label + ": place " + i + " of the copy is an original node");
            }
            copies[i] = c;
            c = c.next;
        }
        if (c != null) {
            throw new AssertionError(label + ": the copy does not end after " + n + " nodes");
        }
        for (int i = 0; i < n; i++) {
            verify(label + ", copy", copies, i, values, targets);
            verify(label + ", original after the call", nodes, i, values, targets);
        }
        cases++;
    }

    /** list[i] must have the described value and links, and the links must lead to nodes of the same list. */
    static void verify(String label, Node[] list, int i, int[] values, int[] targets) {
        if (list[i].val != values[i]) {
            throw new AssertionError(label + ": node " + i + " has value " + list[i].val);
        }
        if (list[i].next != (i + 1 < list.length ? list[i + 1] : null)) {
            throw new AssertionError(label + ": node " + i + " has a wrong next link");
        }
        if (list[i].random != (targets[i] == -1 ? null : list[targets[i]])) {
            throw new AssertionError(label + ": node " + i + " has a wrong random link");
        }
    }

    static void all(int[] targets, int filled) {
        if (filled < targets.length) {
            for (int t = -1; t < targets.length; t++) {
                targets[filled] = t;
                all(targets, filled + 1);
            }
            return;
        }
        check("all links, n = " + targets.length, new int[targets.length], targets);
    }

    static void guard(String label, int[] values, int[] targets) {
        if (values.length > MAX_NODES || targets.length != values.length) {
            throw new IllegalStateException(label + ": bad test case, wrong lengths");
        }
        for (int i = 0; i < values.length; i++) {
            if (values[i] < -MAX_VALUE || values[i] > MAX_VALUE) {
                throw new IllegalStateException(label + ": bad test case, value " + values[i] + " out of range");
            }
            if (targets[i] < -1 || targets[i] >= values.length) {
                throw new IllegalStateException(label + ": bad test case, random index " + targets[i]);
            }
        }
    }

    static void rejects(String label, int[] values, int[] targets) {
        try {
            guard(label, values, targets);
        } catch (IllegalStateException e) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid case: " + label);
    }
}
