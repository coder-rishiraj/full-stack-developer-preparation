import java.math.BigInteger;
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
 * Tests for every "class Solution" on the Add Two Numbers page (run by `npm run problems:verify`).
 * Every approach is fast at the limits. Approach 1 (recognised by its helper "toLong") is wrong for
 * numbers with more than 18 digits by design: such cases are skipped for it, and the two wrong outputs
 * quoted on the page are checked instead. The alternative (recognised by its helper "addInto") may
 * change its inputs; for all others the test checks that both inputs stay as they were.
 */
class Tests {
    static int cases = 0;
    public static void main(String[] args) {
        // Examples in section 1; the first is also the dry run of every approach
        check(new int[] {2, 4, 3}, new int[] {5, 6, 4}, new int[] {7, 0, 8});
        check(new int[] {0}, new int[] {0}, new int[] {0});
        check(filled(7, 9), filled(4, 9), new int[] {8, 9, 9, 9, 0, 0, 0, 1});

        // Other dry runs, edge cases from sections 3 and 7, inputs of section 11
        check(new int[] {9, 9, 9}, new int[] {1}, new int[] {0, 0, 0, 1});
        check(new int[] {5}, new int[] {5, 9, 1}, new int[] {0, 0, 2});
        check(new int[] {1}, new int[] {9, 9}, new int[] {0, 0, 1});
        check(new int[] {5}, new int[] {5}, new int[] {0, 1});
        check(new int[] {0}, new int[] {7, 3}, new int[] {7, 3});
        check(new int[] {7, 3}, new int[] {0}, new int[] {7, 3});
        check(new int[] {0, 1}, new int[] {0, 2}, new int[] {0, 3});
        check(new int[] {1, 2, 3}, new int[] {4}, new int[] {5, 2, 3});

        // The limits of int and long, and of the constraints
        check(filled(10, 9), new int[] {1}, reference(filled(10, 9), new int[] {1}));
        check(filled(18, 9), filled(18, 9), reference(filled(18, 9), filled(18, 9)));
        check(filled(19, 9), new int[] {1}, reference(filled(19, 9), new int[] {1}));
        check(filled(20, 9), new int[] {1}, reference(filled(20, 9), new int[] {1}));
        int[] big = filled(101, 9);                       // 100 nines twice: 8, then 99 nines, then 1
        big[0] = 8;
        big[100] = 1;
        check(filled(100, 9), filled(100, 9), big);
        check(filled(100, 9), new int[] {1}, reference(filled(100, 9), new int[] {1}));
        check(new int[] {1}, filled(100, 9), reference(new int[] {1}, filled(100, 9)));

        Random random = new Random(20261222L);
        for (int t = 0; t < 4000; t++) {
            int max = t < 2000 ? 5 : t < 3000 ? 18 : 100;
            int[] a = number(random, 1 + random.nextInt(max));
            int[] b = number(random, 1 + random.nextInt(max));
            check(a, b, reference(a, b));
        }

        if (hasMethod("toLong")) {
            overflow(filled(20, 9), new int[] {1}, "[0, 2, 9, 1, 4, 2, 2, 5, 4, 1, 3, 6, 9, 7, 2, 6, 6, 7, 7]");
            overflow(filled(100, 9), filled(100, 9), "[-2]");
        }
        if (hasMethod("addInto")) {
            ListNode same = build(new int[] {5, 9, 1});   // the same object twice: 195 + 195 = 390
            List<ListNode> doubled = nodes(new Solution().addTwoNumbers(same, same), 4, "same list twice");
            if (!Arrays.equals(new int[] {0, 9, 3}, values(doubled))) throw new AssertionError("same list twice");
        }

        expectRejected(() -> check(new int[] {}, new int[] {1}, new int[] {1}), "empty list");
        expectRejected(() -> check(new int[] {1, 0}, new int[] {1}, new int[] {2, 0}), "leading zero");
        expectRejected(() -> check(new int[] {10}, new int[] {1}, new int[] {1, 1}), "not a digit");
        expectRejected(() -> check(filled(101, 9), new int[] {1}, new int[] {}), "101 nodes");
        System.out.println("PASS " + cases + " cases");
    }

    /** Random digits (many nines, so carries are long) without a leading zero. */
    static int[] number(Random random, int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = random.nextInt(3) == 0 ? 9 : random.nextInt(10);
        }
        if (n > 1 && a[n - 1] == 0) a[n - 1] = 1;
        return a;
    }

    /** Independent of a carry loop: Horner's rule on BigInteger, then repeated division by ten. */
    static int[] reference(int[] a, int[] b) {
        BigInteger sum = value(a).add(value(b));
        int[] out = new int[sum.toString().length()];
        for (int i = 0; i < out.length; i++) {
            BigInteger[] qr = sum.divideAndRemainder(BigInteger.TEN);
            out[i] = qr[1].intValue();
            sum = qr[0];
        }
        return out;
    }

    static BigInteger value(int[] digits) {
        BigInteger v = BigInteger.ZERO;
        for (int i = digits.length - 1; i >= 0; i--) {
            v = v.multiply(BigInteger.TEN).add(BigInteger.valueOf(digits[i]));
        }
        return v;
    }

    static boolean hasMethod(String name) {
        for (java.lang.reflect.Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    static void overflow(int[] a, int[] b, String claimed) {
        String got = Arrays.toString(values(nodes(new Solution().addTwoNumbers(build(a), build(b)), 30, "overflow")));
        if (!got.equals(claimed)) throw new AssertionError("the page quotes " + claimed + " but the code prints " + got);
    }

    static void guard(int[] a) {
        if (a.length < 1 || a.length > 100) throw new IllegalStateException("bad test case: length");
        for (int d : a) {
            if (d < 0 || d > 9) throw new IllegalStateException("bad test case: not a digit");
        }
        if (a.length > 1 && a[a.length - 1] == 0) throw new IllegalStateException("bad test case: leading zero");
    }

    static void check(int[] a, int[] b, int[] expected) {
        guard(a);
        guard(b);
        if (hasMethod("toLong") && Math.max(a.length, b.length) > 18) return;
        String label = label(a, b);
        ListNode l1 = build(a);
        ListNode l2 = build(b);
        List<ListNode> before1 = nodes(l1, 100, label);
        List<ListNode> before2 = nodes(l2, 100, label);
        List<ListNode> got = nodes(new Solution().addTwoNumbers(l1, l2), 101, label);
        if (!Arrays.equals(expected, values(got))) {
            throw new AssertionError(label + ": expected " + Arrays.toString(expected) + " but got " + Arrays.toString(values(got)));
        }
        if (hasMethod("addInto")) {
            int fresh = 0;                                // the page promises at most one new node
            for (ListNode n : got) {
                if (!before1.contains(n) && !before2.contains(n)) fresh++;
            }
            if (fresh > 1) throw new AssertionError(label + ": " + fresh + " new nodes");
        } else if (!nodes(l1, 100, label).equals(before1) || !nodes(l2, 100, label).equals(before2)
                || !Arrays.equals(a, values(before1)) || !Arrays.equals(b, values(before2))) {
            throw new AssertionError(label + ": an input list was changed");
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
