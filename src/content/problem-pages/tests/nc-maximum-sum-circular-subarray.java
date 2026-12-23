import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Maximum Sum Circular Subarray page (run by `npm run problems:verify`).
 * The expected answer comes from adding up every piece of the ring value by value, and from formulas for the
 * large arrays. Slow rung: walking from every start (method "walkFromEachStart") gets at most 10,000 values;
 * its loops do not depend on the values.
 */
class Tests {
    static int cases = 0;
    static int largest = 30_000;

    static void validate(int[] nums) {
        if (nums.length < 1 || nums.length > 30_000) throw new IllegalStateException("bad length: " + nums.length);
        for (int v : nums) if (v < -30_000 || v > 30_000) throw new IllegalStateException("bad value: " + v);
    }

    static long brute(int[] nums) {
        int n = nums.length;
        long best = Long.MIN_VALUE;
        for (int length = 1; length <= n; length++) {
            for (int start = 0; start < n; start++) {
                long sum = 0;
                for (int k = 0; k < length; k++) sum += nums[start + k < n ? start + k : start + k - n];
                best = Math.max(best, sum);
            }
        }
        return best;
    }

    static void small(int... nums) {
        validate(nums);
        check(nums, brute(nums));
    }

    static void example(int want, int... nums) {
        validate(nums);
        if (brute(nums) != want) throw new IllegalStateException("wrong expected value for " + Arrays.toString(nums));
        check(nums, want);
    }

    static void check(int[] nums, long want) {
        validate(nums);
        if (nums.length > largest) return;
        String shown = nums.length <= 20 ? Arrays.toString(nums) : nums.length + " values";
        int[] input = nums.clone();
        int got = new Solution().maxSubarraySumCircular(input);
        if (got != want) throw new AssertionError(shown + ": expected " + want + " but got " + got);
        if (!Arrays.equals(input, nums)) throw new AssertionError(shown + ": the input was changed");
        cases++;
    }

    static void refuse(int... nums) {
        try {
            small(nums);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] fill(int n, int value) {
        int[] nums = new int[n];
        Arrays.fill(nums, value);
        return nums;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("walkFromEachStart")) largest = 10_000;
        }
        refuse();
        refuse(30_001);
        refuse(1, -30_001);

        // Examples, dry runs and edge cases on the page
        example(3, 1, -2, 3, -2);
        example(10, 5, -3, 5);
        example(-2, -3, -2, -3);
        example(8, 4, -6, 2, -1, 3);
        example(-4, -4);
        example(4, 4);
        example(6, 1, 2, 3);
        example(0, -1, 0, -2);
        example(7, -5, 3, 4);
        example(7, 3, 4, -5);
        example(6, 3, -9, 2, -9, 3);
        example(5, -8, 5, -8);

        // Every array of up to 6 values between -2 and 2
        for (int n = 1; n <= 6; n++) {
            int count = (int) Math.round(Math.pow(5, n));
            for (int code = 0; code < count; code++) {
                int[] nums = new int[n];
                for (int i = 0, rest = code; i < n; i++, rest /= 5) nums[i] = rest % 5 - 2;
                small(nums);
            }
        }
        Random random = new Random(918);
        for (int t = 0; t < 1500; t++) {
            int[] nums = new int[1 + random.nextInt(25)];
            int shift = random.nextInt(60_001);
            for (int i = 0; i < nums.length; i++) nums[i] = Math.max(-30_000, Math.min(30_000, random.nextInt(60_001) - shift));
            small(nums);
        }

        for (int n : new int[] {1_000, 10_000, 30_000}) {
            check(fill(n, 30_000), 30_000L * n);
            check(fill(n, -30_000), -30_000);
            int[] hole = fill(n, 30_000);                   // the best piece leaves out the middle
            for (int i = n / 2 - 5; i < n / 2 + 5; i++) hole[i] = -30_000;
            check(hole, 30_000L * (n - 10));
            int[] hill = fill(n, -30_000);                  // the best piece is the middle
            for (int i = n / 2 - 5; i < n / 2 + 5; i++) hill[i] = 30_000;
            check(hill, 300_000);
            int[] ends = fill(n, -30_000);                  // the best piece is the last and the first value
            ends[0] = 30_000;
            ends[n - 1] = 29_999;
            check(ends, 59_999);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
