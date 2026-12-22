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
 * Tests for every "class Solution" on the Merge Two Sorted Lists page (run by `npm run problems:verify`).
 * Every approach is fast at the limits (at most 100 nodes), so all cases run on all of them.
 * Each case checks the values against a counting reference, and node identity: the answer must
 * consist of the original nodes, each exactly once, with unchanged values. It also checks what the
 * page says about ties: equal nodes keep their order, list1's first.
 */
class Tests {
    static int cases = 0;
    public static void main(String[] args) {
        // Examples in section 1; the first is also every dry run in section 4
        check(new int[] {1, 2, 4}, new int[] {1, 3, 4}, new int[] {1, 1, 2, 3, 4, 4});
        check(new int[] {}, new int[] {}, new int[] {});
        check(new int[] {}, new int[] {0}, new int[] {0});

        // Edge cases from sections 3 and 7, and inputs of sections 6 and 11
        check(new int[] {0}, new int[] {}, new int[] {0});
        check(new int[] {1, 2, 3}, new int[] {4, 5, 6}, new int[] {1, 2, 3, 4, 5, 6});
        check(new int[] {4, 5, 6}, new int[] {1, 2, 3}, new int[] {1, 2, 3, 4, 5, 6});
        check(new int[] {2, 2}, new int[] {2, 2}, new int[] {2, 2, 2, 2});
        check(new int[] {5}, new int[] {1, 2, 4}, new int[] {1, 2, 4, 5});
        check(new int[] {-100, 100}, new int[] {-100, 0, 100}, new int[] {-100, -100, 0, 100, 100});
        check(new int[] {1, 3, 5}, new int[] {2, 4, 6}, new int[] {1, 2, 3, 4, 5, 6});

        // Largest input: 50 + 50 nodes, alternating (deepest recursion), all equal, one side empty
        int[] even = new int[50];
        int[] odd = new int[50];
        for (int i = 0; i < 50; i++) {
            even[i] = 2 * i - 100;
            odd[i] = 2 * i - 99;
        }
        check(even, odd, reference(even, odd));
        check(odd, even, reference(odd, even));
        check(filled(50, 100), filled(50, -100), reference(filled(50, 100), filled(50, -100)));
        check(filled(50, 7), filled(50, 7), filled(100, 7));
        check(even, new int[0], even);

        Random random = new Random(20261222L);
        for (int t = 0; t < 4000; t++) {
            int range = t % 2 == 0 ? 3 : 100;            // small ranges give many ties
            int[] a = sorted(random, random.nextInt(t < 2000 ? 6 : 51), range);
            int[] b = sorted(random, random.nextInt(t < 2000 ? 6 : 51), range);
            check(a, b, reference(a, b));
        }

        // The guard must reject what the statement excludes
        expectRejected(() -> check(new int[] {2, 1}, new int[] {}, new int[] {1, 2}), "unsorted list");
        expectRejected(() -> check(filled(51, 1), new int[] {}, filled(51, 1)), "51 nodes");
        expectRejected(() -> check(new int[] {101}, new int[] {}, new int[] {101}), "value above 100");
        System.out.println("PASS " + cases + " cases");
    }

    static int[] sorted(Random random, int n, int range) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = random.nextInt(2 * range + 1) - range;
        }
        Arrays.sort(a);
        return a;
    }

    /** Independent of merging: count every value, then write the values out in order. */
    static int[] reference(int[] a, int[] b) {
        int[] count = new int[201];
        for (int v : a) count[v + 100]++;
        for (int v : b) count[v + 100]++;
        int[] out = new int[a.length + b.length];
        int k = 0;
        for (int v = 0; v <= 200; v++) {
            for (int c = 0; c < count[v]; c++) out[k++] = v - 100;
        }
        return out;
    }

    static void guard(int[] a) {
        if (a.length > 50) throw new IllegalStateException("bad test case: more than 50 nodes");
        for (int i = 0; i < a.length; i++) {
            if (a[i] < -100 || a[i] > 100) throw new IllegalStateException("bad test case: value out of range");
            if (i > 0 && a[i - 1] > a[i]) throw new IllegalStateException("bad test case: list not sorted");
        }
    }

    static void check(int[] a, int[] b, int[] expected) {
        guard(a);
        guard(b);
        String label = label(a, b);
        ListNode list1 = build(a);
        ListNode list2 = build(b);
        List<ListNode> originals = nodes(list1, 50, label);
        originals.addAll(nodes(list2, 50, label));

        List<ListNode> got = nodes(new Solution().mergeTwoLists(list1, list2), originals.size(), label);
        if (!Arrays.equals(expected, values(got))) {
            throw new AssertionError(label + ": expected " + Arrays.toString(expected) + " but got " + Arrays.toString(values(got)));
        }
        int previous = -1;
        for (int i = 0; i < got.size(); i++) {
            int index = -1;
            for (int j = 0; j < originals.size(); j++) {
                if (originals.get(j) == got.get(i)) index = j;
            }
            if (index < 0) throw new AssertionError(label + ": the answer contains a node that is not an original one");
            int original = index < a.length ? a[index] : b[index - a.length];
            if (original != got.get(i).val) throw new AssertionError(label + ": a node's value was changed");
            if (i > 0 && got.get(i - 1).val == got.get(i).val && previous > index) {
                throw new AssertionError(label + ": equal nodes changed their order");
            }
            previous = index;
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
