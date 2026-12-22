import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Single Number page (run by `npm run problems:verify`).
 * Every expected value comes from an independent count per value, and the guard refuses arrays that
 * break the promise "all values twice, one value once". The quadratic rung finishes the largest
 * input (n = 29,999, about 9 * 10^8 comparisons) in about a second, so it gets it once, with the
 * single value at the end, which is its worst case. No rung may change the input array.
 */
class Tests {
    static int cases = 0;

    /** Validates the input against the statement and returns the value that appears once. */
    static int expected(int[] nums) {
        if (nums.length < 1 || nums.length > 30_000) throw new IllegalStateException("bad length " + nums.length);
        Map<Integer, Integer> times = new HashMap<>();
        for (int x : nums) {
            if (x < -30_000 || x > 30_000) throw new IllegalStateException("bad value " + x);
            times.merge(x, 1, Integer::sum);
        }
        Integer single = null;
        for (Map.Entry<Integer, Integer> e : times.entrySet()) {
            if (e.getValue() == 1 && single == null) single = e.getKey();
            else if (e.getValue() != 2) throw new IllegalStateException("not a valid input");
        }
        if (single == null) throw new IllegalStateException("no single value");
        return single;
    }

    static void check(int... nums) {
        int want = expected(nums);
        int[] before = nums.clone();
        int got = new Solution().singleNumber(nums);
        String shown = nums.length <= 20 ? Arrays.toString(before) : "n = " + nums.length;
        if (got != want) throw new AssertionError(shown + ": expected " + want + " but got " + got);
        if (!Arrays.equals(before, nums)) throw new AssertionError(shown + ": the input was changed");
        cases++;
    }

    static void refuse(int... nums) {
        try {
            check(nums);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(nums));
    }

    /** n values (n odd): distinct pairs from `from` upwards, and one single value. */
    static int[] build(int n, int from, int single, Random random) {
        List<Integer> list = new ArrayList<>();
        for (int v = from; list.size() < n - 1; v++) {
            if (v == single) continue;
            list.add(v);
            list.add(v);
        }
        Collections.shuffle(list, random);
        list.add(single);
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    public static void main(String[] args) {
        refuse();
        refuse(1, 1);
        refuse(1, 2);
        refuse(2, 2, 2, 1);
        refuse(5, 5, 5);
        refuse(30_001);

        // Examples, dry runs, edge cases and traces on the page
        check(2, 2, 1);
        check(4, 1, 2, 1, 2);
        check(1);
        check(-30_000);
        check(1, 1, 2);
        check(5, 0, 5);
        check(-7, 3, 3);
        check(3, 5, 3, -7, 5);
        check(-30_000, 30_000, 30_000);
        check(-1, 1, 1);
        check(0, -1, -1);

        Random random = new Random(28);
        for (int t = 0; t < 4_000; t++) {
            int n = 2 * random.nextInt(12) + 1;
            int[] nums = build(n, random.nextInt(40) - 25, random.nextInt(50) - 25, random);
            int i = random.nextInt(n), last = nums[n - 1];      // move the single value somewhere
            nums[n - 1] = nums[i];
            nums[i] = last;
            check(nums);
        }
        check(build(29_999, -30_000, 30_000, random));
        System.out.println("PASS " + cases + " cases");
    }
}
