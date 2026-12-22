import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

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
 * Tests for every "class Solution" on the Remove Nth Node From End page (run by
 * `npm run problems:verify`). Lists have at most 30 nodes, so every approach runs every case, including
 * all pairs (sz, n) the constraints allow. The answer must consist of the original nodes in the original
 * order without the removed one, with unchanged values.
 */
class Tests {
    static int cases = 0;
    public static void main(String[] args) {
        // Examples in section 1; the first is also every dry run in section 4
        check(new int[] {1, 2, 3, 4, 5}, 2, new int[] {1, 2, 3, 5});
        check(new int[] {1}, 1, new int[] {});
        check(new int[] {1, 2}, 1, new int[] {1});

        // Edge cases from sections 3 and 7
        check(new int[] {1, 2}, 2, new int[] {2});
        check(new int[] {1, 2, 3, 4, 5}, 5, new int[] {2, 3, 4, 5});
        check(new int[] {1, 2, 3, 4, 5}, 1, new int[] {1, 2, 3, 4});
        check(new int[] {7, 7, 7}, 2, new int[] {7, 7});
        check(new int[] {0, 100}, 1, new int[] {0});

        // Every allowed pair of length and n, with distinct and with random values
        Random random = new Random(20261222L);
        for (int sz = 1; sz <= 30; sz++) {
            for (int n = 1; n <= sz; n++) {
                int[] distinct = new int[sz];
                int[] any = new int[sz];
                for (int i = 0; i < sz; i++) {
                    distinct[i] = i + 1;
                    any[i] = random.nextInt(n % 2 == 0 ? 3 : 101);
                }
                check(distinct, n, reference(distinct, n));
                check(any, n, reference(any, n));
            }
        }

        // One object used for two calls: no state may survive (the recursive version has a field)
        Solution twice = new Solution();
        twice.removeNthFromEnd(build(new int[] {1, 2, 3}), 3);
        if (!Arrays.equals(new int[] {1, 3}, values(nodes(twice.removeNthFromEnd(build(new int[] {1, 2, 3}), 2), 2, "second call")))) {
            throw new AssertionError("the second call on the same object is wrong");
        }

        expectRejected(() -> check(new int[] {}, 1, new int[] {}), "empty list");
        expectRejected(() -> check(new int[] {1}, 2, new int[] {1}), "n larger than the list");
        expectRejected(() -> check(new int[] {1}, 0, new int[] {1}), "n = 0");
        expectRejected(() -> check(filled(31, 1), 1, filled(30, 1)), "31 nodes");
        System.out.println("PASS " + cases + " cases");
    }

    /** Independent of links: leave out one array element. */
    static int[] reference(int[] a, int n) {
        int[] out = new int[a.length - 1];
        for (int i = 0, k = 0; i < a.length; i++) {
            if (a.length - i != n) out[k++] = a[i];
        }
        return out;
    }

    static void check(int[] a, int n, int[] expected) {
        if (a.length < 1 || a.length > 30) throw new IllegalStateException("bad test case: length");
        if (n < 1 || n > a.length) throw new IllegalStateException("bad test case: n out of range");
        for (int v : a) {
            if (v < 0 || v > 100) throw new IllegalStateException("bad test case: value out of range");
        }
        String label = label(a) + " n = " + n;
        ListNode head = build(a);
        List<ListNode> remaining = nodes(head, 30, label);
        remaining.remove(a.length - n);
        List<ListNode> got = nodes(new Solution().removeNthFromEnd(head, n), a.length, label);
        if (!Arrays.equals(expected, values(got))) {
            throw new AssertionError(label + ": expected " + Arrays.toString(expected) + " but got " + Arrays.toString(values(got)));
        }
        if (!got.equals(remaining)) {                     // ListNode has no equals: this compares identity
            throw new AssertionError(label + ": the answer is not made of the original nodes in order");
        }
        cases++;
    }

    static ListNode build(int[] values) {
        ListNode head = null;
        for (int i = values.length - 1; i >= 0; i--) {
            head = new ListNode(values[i], head);
        }
        return head;
    }

    /** The nodes of a list in order. Fails if there are more than limit, which means a cycle or extra nodes. */
    static List<ListNode> nodes(ListNode head, int limit, String label) {
        List<ListNode> out = new ArrayList<>();
        for (ListNode n = head; n != null; n = n.next) {
            if (out.size() == limit) {
                throw new AssertionError(label + ": more than " + limit + " nodes, or a cycle");
            }
            out.add(n);
        }
        return out;
    }

    static int[] values(List<ListNode> nodes) {
        int[] out = new int[nodes.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = nodes.get(i).val;
        }
        return out;
    }

    static String label(int[]... inputs) {
        StringBuilder sb = new StringBuilder();
        for (int[] a : inputs) {
            sb.append(a.length > 20 ? "(" + a.length + " nodes)" : Arrays.toString(a)).append(' ');
        }
        return sb.toString().trim();
    }

    static void expectRejected(Runnable badCase, String why) {
        try {
            badCase.run();
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted an invalid case: " + why);
    }

    static int[] filled(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }
}
