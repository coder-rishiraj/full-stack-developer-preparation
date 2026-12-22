import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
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
 * Tests for every "class Solution" on the Merge K Sorted Lists page (run by `npm run problems:verify`).
 *
 * The expected values come from counting how often each value occurs, which is independent of merging and of
 * comparisons. Each case also checks that the answer consists of the original nodes, each exactly once, with
 * unchanged values, and that the list ends.
 *
 * No rung needs smaller inputs: the slowest ones (compare all heads, merge one after another) take at most
 * about 10^8 simple steps on the largest legal input, which is k = 10^4 lists with one node each.
 */
class Tests {
    static final int LIMIT = 10_000;            // for k, for the total number of nodes, and for |value|
    static int cases = 0;

    public static void main(String[] args) {
        // Section 1: official examples; the first one is also every dry run
        check(new int[][] {{1, 4, 5}, {1, 3, 4}, {2, 6}}, 1, 1, 2, 3, 4, 4, 5, 6);
        check(new int[][] {});
        check(new int[][] {{}});

        // Edge cases from sections 3 and 7
        check(new int[][] {{}, {}, {}});
        check(new int[][] {{}, {1, 3}, {}, {2}}, 1, 2, 3);
        check(new int[][] {{2, 5, 9}}, 2, 5, 9);
        check(new int[][] {{2, 2}, {2}, {2, 2}}, 2, 2, 2, 2, 2);
        check(new int[][] {{4, 5}, {-3, -1}, {0}}, -3, -1, 0, 4, 5);
        check(new int[][] {{1, 2, 3, 4}, {9}}, 1, 2, 3, 4, 9);
        check(new int[][] {{-10_000, 10_000}, {-10_000, 0, 10_000}}, -10_000, -10_000, 0, 10_000, 10_000);
        // Five lists, the picture in approach 5
        check(new int[][] {{7}, {3}, {9}, {1}, {5}}, 1, 3, 5, 7, 9);

        // The guard
        mustReject("unsorted list", () -> check(new int[][] {{2, 1}}, 1, 2));
        mustReject("501 nodes in one list", () -> check(new int[][] {new int[501]}, new int[501]));
        mustReject("value above 10^4", () -> check(new int[][] {{10_001}}, 10_001));
        mustReject("more than 10^4 lists", () -> check(new int[LIMIT + 1][0]));
        mustReject("more than 10^4 nodes", () -> check(new int[21][500], new int[10_500]));

        // Constraint extremes: k = 10^4 lists with one node, ascending, descending, all equal; all empty
        int[][] up = new int[LIMIT][1];
        int[][] down = new int[LIMIT][1];
        int[][] same = new int[LIMIT][1];
        for (int i = 0; i < LIMIT; i++) {
            up[i][0] = i - 5_000;
            down[i][0] = 5_000 - i;
        }
        check(up, count(up));
        check(down, count(down));
        check(same, count(same));
        check(new int[LIMIT][0]);
        // 20 lists with 500 nodes, interleaved and one after another
        int[][] woven = new int[20][500];
        int[][] blocks = new int[20][500];
        for (int i = 0; i < 20; i++) {
            for (int j = 0; j < 500; j++) {
                woven[i][j] = 20 * j + i - 5_000;
                blocks[i][j] = 500 * (19 - i) + j;
            }
        }
        check(woven, count(woven));
        check(blocks, count(blocks));

        Random random = new Random(20261222L);
        for (int t = 0; t < 4_000; t++) {
            boolean big = t % 400 == 0;
            int k = random.nextInt(big ? 200 : 9);
            int range = t % 2 == 0 ? 4 : LIMIT;         // small ranges give many ties
            int[][] lists = new int[k][];
            for (int i = 0; i < k; i++) {
                lists[i] = new int[random.nextInt(big ? 50 : 6)];
                for (int j = 0; j < lists[i].length; j++) {
                    lists[i][j] = random.nextInt(2 * range + 1) - range;
                }
                Arrays.sort(lists[i]);
            }
            check(lists, count(lists));
        }
        System.out.println("PASS " + cases + " cases");
    }

    /** Independent of merging: count every value, then write the values out in order. */
    static int[] count(int[][] lists) {
        int[] times = new int[2 * LIMIT + 1];
        int total = 0;
        for (int[] list : lists) {
            for (int v : list) {
                times[v + LIMIT]++;
                total++;
            }
        }
        int[] out = new int[total];
        int n = 0;
        for (int v = 0; v < times.length; v++) {
            for (int c = 0; c < times[v]; c++) {
                out[n++] = v - LIMIT;
            }
        }
        return out;
    }

    static void guard(int[][] lists) {
        if (lists.length > LIMIT) throw new IllegalStateException("bad test case: too many lists");
        int total = 0;
        for (int[] list : lists) {
            total += list.length;
            if (list.length > 500) throw new IllegalStateException("bad test case: more than 500 nodes in a list");
            for (int j = 0; j < list.length; j++) {
                if (Math.abs(list[j]) > LIMIT) throw new IllegalStateException("bad test case: value out of range");
                if (j > 0 && list[j - 1] > list[j]) throw new IllegalStateException("bad test case: list not sorted");
            }
        }
        if (total > LIMIT) throw new IllegalStateException("bad test case: more than 10^4 nodes");
    }

    static void check(int[][] values, int... expected) {
        guard(values);
        if (!Arrays.equals(expected, count(values))) {
            throw new IllegalStateException("bad test case: wrong expectation");
        }
        String label = values.length > 9 ? values.length + " lists" : Arrays.deepToString(values);
        ListNode[] lists = new ListNode[values.length];
        Map<ListNode, Integer> originals = new IdentityHashMap<>();
        for (int i = 0; i < values.length; i++) {
            for (int j = values[i].length - 1; j >= 0; j--) {
                lists[i] = new ListNode(values[i][j], lists[i]);
                originals.put(lists[i], values[i][j]);
            }
        }
        ListNode node = new Solution().mergeKLists(lists);
        for (int i = 0; i < expected.length; i++) {
            if (node == null) throw new AssertionError(label + ": the answer ends after " + i + " nodes");
            if (node.val != expected[i]) {
                throw new AssertionError(label + ": position " + i + " expected " + expected[i] + " but got " + node.val);
            }
            Integer original = originals.remove(node);
            if (original == null) throw new AssertionError(label + ": a node is new or appears twice");
            if (original != node.val) throw new AssertionError(label + ": a node's value was changed");
            node = node.next;
        }
        if (node != null) throw new AssertionError(label + ": the answer has too many nodes, or a cycle");
        cases++;
    }

    static void mustReject(String label, Runnable badCase) {
        try {
            badCase.run();
        } catch (IllegalStateException expected) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid case: " + label);
    }
}
