import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the GCD Traversal page (run by `npm run problems:verify`).
 * The expected answer for up to 40 numbers comes from a reachability table over all pairs; "common factor" is tested
 * there by trying every divisor, without Euclid's algorithm. For large inputs the answer is known from how the
 * numbers were chosen. The array must be unchanged after the call.
 * Slow approach: the class with the method "gcd" compares pairs of indices. It gets only arrays with up to 3,000
 * numbers. All other approaches also run on 100,000 numbers up to 100,000.
 */
class Tests {
    static final int MAX = 100_000;
    static int cases = 0;

    static boolean has(String method) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static void validate(int[] nums) {
        if (nums.length < 1 || nums.length > MAX) throw new IllegalStateException("bad size");
        for (int x : nums) if (x < 1 || x > MAX) throw new IllegalStateException("bad value");
    }

    static boolean share(int a, int b) {
        for (int d = 2; d <= Math.min(a, b); d++) if (a % d == 0 && b % d == 0) return true;
        return false;
    }

    static boolean byTable(int[] nums) {
        int n = nums.length;
        boolean[][] reach = new boolean[n][n];
        for (int i = 0; i < n; i++) {
            reach[i][i] = true;
            for (int j = 0; j < i; j++) reach[i][j] = reach[j][i] = share(nums[i], nums[j]);
        }
        for (int k = 0; k < n; k++) {
            for (int i = 0; i < n; i++) {
                if (!reach[i][k]) continue;
                for (int j = 0; j < n; j++) reach[i][j] |= reach[k][j];
            }
        }
        for (boolean[] row : reach) for (boolean b : row) if (!b) return false;
        return true;
    }

    static void check(boolean expected, int... nums) {
        validate(nums);
        if (nums.length <= 40 && byTable(nums) != expected) throw new IllegalStateException("wrong expectation: " + Arrays.toString(nums));
        if (nums.length > 3_000 && has("gcd")) return;
        int[] copy = nums.clone();
        boolean got = new Solution().canTraverseAllPairs(nums);
        if (got != expected) {
            throw new AssertionError((nums.length <= 40 ? Arrays.toString(nums) : nums.length + " numbers") + ": expected " + expected + ", got " + got);
        }
        if (!Arrays.equals(copy, nums)) throw new AssertionError("the array was changed");
        cases++;
    }

    static void refuse(int... nums) {
        try {
            validate(nums);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        check(true, 2, 3, 6);
        check(false, 3, 9, 5);
        check(true, 4, 3, 12, 8);
        check(true, 10, 21, 9, 14);                          // the dry run
        check(false, 10, 21, 9, 25);
        // Edge cases of sections 3 and 7
        check(true, 1);
        check(true, 7);
        check(false, 1, 1);
        check(false, 2, 1, 4);
        check(true, 5, 5);
        check(false, 2, 3);
        check(false, 4, 9, 8, 27);
        check(true, 99_991, 99_991);
        check(false, 99_991, 99_989);
        check(true, 30_030, 13, 11, 7, 5, 3, 2);

        refuse();
        refuse(0, 2);
        refuse(2, 100_001);
        refuse(new int[100_001]);

        Random rnd = new Random(31);
        int yes = 0;
        for (int t = 0; t < 4_000; t++) {
            int n = 1 + rnd.nextInt(t % 2 == 0 ? 6 : 20), limit = 2 + rnd.nextInt(t % 3 == 0 ? 300 : 40);
            int[] nums = new int[n];
            for (int i = 0; i < n; i++) nums[i] = (t % 5 == 0 ? 1 : 2) + rnd.nextInt(limit);
            boolean want = byTable(nums);
            if (want) yes++;
            check(want, nums);
        }
        if (yes < 500 || yes > 3_500) throw new IllegalStateException("the random cases are one-sided: " + yes);

        for (int n : new int[] {3_000, 100_000}) {
            int[] same = new int[n], even = new int[n], evenAndPrime = new int[n], withOne = new int[n], ones = new int[n];
            for (int i = 0; i < n; i++) {
                same[i] = 99_991;                            // a large prime: the slowest number to factor
                even[i] = 2 * (1 + i % 50_000);
                evenAndPrime[i] = even[i];
                withOne[i] = 65_536;
                ones[i] = 1;
            }
            evenAndPrime[n - 1] = 99_991;
            withOne[n - 1] = 1;
            check(true, same);
            check(true, even);
            check(false, evenAndPrime);
            check(false, withOne);
            check(false, ones);
        }
        // Every number from 2 to 100,000: the primes above 50,000 have no partner
        int[] all = new int[99_999];
        for (int i = 0; i < all.length; i++) all[i] = i + 2;
        check(false, all);
        // The same without those primes: every prime up to 50,000 is joined to 2 by its double
        check(true, Arrays.stream(all).filter(x -> x <= 50_000 || !prime(x)).toArray());
        System.out.println("PASS " + cases + " cases");
    }

    static boolean prime(int x) {
        for (int d = 2; d * d <= x; d++) if (x % d == 0) return false;
        return true;
    }
}
