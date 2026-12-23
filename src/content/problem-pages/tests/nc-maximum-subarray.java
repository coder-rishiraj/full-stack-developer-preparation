import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Maximum Subarray page (run by `npm run problems:verify`).
 * The expected answer comes from a list of all sums, built by length, and from formulas for the large arrays.
 * Slow rung: one running sum per start (method "growFromEachStart") gets at most 20,000 values. Its two loops
 * do not depend on the values. If a block has the method "bestRange", its borders are checked too: they must
 * belong to a subarray with the best sum, and no subarray with this sum may end earlier.
 */
class Tests {
    static int cases = 0;
    static int largest = 100_000;
    static Method range = null;

    static void validate(int[] nums) {
        if (nums.length < 1 || nums.length > 100_000) throw new IllegalStateException("bad length: " + nums.length);
        for (int v : nums) if (v < -10_000 || v > 10_000) throw new IllegalStateException("bad value: " + v);
    }

    /** {best sum, smallest end index of a subarray with this sum}. */
    static long[] brute(int[] nums) {
        long[] sum = new long[nums.length];                 // sum[i]: the piece of the current length that starts at i
        long best = Long.MIN_VALUE, end = -1;
        for (int length = 1; length <= nums.length; length++) {
            for (int i = 0; i + length <= nums.length; i++) {
                sum[i] += nums[i + length - 1];
                if (sum[i] > best || sum[i] == best && i + length - 1 < end) {
                    best = sum[i];
                    end = i + length - 1;
                }
            }
        }
        return new long[] {best, end};
    }

    static void small(int... nums) throws Exception {
        validate(nums);
        long[] want = brute(nums);
        check(nums, want[0], (int) want[1]);
    }

    static void example(int want, int... nums) throws Exception {
        validate(nums);
        if (brute(nums)[0] != want) throw new IllegalStateException("wrong expected value for " + Arrays.toString(nums));
        small(nums);
    }

    static void check(int[] nums, long want, int end) throws Exception {
        validate(nums);
        if (nums.length > largest) return;
        String shown = nums.length <= 20 ? Arrays.toString(nums) : nums.length + " values";
        int[] input = nums.clone();
        int got = new Solution().maxSubArray(input);
        if (got != want) throw new AssertionError(shown + ": expected " + want + " but got " + got);
        if (!Arrays.equals(input, nums)) throw new AssertionError(shown + ": the input was changed");
        if (range != null) {
            int[] r = (int[]) range.invoke(null, (Object) input);
            long sum = 0;
            for (int i = r[1]; i <= r[2]; i++) sum += nums[i];
            if (r[1] > r[2] || r[0] != want || sum != want || r[2] != end) {
                throw new AssertionError(shown + ": wrong range " + Arrays.toString(r));
            }
        }
        cases++;
    }

    static void refuse(int... nums) throws Exception {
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

    public static void main(String[] args) throws Exception {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("growFromEachStart")) largest = 20_000;
            if (m.getName().equals("bestRange")) range = m;
        }
        refuse();
        refuse(10_001);
        refuse(1, -10_001);

        // Examples, dry runs and edge cases on the page
        example(6, -2, 1, -3, 4, -1, 2, 1, -5, 4);
        example(1, 1);
        example(23, 5, 4, -1, 7, 8);
        example(8, -3, 4, -1, 5);
        example(-7, -7);
        example(-1, -3, -1, -2);
        example(9, 9, -20, 3, 4);
        example(4, -1, 4);
        example(1, 1, -1, 1);
        example(0, -2, 0, -1);
        example(3, 1, 1, 1);

        // Every array of up to 7 values between -2 and 2: all shapes of halves, and many ties
        for (int n = 1; n <= 7; n++) {
            int count = (int) Math.round(Math.pow(5, n));
            for (int code = 0; code < count; code++) {
                int[] nums = new int[n];
                for (int i = 0, rest = code; i < n; i++, rest /= 5) nums[i] = rest % 5 - 2;
                small(nums);
            }
        }
        Random random = new Random(53);
        for (int t = 0; t < 1500; t++) {
            int[] nums = new int[1 + random.nextInt(40)];
            int shift = random.nextInt(20_001);
            for (int i = 0; i < nums.length; i++) nums[i] = Math.max(-10_000, Math.min(10_000, random.nextInt(20_001) - shift));
            small(nums);
        }

        for (int n : new int[] {1_000, 20_000, 65_536, 99_999, 100_000}) {
            check(fill(n, 10_000), 10_000L * n, n - 1);
            check(fill(n, -10_000), -10_000, 0);
            int[] middle = fill(n, -10_000);                // the best piece lies across the middle
            for (int i = n / 2 - 5; i < n / 2 + 5; i++) middle[i] = 9_999;
            check(middle, 99_990, n / 2 + 4);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
