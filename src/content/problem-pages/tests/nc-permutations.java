import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Permutations page (run by `npm run problems:verify`).
 * The answer may come in any order, so it is compared as a set, and no order may appear twice.
 * The slowest approach (all n^n tuples) looks at 6^6 = 46,656 tuples for the largest legal input,
 * so every approach gets every case. The expected answer comes from an independent method: turn each
 * rank from 0 to n! - 1 into the permutation with that rank.
 */
class Tests {
    static int cases = 0;

    static void guard(int[] nums) {
        if (nums.length < 1 || nums.length > 6) throw new IllegalStateException("bad length " + nums.length);
        Set<Integer> seen = new HashSet<>();
        for (int x : nums) {
            if (x < -10 || x > 10 || !seen.add(x)) throw new IllegalStateException("bad value " + x);
        }
    }

    /** All permutations, one per rank: divide the rank by (n - 1)!, (n - 2)!, ... to pick each number. */
    static Set<List<Integer>> brute(int[] nums) {
        int total = 1;
        for (int i = 2; i <= nums.length; i++) total *= i;
        Set<List<Integer>> all = new HashSet<>();
        for (int rank = 0; rank < total; rank++) {
            List<Integer> free = new ArrayList<>(), row = new ArrayList<>();
            for (int x : nums) free.add(x);
            int rest = rank, block = total;
            for (int size = nums.length; size >= 1; size--) {
                block /= size;
                row.add(free.remove(rest / block));
                rest %= block;
            }
            all.add(row);
        }
        if (all.size() != total) throw new IllegalStateException("the brute force is wrong");
        return all;
    }

    static void check(int[] nums, Set<List<Integer>> expected) {
        guard(nums);
        int[] before = nums.clone();
        List<List<Integer>> got = new Solution().permute(nums);
        String name = Arrays.toString(before);
        if (got.size() != expected.size()) {
            throw new AssertionError(name + ": expected " + expected.size() + " lists, got " + got.size());
        }
        if (!new HashSet<>(got).equals(expected)) throw new AssertionError(name + ": wrong lists " + got);
        if (!Arrays.equals(nums, before)) throw new AssertionError(name + ": the input was changed");
        got.get(0).set(0, 99);                   // the lists must be independent copies
        for (int i = 1; i < got.size(); i++) {
            if (got.get(i).contains(99)) throw new AssertionError(name + ": lists are shared");
        }
        cases++;
    }

    static void check(int[] nums) {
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
        mustReject(1, 1);
        mustReject(11);
        mustReject(-11, 0);
        mustReject(1, 2, 3, 4, 5, 6, 7);

        check(new int[] {1, 2, 3}, Set.of(List.of(1, 2, 3), List.of(1, 3, 2), List.of(2, 1, 3),
                List.of(2, 3, 1), List.of(3, 1, 2), List.of(3, 2, 1)));
        check(new int[] {0, 1}, Set.of(List.of(0, 1), List.of(1, 0)));
        check(new int[] {1}, Set.of(List.of(1)));
        check(new int[] {3, 1, 2});
        check(new int[] {3, 2, 1});
        check(new int[] {0, -1, 1});
        check(new int[] {-10, 10});
        check(new int[] {1, 2, 3, 4});
        check(new int[] {-10, -6, -2, 2, 6, 10});
        check(new int[] {6, 5, 4, 3, 2, 1});

        Random random = new Random(46);
        for (int round = 0; round < 200; round++) {
            List<Integer> pool = new ArrayList<>();
            for (int x = -10; x <= 10; x++) pool.add(x);
            int[] nums = new int[1 + random.nextInt(6)];
            for (int i = 0; i < nums.length; i++) nums[i] = pool.remove(random.nextInt(pool.size()));
            check(nums);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
