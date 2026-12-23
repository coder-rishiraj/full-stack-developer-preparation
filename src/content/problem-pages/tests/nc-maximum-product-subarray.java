import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Maximum Product Subarray page (run by `npm run problems:verify`).
 * The expected answer multiplies every subarray with BigInteger, or comes from a formula for the large arrays.
 * The guard rejects arrays in which the product of ANY subarray does not fit in an int, as the statement
 * promises. Slow rung: one running product per start (method "growFromEachStart") gets at most 10,000 values;
 * its loops do not depend on the values.
 */
class Tests {
    static int cases = 0;
    static int largest = 20_000;

    static void validate(int[] nums) {
        if (nums.length < 1 || nums.length > 20_000) throw new IllegalStateException("bad length: " + nums.length);
        // Largest and smallest product ending at each position. They fit in a long as long as the ones before fit in an int.
        long high = 1, low = 1;
        for (int i = 0; i < nums.length; i++) {
            int v = nums[i];
            if (v < -10 || v > 10) throw new IllegalStateException("bad value: " + v);
            long a = i == 0 ? v : high * v, b = i == 0 ? v : low * v;
            high = Math.max(v, Math.max(a, b));
            low = Math.min(v, Math.min(a, b));
            if (high > Integer.MAX_VALUE || low < Integer.MIN_VALUE) throw new IllegalStateException("a product is too large");
        }
    }

    static boolean valid(int[] nums) {
        try {
            validate(nums);
            return true;
        } catch (IllegalStateException e) {
            return false;
        }
    }

    static int brute(int[] nums) {
        BigInteger best = null;
        for (int i = 0; i < nums.length; i++) {
            BigInteger product = BigInteger.ONE;
            for (int j = i; j < nums.length; j++) {
                product = product.multiply(BigInteger.valueOf(nums[j]));
                if (product.bitLength() > 31) throw new IllegalStateException("a product is too large");
                if (best == null || product.compareTo(best) > 0) best = product;
            }
        }
        if (best == null) throw new IllegalStateException("empty");
        return best.intValueExact();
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

    static void check(int[] nums, int want) {
        validate(nums);
        if (nums.length > largest) return;
        String shown = nums.length <= 40 ? Arrays.toString(nums) : nums.length + " values";
        int[] input = nums.clone();
        int got = new Solution().maxProduct(input);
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
            if (m.getName().equals("growFromEachStart")) largest = 10_000;
        }
        refuse();
        refuse(11);
        refuse(-11, 2);
        refuse(10, 10, 10, 10, 10, 10, 10, 10, 10, -10, 1);  // the answer 10^9 fits, but -10^10 does not
        refuse(fill(31, 2));                                 // 2^31 is one too many

        // Examples, dry runs and edge cases on the page
        example(6, 2, 3, -2, 4);
        example(0, -2, 0, -1);
        example(24, 2, -1, 4, -3, 0, 5);
        example(24, -2, 3, -4);
        example(-2, -2);
        example(0, 0);
        example(0, 0, -2);
        example(0, -3, 0);
        example(3, -3, -1, 0, 2);
        example(3, -1, 3);
        example(12, -2, -3, -2, 2);
        example(8, 2, 4, -5, 3);
        example(1, -1, 1, -1);
        int[] powers = fill(31, 2);
        powers[0] = -2;                                      // the product of all is exactly -2^31
        example(1 << 30, powers);
        example(1_000_000_000, 10, 10, 10, 10, 10, 10, 10, 10, 10);

        // Every array of up to 7 values between -2 and 2
        for (int n = 1; n <= 7; n++) {
            int count = (int) Math.round(Math.pow(5, n));
            for (int code = 0; code < count; code++) {
                int[] nums = new int[n];
                for (int i = 0, rest = code; i < n; i++, rest /= 5) nums[i] = rest % 5 - 2;
                small(nums);
            }
        }
        Random random = new Random(152);
        for (int t = 0; t < 4000; t++) {
            int[] nums = new int[1 + random.nextInt(14)];
            int limit = 1 + random.nextInt(10);
            for (int i = 0; i < nums.length; i++) nums[i] = random.nextInt(2 * limit + 1) - limit;
            if (valid(nums)) small(nums);
        }

        for (int n : new int[] {1_000, 10_000, 20_000}) {
            check(fill(n, 1), 1);
            check(fill(n, -1), 1);
            check(fill(n, 0), 0);
            // 1 and -1 everywhere, a few larger values far apart, an odd number of negative values
            int[] sparse = fill(n, 1);
            sparse[1] = -7;                                  // the only negative value
            for (int k = 1; k <= 9; k++) sparse[n / 10 * k] = 8;
            check(sparse, 1 << 27);
            // Zeros cut the array into blocks of nine tens
            int[] blocks = fill(n, 10);
            for (int i = 9; i < n; i += 10) blocks[i] = 0;
            check(blocks, 1_000_000_000);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
