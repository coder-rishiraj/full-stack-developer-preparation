import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Jump Game II page (run by `npm run problems:verify`).
 * Expected answers come from a relaxation over all jumps from left to right: least[j] is the minimum
 * of least[i] + 1 over all i that can jump to j. An input whose last index cannot be reached is
 * rejected, since the statement rules it out. The recursion (method "fewest") needs up to 2^(n-1)
 * calls, so it gets at most 18 elements, and a chain of 10^4 ones, where it makes only n calls but
 * reaches its greatest depth. All other rungs get 10^4 elements.
 */
class Tests {
    static final int NONE = 1_000_000;
    static int cases = 0;
    static int maxSize = 10_000;

    static int relax(int[] nums) {
        int n = nums.length;
        int[] least = new int[n];
        Arrays.fill(least, NONE);
        least[0] = 0;
        for (int i = 0; i < n; i++) {
            for (int step = 1; step <= nums[i] && i + step < n; step++) {
                if (least[i] + 1 < least[i + step]) least[i + step] = least[i] + 1;
            }
        }
        return least[n - 1];
    }

    static int validate(int[] nums) {
        if (nums.length < 1 || nums.length > 10_000) throw new IllegalStateException("bad n: " + nums.length);
        for (int v : nums) {
            if (v < 0 || v > 1_000) throw new IllegalStateException("bad value: " + v);
        }
        int want = relax(nums);
        if (want >= NONE) throw new IllegalStateException("the last index cannot be reached");
        return want;
    }

    static int check(int[] nums) {
        int want = validate(nums);
        if (nums.length <= maxSize) run(want, nums);
        return want;
    }

    static void run(int want, int[] nums) {
        int[] before = nums.clone();
        int got = new Solution().jump(nums);
        String shown = nums.length > 40 ? "n = " + nums.length : Arrays.toString(before);
        if (got != want) throw new AssertionError(shown + ": expected " + want + " but got " + got);
        if (!Arrays.equals(before, nums)) throw new AssertionError("the input was changed: " + shown);
        cases++;
    }

    static void check(int expected, int... nums) {
        if (check(nums) != expected) throw new IllegalStateException("bad expected value for " + Arrays.toString(nums));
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
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("fewest")) maxSize = 18;
        }
        refuse();
        refuse(-1);
        refuse(1_001, 0);
        refuse(1, 0, 1);                         // the last index cannot be reached
        refuse(new int[10_001]);

        // Examples, dry runs, edge cases and mistakes on the page
        check(2, 2, 3, 1, 1, 4);
        check(2, 2, 3, 0, 1, 4);
        check(3, 2, 4, 1, 1, 2, 2, 1, 0);
        check(0, 0);
        check(1, 5, 0);
        check(3, 1, 1, 1, 1);
        check(1, 3, 0, 0, 0);
        check(2, 2, 1, 1, 0);
        check(0, 1_000);

        // The largest sizes each rung can finish
        Random random = new Random(253);
        for (int n : new int[] {18, 10_000}) {
            int[] nums = new int[n];
            Arrays.fill(nums, 1_000);
            check(nums);                         // the most targets per position
            Arrays.fill(nums, 1);
            check(n - 1, nums);
            for (int i = 0; i < n; i++) nums[i] = i % 2 == 0 ? 2 : 0;
            check(nums.length / 2, Arrays.copyOf(nums, n - n % 2));
            for (int limit : new int[] {2, 10, 1_000}) {
                for (int i = 0; i < n; i++) nums[i] = 1 + random.nextInt(limit);
                check(nums);
            }
        }
        int[] ones = new int[10_000];
        Arrays.fill(ones, 1);
        run(9_999, ones);                        // the greatest recursion depth, 10^4 calls

        // Every array with up to 6 elements and values 0..3 whose last index can be reached
        for (int n = 1; n <= 6; n++) {
            for (int code = 0; code < 1 << 2 * n; code++) {
                int[] nums = new int[n];
                for (int i = 0; i < n; i++) nums[i] = code >> 2 * i & 3;
                if (relax(nums) < NONE) check(nums);
            }
        }
        int done = 0;
        while (done < 3_000) {
            int[] nums = new int[1 + random.nextInt(done % 20 == 0 ? 1_500 : 16)];
            int limit = 2 + random.nextInt(6);
            for (int i = 0; i < nums.length; i++) nums[i] = random.nextInt(limit + 1);
            for (int i = 0; nums.length > 100 && i < nums.length; i++) if (nums[i] == 0) nums[i] = 1;
            if (relax(nums) < NONE) {
                check(nums);
                done++;
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
