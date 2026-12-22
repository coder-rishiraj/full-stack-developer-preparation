import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Jump Game page (run by `npm run problems:verify`).
 * Expected answers come from a forward marking of all reachable positions, which follows the
 * statement and shares no idea with the fast solutions. The recursion (method "canReachEnd") can need
 * 2^(n-2) calls, so it gets at most 20 elements, and a chain of 10^4 ones, where it makes only n calls
 * but reaches its greatest depth. All other rungs get 10^4 elements, the quadratic one too.
 */
class Tests {
    static int cases = 0;
    static int maxSize = 10_000;

    static boolean marked(int[] nums) {
        int n = nums.length;
        boolean[] reachable = new boolean[n];
        reachable[0] = true;
        for (int i = 0; i < n; i++) {
            for (int step = 1; reachable[i] && step <= nums[i] && i + step < n; step++) reachable[i + step] = true;
        }
        return reachable[n - 1];
    }

    static void validate(int[] nums) {
        if (nums.length < 1 || nums.length > 10_000) throw new IllegalStateException("bad n: " + nums.length);
        for (int v : nums) {
            if (v < 0 || v > 100_000) throw new IllegalStateException("bad value: " + v);
        }
    }

    static boolean check(int[] nums) {
        validate(nums);
        boolean want = marked(nums);
        if (nums.length > maxSize) return want;
        run(want, nums);
        return want;
    }

    static void run(boolean want, int[] nums) {
        int[] before = nums.clone();
        boolean got = new Solution().canJump(nums);
        String shown = nums.length > 40 ? "n = " + nums.length : Arrays.toString(before);
        if (got != want) throw new AssertionError(shown + ": expected " + want + " but got " + got);
        if (!Arrays.equals(before, nums)) throw new AssertionError("the input was changed: " + shown);
        cases++;
    }

    static void check(boolean expected, int... nums) {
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
            if (m.getName().equals("canReachEnd")) maxSize = 20;
        }
        refuse();
        refuse(-1);
        refuse(100_001, 0);
        refuse(new int[10_001]);

        // Examples, dry runs, edge cases and mistakes on the page
        check(true, 2, 3, 1, 1, 4);
        check(false, 3, 2, 1, 0, 4);
        check(true, 2, 3, 0, 0, 1, 0);
        check(true, 0);
        check(true, 5, 1);
        check(false, 0, 2);
        check(true, 1, 0);
        check(true, 3, 0, 0, 0);
        check(false, 1, 0, 1);
        check(true, 100_000, 0, 0);
        check(false, 2, 1, 0, 0);
        check(true, 2, 1, 0);
        check(false, 0, 1, 1, 1);

        // The largest sizes each rung can finish
        for (int n : new int[] {20, 10_000}) {
            int[] nums = new int[n];
            for (int i = 0; i < n - 1; i++) nums[i] = n - 2 - i;   // everything ends at the zero before the end
            check(false, nums);
            nums[0] = n - 1;
            check(true, nums);
            Arrays.fill(nums, 100_000);
            check(true, nums);
            Arrays.fill(nums, 1);
            check(true, nums);
            nums[n - 2] = 0;
            check(false, nums);
            nums[n - 3] = 2;
            check(true, nums);
            check(false, new int[n]);
        }
        int[] ones = new int[10_000];
        Arrays.fill(ones, 1);
        run(true, ones);                         // the greatest recursion depth, 10^4 calls

        // Every array with up to 6 elements and values 0..3
        for (int n = 1; n <= 6; n++) {
            for (int code = 0; code < 1 << 2 * n; code++) {
                int[] nums = new int[n];
                for (int i = 0; i < n; i++) nums[i] = code >> 2 * i & 3;
                check(nums);
            }
        }
        Random random = new Random(252);
        int yes = 0, total = 6_000;
        for (int t = 0; t < total; t++) {
            int[] nums = new int[1 + random.nextInt(t % 20 == 0 ? 2_000 : 16)];
            int limit = 1 + random.nextInt(5);
            for (int i = 0; i < nums.length; i++) nums[i] = random.nextInt(limit + 1);
            if (check(nums)) yes++;
        }
        if (yes < total / 10 || yes > total * 9 / 10) throw new IllegalStateException("random inputs are one-sided");
        System.out.println("PASS " + cases + " cases");
    }
}
