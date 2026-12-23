import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Longest Increasing Subsequence page (run by `npm run problems:verify`).
 * Expected answers: every subset of indices for up to 12 numbers. For more numbers, the longest common
 * subsequence of the array and its sorted different values.
 * Slow rung: the plain recursion (method "choose") only gets arrays with up to 18 numbers.
 */
class Tests {
    static int cases = 0;
    static int limit = 2500;

    static int brute(int[] nums) {
        int best = 0;
        for (int set = 1; set < 1 << nums.length; set++) {
            int size = 0;
            long last = Long.MIN_VALUE;
            for (int i = 0; i < nums.length && size >= 0; i++) {
                if ((set >> i & 1) == 0) continue;
                size = nums[i] > last ? size + 1 : -1;
                last = nums[i];
            }
            best = Math.max(best, size);
        }
        return best;
    }

    static int commonWithSorted(int[] nums) {
        int[] values = Arrays.stream(nums).sorted().distinct().toArray();
        int[] row = new int[values.length + 1];
        for (int x : nums) {
            int diagonal = 0;
            for (int k = 1; k <= values.length; k++) {
                int old = row[k];
                row[k] = x == values[k - 1] ? diagonal + 1 : Math.max(old, row[k - 1]);
                diagonal = old;
            }
        }
        return row[values.length];
    }

    static void validate(int[] nums) {
        if (nums.length < 1 || nums.length > 2500) throw new IllegalStateException("bad length " + nums.length);
        for (int x : nums) if (x < -10_000 || x > 10_000) throw new IllegalStateException("bad value " + x);
    }

    static void expect(int want, int... nums) {
        validate(nums);
        if (commonWithSorted(nums) != want) throw new IllegalStateException("bad expected value " + want);
        if (nums.length <= 12 && brute(nums) != want) throw new IllegalStateException("the references differ");
        if (nums.length > limit) return;
        int[] given = nums.clone();
        int got = new Solution().lengthOfLIS(given);
        if (got != want) throw new AssertionError(Arrays.toString(nums) + ": expected " + want + " but got " + got);
        if (!Arrays.equals(given, nums)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void refuse(int want, int... nums) {
        try {
            expect(want, nums);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("choose")) limit = 18;
        }
        refuse(0);
        refuse(1, 10_001);
        refuse(1, -10_001);
        refuse(1, new int[2501]);
        refuse(3, 1, 2);

        // Examples, dry runs, edge cases and traces on the page
        expect(4, 10, 9, 2, 5, 3, 7, 101, 18);
        expect(4, 0, 1, 0, 3, 2, 3);
        expect(1, 7, 7, 7, 7, 7, 7, 7);
        expect(3, 4, 1, 3, 5, 2);
        expect(1, 5);
        expect(3, -3, -2, -1);
        expect(3, -10_000, 0, 10_000);
        expect(1, 3, 2, 1);
        expect(4, 1, 2, 3, 4);

        Random random = new Random(300);
        for (int t = 0; t < 2000; t++) {
            int[] nums = new int[1 + random.nextInt(12)];
            int max = t % 3 == 0 ? 1 : t % 3 == 1 ? 6 : 10_000;
            for (int i = 0; i < nums.length; i++) nums[i] = random.nextInt(2 * max + 1) - max;
            expect(brute(nums), nums);
        }
        for (int t = 0; t < 12; t++) {
            int[] nums = new int[t < 4 ? 2500 : 1 + random.nextInt(600)];
            int max = t % 2 == 0 ? 20 : 10_000;
            for (int i = 0; i < nums.length; i++) nums[i] = random.nextInt(2 * max + 1) - max;
            expect(commonWithSorted(nums), nums);
        }
        int[] up = new int[2500], down = new int[2500];
        for (int i = 0; i < 2500; i++) {
            up[i] = i - 1000;
            down[i] = 1000 - i;
        }
        expect(2500, up);
        expect(1, down);
        expect(1, new int[2500]);
        System.out.println("PASS " + cases + " cases");
    }
}
