import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Partition to K Equal Sum Subsets page (run by
 * `npm run problems:verify`). Expected answers come from an independent check: go through all
 * submasks of what is left, always taking the lowest free number into the next group.
 * The first rung (method "tryAll") tries all k^n assignments, so it gets a case only if k^n is at
 * most two million. All other rungs get everything, including 16 numbers with no solution.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

    static boolean expected(int[] nums, int k) {
        int n = nums.length, all = (1 << n) - 1;
        int[] sum = new int[all + 1];
        for (int mask = 1; mask <= all; mask++) {
            sum[mask] = sum[mask & (mask - 1)] + nums[Integer.numberOfTrailingZeros(mask)];
        }
        return sum[all] % k == 0 && split(sum, all, sum[all] / k, new byte[all + 1]);
    }

    static boolean split(int[] sum, int free, int target, byte[] known) {
        if (free == 0) return true;
        if (known[free] != 0) return known[free] == 1;
        int first = free & -free, others = free ^ first;
        boolean works = false;
        for (int sub = others; !works; sub = (sub - 1) & others) {
            if (sum[sub | first] == target && split(sum, others ^ sub, target, known)) works = true;
            if (sub == 0) break;
        }
        known[free] = (byte) (works ? 1 : 2);
        return works;
    }

    static void validate(int[] nums, int k) {
        if (k < 1 || k > nums.length || nums.length > 16) throw new IllegalStateException("bad test case: k = " + k + ", n = " + nums.length);
        Map<Integer, Integer> count = new HashMap<>();
        for (int value : nums) {
            if (value < 1 || value > 10_000) throw new IllegalStateException("bad test case: value " + value);
            if (count.merge(value, 1, Integer::sum) > 4) throw new IllegalStateException("bad test case: five times " + value);
        }
    }

    static void check(int k, int... nums) {
        validate(nums, k);
        boolean want = expected(nums, k);
        if (slow && Math.pow(k, nums.length) > 2e6) return;
        int[] given = nums.clone();
        boolean got = new Solution().canPartitionKSubsets(given, k);
        if (got != want) throw new AssertionError(Arrays.toString(nums) + ", k = " + k + ": expected " + want + " but got " + got);
        if (!Arrays.equals(given, nums)) throw new AssertionError("the input array was changed: " + Arrays.toString(nums));
        cases++;
    }

    static void check(boolean onPage, int k, int... nums) {
        if (expected(nums, k) != onPage) throw new IllegalStateException("the page is wrong about " + Arrays.toString(nums) + ", k = " + k);
        check(k, nums);
    }

    static void refuse(int k, int... nums) {
        try {
            check(k, nums);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(nums) + ", k = " + k);
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("tryAll")) slow = true;
        }
        refuse(0, 1, 2);
        refuse(3, 1, 2);
        refuse(1, 10_001);
        refuse(1, 0);
        refuse(1, 7, 7, 7, 7, 7);
        refuse(1, new int[17]);

        // Examples, dry runs, edge cases and traces on the page
        check(true, 4, 4, 3, 2, 3, 5, 2, 1);
        check(false, 3, 1, 2, 3, 4);
        check(true, 2, 4, 2, 3, 5, 3, 3);
        check(true, 1, 7);
        check(true, 1, 1, 2, 3);
        check(true, 3, 6, 6, 6);
        check(false, 3, 6, 6, 9);
        check(false, 2, 1, 1, 6);
        check(false, 4, 2, 2, 2, 2, 3, 4, 5);
        check(true, 4, 10_000, 10_000, 10_000, 10_000, 9_999, 9_999, 9_999, 9_999, 1, 1, 1, 1);
        check(true, 2, 9_997, 9_997, 9_997, 9_997, 9_998, 9_998, 9_998, 9_998, 9_999, 9_999, 9_999, 9_999, 10_000, 10_000, 10_000, 10_000);
        // Hard false cases with 16 numbers
        check(false, 7, 9, 3, 5, 7, 5, 10, 12, 12, 5, 12, 3, 11, 12, 6, 8, 6);
        check(false, 5, 149, 179, 176, 180, 157, 194, 176, 185, 199, 147, 195, 162, 174, 158, 188, 181);
        check(false, 2, 5766, 8691, 8891, 8699, 9251, 6731, 9432, 9770, 9668, 9174, 9724, 8378, 6649, 5731, 5449, 8834);

        // Every array of five values from 1 to 4 (at most four equal ones) with every k
        for (int code = 0; code < 1024; code++) {
            int[] nums = new int[5];
            for (int i = 0, c = code; i < 5; i++, c /= 4) nums[i] = 1 + c % 4;
            if (code % 341 == 0) continue;       // five equal values
            for (int k = 1; k <= 5; k++) check(k, nums);
        }
        Random random = new Random(19);
        for (int t = 0; t < 400; t++) {
            int n = 1 + random.nextInt(t % 4 == 0 ? 16 : 9), k = 1 + random.nextInt(n);
            int[] nums = new int[n];
            int limit = t % 3 == 0 ? 8 : t % 3 == 1 ? 40 : 10_000, sum = 0;
            for (int i = 0; i < n; i++) sum += nums[i] = 1 + random.nextInt(limit);
            nums[0] += (k - sum % k) % k;        // make the sum divisible, so that the search has to work
            try {
                validate(nums, k);
            } catch (IllegalStateException e) {
                continue;
            }
            check(k, nums);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
