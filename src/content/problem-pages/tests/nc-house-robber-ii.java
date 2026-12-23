import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the House Robber II page (run by `npm run problems:verify`).
 * Small circles are compared with every set of houses that has no two neighbours on the circle. Large ones
 * are compared with a case split on house 0 (robbed or not), solved by an O(n^2) method.
 * Slow rung: the plain recursion (method "decide") only gets circles with up to 25 houses.
 */
class Tests {
    static int cases = 0;
    static int limit = 100;

    static int brute(int[] nums) {
        int n = nums.length, best = 0;
        for (int set = 0; set < 1 << n; set++) {
            boolean allowed = true;
            int sum = 0;
            for (int i = 0; i < n; i++) {
                if ((set >> i & 1) == 0) continue;
                sum += nums[i];
                int next = (i + 1) % n;
                if (next != i && (set >> next & 1) == 1) allowed = false;
            }
            if (allowed) best = Math.max(best, sum);
        }
        return best;
    }

    /** The best straight line of the houses from..to, by the house robbed before each house. */
    static int line(int[] nums, int from, int to) {
        int[] ending = new int[nums.length + 1];
        int best = 0;
        for (int i = from; i <= to; i++) {
            for (int j = from; j + 2 <= i; j++) ending[i] = Math.max(ending[i], ending[j]);
            ending[i] += nums[i];
            best = Math.max(best, ending[i]);
        }
        return best;
    }

    static int byHouseZero(int[] nums) {
        int n = nums.length;
        return Math.max(line(nums, 1, n - 1), nums[0] + line(nums, 2, n - 2));
    }

    static void check(int... nums) {
        if (nums.length < 1 || nums.length > 100) throw new IllegalStateException("bad length " + nums.length);
        for (int x : nums) if (x < 0 || x > 1000) throw new IllegalStateException("bad amount " + x);
        if (nums.length > limit) return;
        int want = byHouseZero(nums);
        if (nums.length <= 14 && brute(nums) != want) throw new IllegalStateException("the two references differ");
        int[] given = nums.clone();
        int got = new Solution().rob(given);
        if (got != want) throw new AssertionError(Arrays.toString(nums) + ": expected " + want + " but got " + got);
        if (!Arrays.equals(given, nums)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void expect(int want, int... nums) {
        if (byHouseZero(nums) != want) throw new IllegalStateException("bad expected value");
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
        refuse(1001);
        refuse(new int[101]);

        // Examples, dry runs, edge cases and traces on the page
        expect(3, 2, 3, 2);
        expect(4, 1, 2, 3, 1);
        expect(3, 1, 2, 3);
        expect(11, 6, 1, 5, 1, 4);
        expect(5, 5);
        expect(0, 0);
        expect(9, 4, 9);
        expect(9, 9, 4);
        expect(0, 0, 0, 0, 0);
        expect(4, 3, 1, 1, 3);
        expect(11, 3, 1, 1, 8, 5);

        Random random = new Random(353);
        for (int t = 0; t < 3_000; t++) {
            int[] nums = new int[1 + random.nextInt(13)];
            int max = t % 3 == 0 ? 3 : t % 3 == 1 ? 12 : 1001;
            for (int i = 0; i < nums.length; i++) nums[i] = random.nextInt(max);
            check(nums);
        }
        for (int t = 0; t < 500; t++) {
            int[] nums = new int[90 + random.nextInt(11)];
            for (int i = 0; i < nums.length; i++) nums[i] = random.nextInt(1001);
            check(nums);
        }
        int[] rich = new int[100], odd = new int[99];
        Arrays.fill(rich, 1000);
        Arrays.fill(odd, 1000);
        expect(50_000, rich);
        expect(49_000, odd);
        expect(0, new int[100]);
        System.out.println("PASS " + cases + " cases");
    }
}
