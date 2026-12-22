import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Permutations II page (run by `npm run problems:verify`).
 * The answer may come in any order, so it is compared as a set, and no list may appear twice.
 * The slowest approach builds all n! orders, at most 8! = 40,320, so every approach gets every case.
 * The expected answer comes from an independent method: insert the numbers one by one into every
 * gap of the shorter lists and keep the results in a set. Its size is also compared with
 * n! / (product of the factorials of the copy counts).
 */
class Tests {
    static int cases = 0;

    static void guard(int[] nums) {
        if (nums.length < 1 || nums.length > 8) throw new IllegalStateException("bad length " + nums.length);
        for (int x : nums) {
            if (x < -10 || x > 10) throw new IllegalStateException("bad value " + x);
        }
    }

    static int factorial(int k) {
        return k <= 1 ? 1 : k * factorial(k - 1);
    }

    static Set<List<Integer>> brute(int[] nums) {
        Set<List<Integer>> orders = new HashSet<>();
        orders.add(new ArrayList<>());
        for (int x : nums) {
            Set<List<Integer>> longer = new HashSet<>();
            for (List<Integer> order : orders) {
                for (int gap = 0; gap <= order.size(); gap++) {
                    List<Integer> copy = new ArrayList<>(order);
                    copy.add(gap, x);
                    longer.add(copy);
                }
            }
            orders = longer;
        }
        Map<Integer, Integer> copies = new HashMap<>();
        for (int x : nums) copies.merge(x, 1, Integer::sum);
        int size = factorial(nums.length);
        for (int c : copies.values()) size /= factorial(c);
        if (orders.size() != size) throw new IllegalStateException("the brute force is wrong");
        return orders;
    }

    static void check(int[] nums, Set<List<Integer>> expected) {
        guard(nums);
        int[] before = nums.clone();
        List<List<Integer>> got = new Solution().permuteUnique(nums);
        String name = Arrays.toString(before);
        if (got.size() != expected.size()) {
            throw new AssertionError(name + ": expected " + expected.size() + " lists, got " + got.size());
        }
        if (!new HashSet<>(got).equals(expected)) throw new AssertionError(name + ": wrong lists");
        if (!Arrays.equals(nums, before)) throw new AssertionError(name + ": the input was changed");
        got.get(0).set(0, 99);                   // the lists must be independent copies
        for (int i = 1; i < got.size(); i++) {
            if (got.get(i).contains(99)) throw new AssertionError(name + ": lists are shared");
        }
        cases++;
    }

    static void check(int... nums) {
        guard(nums);
        check(nums, brute(nums));
    }

    static void mustReject(int... nums) {
        try {
            guard(nums);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted " + Arrays.toString(nums));
    }

    public static void main(String[] args) {
        mustReject();
        mustReject(11);
        mustReject(0, -11);
        mustReject(1, 1, 1, 1, 1, 1, 1, 1, 1);

        check(new int[] {1, 1, 2}, Set.of(List.of(1, 1, 2), List.of(1, 2, 1), List.of(2, 1, 1)));
        check(new int[] {1, 2, 3}, Set.of(List.of(1, 2, 3), List.of(1, 3, 2), List.of(2, 1, 3),
                List.of(2, 3, 1), List.of(3, 1, 2), List.of(3, 2, 1)));
        check(5);                                // edge cases and traces
        check(2, 1, 1);
        check(1, 2, 1);
        check(2, 2, 2);
        check(1, 1, 2, 2);
        check(0, 1, 0, 0, 9);
        check(-1, 1, -1);
        check(-10, 10, -10, 10);
        check(1, 1, 1, 1, 1, 1, 1, 1);
        check(1, 2, 3, 4, 5, 6, 7, 8);
        check(8, 7, 6, 5, 4, 3, 2, 1);
        check(1, 1, 2, 2, 3, 3, 4, 4);
        check(-10, -10, -10, -10, 10, 10, 10, 10);
        check(1, 1, 2, 3, 4, 5, 6, 7);

        Random random = new Random(47);
        for (int round = 0; round < 200; round++) {
            int[] nums = new int[1 + random.nextInt(7)];
            int kinds = 1 + random.nextInt(5);
            for (int i = 0; i < nums.length; i++) nums[i] = random.nextInt(kinds) * 5 - 10;
            check(nums);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
