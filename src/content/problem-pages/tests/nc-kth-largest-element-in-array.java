import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Kth Largest Element in an Array page (run by
 * `npm run problems:verify`). The reference counts how many numbers are larger or equal; large
 * inputs use a histogram. The rung that removes the maximum k times (method "indexOfLargest")
 * needs n * k steps, so it runs only the cases with n * k up to 2 * 10^7.
 */
class Tests {
    static final int LIMIT = 10_000;
    static int cases = 0;
    static boolean slow = false;

    static void requireValid(int[] nums, int k) {
        if (nums.length > 100_000 || k < 1 || k > nums.length) throw new IllegalStateException("bad test case: n = " + nums.length + ", k = " + k);
        for (int x : nums) if (Math.abs(x) > LIMIT) throw new IllegalStateException("bad test case: value " + x);
    }

    static int reference(int[] nums, int k) {
        if (nums.length <= 200) {
            for (int v : nums) {
                int above = 0, same = 0;
                for (int w : nums) {
                    if (w > v) above++;
                    if (w == v) same++;
                }
                if (above < k && above + same >= k) return v;
            }
            throw new IllegalStateException("no k-th largest");
        }
        int[] count = new int[2 * LIMIT + 1];
        for (int x : nums) count[x + LIMIT]++;
        int seen = 0, v = 2 * LIMIT;
        while ((seen += count[v]) < k) v--;
        return v - LIMIT;
    }

    static void check(int[] nums, int k) {
        requireValid(nums, k);
        if (slow && (long) nums.length * k > 20_000_000) return;
        int want = reference(nums, k);
        int[] given = nums.clone();
        int got = new Solution().findKthLargest(given, k);
        String where = (nums.length > 20 ? "n = " + nums.length : Arrays.toString(nums)) + ", k = " + k;
        if (got != want) throw new AssertionError(where + ": expected " + want + " but got " + got);
        if (!Arrays.equals(given, nums)) throw new AssertionError(where + ": the input was changed");
        cases++;
    }

    static void expect(int want, int k, int... nums) {
        if (reference(nums, k) != want) throw new IllegalStateException("bad expected value for " + Arrays.toString(nums));
        check(nums, k);
    }

    static void refuse(int k, int... nums) {
        try {
            check(nums, k);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: k = " + k);
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("indexOfLargest")) slow = true;
        refuse(1);
        refuse(0, 1);
        refuse(2, 1);
        refuse(1, 10_001);

        // Examples, dry runs and edge cases on the page
        expect(5, 2, 3, 2, 1, 5, 6, 4);
        expect(4, 4, 3, 2, 3, 1, 2, 4, 5, 5, 6);
        expect(1, 9, 3, 2, 3, 1, 2, 4, 5, 5, 6);
        expect(5, 2, 5, 5, 4);
        expect(7, 1, 7);
        expect(2, 1, 2, 1);
        expect(1, 2, 2, 1);
        expect(5, 3, 5, 5, 5, 5);
        expect(-2, 2, -1, -3, -2);
        expect(-10_000, 2, -10_000, 10_000);
        expect(10_000, 1, -10_000, 10_000);

        Random random = new Random(209);
        for (int t = 0; t < 20_000; t++) {
            int n = 1 + random.nextInt(14);
            int range = new int[] {1, 5, LIMIT}[t % 3];
            check(random.ints(n, -range, range + 1).toArray(), 1 + random.nextInt(n));
        }

        // Full size: random, sorted both ways, all equal, two values, one different value
        int n = 100_000;
        int[] mixed = random.ints(n, -LIMIT, LIMIT + 1).toArray();
        int[] rising = mixed.clone();
        Arrays.sort(rising);
        int[] falling = new int[n], equal = new int[n], two = new int[n], one = new int[n];
        for (int i = 0; i < n; i++) {
            falling[i] = rising[n - 1 - i];
            equal[i] = 7;
            two[i] = i % 2 == 0 ? LIMIT : -LIMIT;
            one[i] = i == n / 3 ? 5 : 4;
        }
        for (int[] nums : new int[][] {mixed, rising, falling, equal, two, one}) {
            for (int k : new int[] {1, 2, 100, n / 2, n / 2 + 1, n - 1, n}) check(nums, k);
            check(Arrays.copyOf(nums, 4000), 2000);
        }
        int[] different = new int[2 * LIMIT + 1];
        for (int i = 0; i < different.length; i++) different[i] = i - LIMIT;
        for (int k : new int[] {1, LIMIT, different.length}) check(different, k);
        System.out.println("PASS " + cases + " cases");
    }
}
