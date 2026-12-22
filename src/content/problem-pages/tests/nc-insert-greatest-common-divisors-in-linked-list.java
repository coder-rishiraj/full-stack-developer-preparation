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
 * Tests for every "class Solution" on the Insert Greatest Common Divisors page (run by
 * `npm run problems:verify`). Trying every candidate costs at most about 5 * 10^6 tries on the worst
 * full-size list (1000, 999, 1000, ...), so that case runs on every approach, but only once.
 * Values are checked against a reference that searches divisors upwards. The in-place approaches must
 * keep every original node in its place. Approach 1 builds a new list on purpose: it is recognised by
 * its helper method "append", and for it the test checks instead that the input is unchanged.
 */
class Tests {
    static int cases = 0;
    public static void main(String[] args) {
        // Examples in section 1; the first is also every dry run in section 4
        check(new int[] {18, 6, 10, 3}, new int[] {18, 6, 6, 2, 10, 1, 3});
        check(new int[] {7}, new int[] {7});

        // Edge cases from sections 3 and 7
        check(new int[] {6, 6}, new int[] {6, 6, 6});
        check(new int[] {5, 8}, new int[] {5, 1, 8});
        check(new int[] {3, 12}, new int[] {3, 3, 12});
        check(new int[] {18, 6}, new int[] {18, 6, 6});
        check(new int[] {1, 1000}, new int[] {1, 1, 1000});
        check(new int[] {1000, 1000}, new int[] {1000, 1000, 1000});
        check(new int[] {1000, 999}, new int[] {1000, 1, 999});
        check(new int[] {610, 987, 610}, new int[] {610, 1, 987, 1, 610});   // most Euclid steps
        check(new int[] {1}, new int[] {1});

        // Largest lists: slowest for trying candidates, most Euclid steps, all equal
        int[] slow = new int[5000];
        int[] fibonacci = new int[5000];
        for (int i = 0; i < 5000; i++) {
            slow[i] = 1000 - i % 2;
            fibonacci[i] = i % 2 == 0 ? 610 : 987;
        }
        check(slow, reference(slow));
        check(fibonacci, reference(fibonacci));
        check(filled(5000, 1000), filled(9999, 1000));

        Random random = new Random(20261222L);
        for (int t = 0; t < 1500; t++) {
            int[] a = new int[1 + random.nextInt(12)];
            int max = t % 3 == 0 ? 1000 : t % 3 == 1 ? 60 : 12;
            for (int i = 0; i < a.length; i++) {
                a[i] = 1 + random.nextInt(max);
            }
            check(a, reference(a));
        }

        expectRejected(() -> check(new int[] {}, new int[] {}), "empty list");
        expectRejected(() -> check(new int[] {0, 5}, new int[] {0, 5, 5}), "value 0");
        expectRejected(() -> check(new int[] {1001}, new int[] {1001}), "value above 1000");
        expectRejected(() -> check(filled(5001, 1), filled(10_001, 1)), "5001 nodes");
        System.out.println("PASS " + cases + " cases");
    }

    /** Independent of the page: search upwards and remember the last common divisor. */
    static int[] reference(int[] a) {
        int[] out = new int[2 * a.length - 1];
        for (int i = 0; i < a.length; i++) {
            out[2 * i] = a[i];
            if (i + 1 < a.length) {
                int best = 1;
                for (int d = 2; d <= a[i]; d++) {
                    if (a[i] % d == 0 && a[i + 1] % d == 0) best = d;
                }
                out[2 * i + 1] = best;
            }
        }
        return out;
    }

    /** Approach 1 builds a new list; its helper is called append. */
    static boolean buildsNewList() {
        for (java.lang.reflect.Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("append")) return true;
        }
        return false;
    }

    static void check(int[] a, int[] expected) {
        if (a.length < 1 || a.length > 5000) throw new IllegalStateException("bad test case: length");
        for (int v : a) {
            if (v < 1 || v > 1000) throw new IllegalStateException("bad test case: value out of range");
        }
        String label = label(a);
        ListNode head = build(a);
        List<ListNode> originals = nodes(head, a.length, label);
        List<ListNode> got = nodes(new Solution().insertGreatestCommonDivisors(head), 2 * a.length - 1, label);
        if (!Arrays.equals(expected, values(got))) {
            throw new AssertionError(label + ": expected " + label(expected) + " but got " + label(values(got)));
        }
        if (buildsNewList()) {
            if (!Arrays.equals(a, values(nodes(head, a.length, label)))) {
                throw new AssertionError(label + ": the input list was changed");
            }
        } else {
            for (int i = 0; i < a.length; i++) {
                if (got.get(2 * i) != originals.get(i)) {
                    throw new AssertionError(label + ": original node " + i + " is not in its place");
                }
            }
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
