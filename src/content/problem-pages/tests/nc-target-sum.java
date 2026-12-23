import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Target Sum page (run by `npm run problems:verify`).
 * The expected number is counted by going through all 2^n sign choices as bit masks. The page has no
 * such loop.
 * Slow rung: the plain recursion makes 2^21 - 1 calls for n = 20. That takes a few hundredths of a
 * second, so all rungs get the full size, but only a few inputs of it.
 */
class Tests {
    static int cases = 0;

    /** Gray code order: each step flips the sign of one number. */
    static int brute(int[] nums, int target) {
        int sum = 0;
        for (int x : nums) sum -= x;
        int found = sum == target ? 1 : 0;
        for (int step = 1, plus = 0; step < 1 << nums.length; step++) {
            int i = Integer.numberOfTrailingZeros(step);
            plus ^= 1 << i;
            sum += (plus >> i & 1) == 1 ? 2 * nums[i] : -2 * nums[i];
            if (sum == target) found++;
        }
        return found;
    }

    static void check(int[] nums, int target) {
        boolean ok = nums.length >= 1 && nums.length <= 20 && target >= -1000 && target <= 1000;
        int total = 0;
        for (int x : nums) {
            ok &= x >= 0 && x <= 1000;
            total += x;
        }
        if (!ok || total > 1000) throw new IllegalStateException("invalid case");
        int want = brute(nums, target);
        int[] copy = nums.clone();
        int got = new Solution().findTargetSumWays(copy, target);
        String shown = Arrays.toString(nums) + ", target " + target;
        if (got != want) throw new AssertionError(shown + ": expected " + want + " but got " + got);
        if (!Arrays.equals(copy, nums)) throw new AssertionError(shown + ": the input was changed");
        cases++;
    }

    static void expect(int want, int target, int... nums) {
        if (brute(nums, target) != want) throw new IllegalStateException("bad expected value " + want);
        check(nums, target);
    }

    static void refuse(int target, int... nums) {
        try {
            check(nums, target);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] filled(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    public static void main(String[] args) {
        refuse(0);
        refuse(0, new int[21]);
        refuse(0, -1);
        refuse(0, 1001);
        refuse(0, 600, 401);
        refuse(1001, 1);
        refuse(-1001, 1);

        // Examples, dry runs, edge cases
        expect(5, 3, 1, 1, 1, 1, 1);
        expect(1, 1, 1);
        expect(4, 1, 1, 2, 1, 1);
        expect(4, -1, 1, 2, 1, 1);
        expect(2, 2, 1, 2, 1);
        expect(4, 1, 0, 0, 1);
        expect(2, 0, 0);
        expect(0, 1, 0);
        expect(0, 2, 1, 2);
        expect(0, -1000, 1);
        expect(0, 1000, 1);
        expect(0, -4, 1);
        expect(5, -3, 1, 1, 1, 1, 1);
        expect(1, -5, 1, 1, 1, 1, 1);
        expect(1, 5, 1, 1, 1, 1, 1);
        expect(1, 1000, 1000);
        expect(1, -1000, 1000);
        expect(0, 0, 1000);
        // Largest sizes and largest answers
        expect(1 << 20, 0, new int[20]);
        expect(184756, 0, filled(20, 50));
        expect(184756, 0, filled(20, 1));
        expect(0, 1, filled(20, 2));
        expect(4336, 0, 40, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 58, 69);
        int[] oneBig = new int[20];
        oneBig[7] = 1000;
        expect(1 << 19, -1000, oneBig);
        expect(1 << 19, 1000, oneBig);

        Random random = new Random(35);
        for (int t = 0; t < 1500; t++) {
            int[] nums = new int[1 + random.nextInt(9)];
            int max = 1 + random.nextInt(t % 5 == 0 ? 100 : 6), total = 0;
            for (int i = 0; i < nums.length; i++) total += nums[i] = random.nextInt(max + 1);
            check(nums, Math.max(-1000, Math.min(1000, random.nextInt(2 * total + 5) - total - 2)));
        }
        for (int t = 0; t < 12; t++) {
            int[] nums = new int[20];
            int total = 0;
            for (int i = 0; i < 20; i++) total += nums[i] = random.nextInt(51);
            check(nums, total % 2 + 2 * (random.nextInt(40) - 20));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
