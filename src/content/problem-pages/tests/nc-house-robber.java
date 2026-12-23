import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the House Robber page (run by `npm run problems:verify`).
 * Short streets are compared with every set of houses that has no two neighbours. Long ones are compared
 * with an O(n^2) method that asks for each house which robbed house came before it.
 * Slow rung: the plain recursion (method "decide") only gets streets with up to 25 houses.
 */
class Tests {
    static int cases = 0;
    static int limit = 100;

    static int brute(int[] nums) {
        int best = 0;
        for (int set = 0; set < 1 << nums.length; set++) {
            if ((set & set >> 1) != 0) continue;            // two neighbours
            int sum = 0;
            for (int i = 0; i < nums.length; i++) if ((set >> i & 1) == 1) sum += nums[i];
            best = Math.max(best, sum);
        }
        return best;
    }

    static int byLastRobbed(int[] nums) {
        int[] ending = new int[nums.length];
        int best = 0;
        for (int i = 0; i < nums.length; i++) {
            for (int j = 0; j + 2 <= i; j++) ending[i] = Math.max(ending[i], ending[j]);
            ending[i] += nums[i];
            best = Math.max(best, ending[i]);
        }
        return best;
    }

    static void check(int... nums) {
        if (nums.length < 1 || nums.length > 100) throw new IllegalStateException("bad length " + nums.length);
        for (int x : nums) if (x < 0 || x > 400) throw new IllegalStateException("bad amount " + x);
        if (nums.length > limit) return;
        int want = byLastRobbed(nums);
        if (nums.length <= 14 && brute(nums) != want) throw new IllegalStateException("the two references differ");
        int[] given = nums.clone();
        int got = new Solution().rob(given);
        if (got != want) throw new AssertionError(Arrays.toString(nums) + ": expected " + want + " but got " + got);
        if (!Arrays.equals(given, nums)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void expect(int want, int... nums) {
        if (byLastRobbed(nums) != want) throw new IllegalStateException("bad expected value");
        check(nums);
    }

    static void refuse(int... nums) {
        try {
            check(nums);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("decide")) limit = 25;
        }
        refuse();
        refuse(1, -1);
        refuse(401);
        refuse(new int[101]);

        // Examples, dry runs, edge cases and traces on the page
        expect(4, 1, 2, 3, 1);
        expect(12, 2, 7, 9, 3, 1);
        expect(11, 4, 1, 2, 7);
        expect(10, 5, 9, 5);
        expect(5, 5);
        expect(0, 0);
        expect(9, 2, 9);
        expect(9, 9, 2);
        expect(0, 0, 0, 0);
        expect(4, 2, 1, 1, 2);
        expect(14, 4, 1, 2, 7, 5, 3, 1);
        expect(800, 400, 0, 0, 400);

        Random random = new Random(352);
        for (int t = 0; t < 3_000; t++) {
            int[] nums = new int[1 + random.nextInt(13)];
            int max = t % 3 == 0 ? 3 : t % 3 == 1 ? 12 : 401;
            for (int i = 0; i < nums.length; i++) nums[i] = random.nextInt(max);
            check(nums);
        }
        for (int t = 0; t < 500; t++) {
            int[] nums = new int[90 + random.nextInt(11)];
            for (int i = 0; i < nums.length; i++) nums[i] = random.nextInt(401);
            check(nums);
        }
        int[] rich = new int[100], odd = new int[99];
        Arrays.fill(rich, 400);
        Arrays.fill(odd, 400);
        expect(20_000, rich);
        expect(20_000, odd);
        expect(0, new int[100]);
        System.out.println("PASS " + cases + " cases");
    }
}
