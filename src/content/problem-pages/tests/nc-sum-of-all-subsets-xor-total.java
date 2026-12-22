import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Sum of All Subsets XOR Total page (run by
 * `npm run problems:verify`). The reference builds the list of all XOR totals by doubling: every
 * new element adds a copy of all earlier totals, each combined with the element. No rung does that.
 * The largest input has 12 elements, so 4096 subsets, and every rung is fast enough for all cases.
 */
class Tests {
    static int cases = 0;

    static int expected(int[] nums) {
        if (nums.length < 1 || nums.length > 12) throw new IllegalStateException("bad length " + nums.length);
        List<Integer> totals = new ArrayList<>(List.of(0));
        for (int x : nums) {
            if (x < 1 || x > 20) throw new IllegalStateException("bad value " + x);
            for (int i = 0, size = totals.size(); i < size; i++) totals.add(totals.get(i) ^ x);
        }
        if (totals.size() != 1 << nums.length) throw new IllegalStateException("bad reference");
        return totals.stream().mapToInt(Integer::intValue).sum();
    }

    static void check(int... nums) {
        int want = expected(nums);
        int[] before = nums.clone();
        int got = new Solution().subsetXORSum(nums);
        if (got != want) throw new AssertionError(Arrays.toString(before) + ": expected " + want + " but got " + got);
        if (!Arrays.equals(before, nums)) throw new AssertionError(Arrays.toString(before) + ": the input was changed");
        cases++;
    }

    static void check(int want, int[] nums) {
        if (expected(nums) != want) throw new IllegalStateException("bad expected value for " + Arrays.toString(nums));
        check(nums);
    }

    static void refuse(int... nums) {
        try {
            check(nums);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(nums));
    }

    public static void main(String[] args) {
        refuse();
        refuse(0);
        refuse(21);
        refuse(new int[13]);

        // Examples, dry runs, edge cases and traces on the page
        check(6, new int[] {1, 3});
        check(28, new int[] {5, 1, 6});
        check(480, new int[] {3, 4, 5, 6, 7, 8});
        check(3, new int[] {3});
        check(20, new int[] {20});
        check(4, new int[] {2, 2});
        check(16, new int[] {4, 4, 4});
        check(63_488, new int[] {16, 15, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1});

        for (int a = 1; a <= 20; a++) for (int b = 1; b <= 20; b++) check(a, b);
        Random random = new Random(28);
        for (int t = 0; t < 600; t++) {
            int[] nums = new int[t % 40 == 0 ? 12 : 1 + random.nextInt(9)];
            int max = 1 + random.nextInt(20);
            for (int i = 0; i < nums.length; i++) nums[i] = 1 + random.nextInt(max);
            check(nums);
        }
        int[] equal = new int[12];
        Arrays.fill(equal, 20);
        check(equal);
        System.out.println("PASS " + cases + " cases");
    }
}
