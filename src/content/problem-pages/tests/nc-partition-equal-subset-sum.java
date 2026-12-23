import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Partition Equal Subset Sum page (run by `npm run problems:verify`).
 * Up to 14 numbers the expected answer comes from all 2^n selections. For longer arrays it comes from the
 * set of all possible differences between the two groups, which shares no loop with the page. The two
 * references are compared with each other on the small arrays.
 * Slow rung: the plain recursion (method "canFill" with three parameters) only gets n up to 20.
 */
class Tests {
    static int cases = 0;
    static int maxLength = 200;

    static boolean allSelections(int[] nums) {
        int total = Arrays.stream(nums).sum();
        for (int mask = 0; mask < 1 << nums.length; mask++) {
            int sum = 0;
            for (int i = 0; i < nums.length; i++) if ((mask >> i & 1) == 1) sum += nums[i];
            if (2 * sum == total) return true;
        }
        return false;
    }

    static boolean byDifference(int[] nums) {
        Set<Integer> differences = new HashSet<>();
        differences.add(0);
        for (int x : nums) {
            Set<Integer> next = new HashSet<>();
            for (int d : differences) {
                next.add(d + x);
                next.add(Math.abs(d - x));
            }
            differences = next;
        }
        return differences.contains(0);
    }

    static void check(int... nums) {
        boolean ok = nums.length >= 1 && nums.length <= 200;
        for (int x : nums) ok &= x >= 1 && x <= 100;
        if (!ok) throw new IllegalStateException("invalid case");
        if (nums.length > maxLength) return;
        boolean want = byDifference(nums);
        if (nums.length <= 14 && allSelections(nums) != want) throw new IllegalStateException("the references differ");
        int[] copy = nums.clone();
        boolean got = new Solution().canPartition(copy);
        if (got != want) throw new AssertionError(Arrays.toString(nums) + ": expected " + want + " but got " + got);
        if (!Arrays.equals(copy, nums)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void expect(boolean want, int... nums) {
        if (byDifference(nums) != want) throw new IllegalStateException("bad expected value");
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

    static int[] filled(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("canFill") && m.getParameterCount() == 3) maxLength = 20;
        }
        refuse();
        refuse(filled(201, 1));
        refuse(0, 1);
        refuse(101, 1);

        // Examples, dry runs, edge cases, claimed bugs
        expect(true, 1, 5, 11, 5);
        expect(false, 1, 2, 3, 5);
        expect(false, 2, 2, 3, 5);
        expect(false, 1);
        expect(false, 100);
        expect(true, 7, 7);
        expect(false, 1, 1, 1, 5);
        expect(true, 3, 3, 2, 2, 2);
        expect(false, 2, 2, 2);
        expect(false, 64, 96, 96);
        // Sums and values around the border of a 64-bit word
        for (int x = 60; x <= 68; x++) {
            expect(true, x, x);
            expect(true, x, 1, x - 1);
            check(x, 64, 64, x, 2);
            check(x, 96, 96);
        }
        // Largest sizes
        expect(true, filled(200, 100));
        expect(true, filled(200, 1));
        expect(false, filled(199, 100));
        int[] almost = filled(200, 100);
        almost[199] = 98;
        expect(false, almost);
        almost[0] = 98;
        expect(true, almost);
        expect(false, filled(19, 2));

        Random random = new Random(35);
        for (int t = 0; t < 3000; t++) {
            int[] nums = new int[1 + random.nextInt(12)];
            int max = 1 + random.nextInt(100);
            for (int i = 0; i < nums.length; i++) nums[i] = 1 + random.nextInt(max);
            if (t % 2 == 0) {                                  // make the total even more often
                int total = Arrays.stream(nums).sum();
                if (total % 2 != 0) nums[0] += nums[0] == 1 ? 1 : -1;
            }
            check(nums);
        }
        for (int t = 0; t < 6; t++) {
            int[] nums = new int[150 + random.nextInt(51)];
            for (int i = 0; i < nums.length; i++) nums[i] = t % 2 == 0 ? 2 * (1 + random.nextInt(50)) : 1 + random.nextInt(100);
            check(nums);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
