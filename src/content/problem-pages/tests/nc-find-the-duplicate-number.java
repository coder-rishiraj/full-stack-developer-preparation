import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Find The Duplicate Number page (run by `npm run problems:verify`).
 * The expected value is checked by counting every value, independently of the solutions. After each call the
 * input array must be unchanged, except for the rung that marks values by their sign: it is recognised by
 * its helper method `markSeen`, and for it only the absolute values are compared.
 *
 * Slow approach: comparing all pairs needs about 5*10^9 steps when n = 10^5 and the duplicates are the last
 * two elements. It is recognised by its helper `appearsLater` and skips the cases marked "slow" below. It
 * still runs at n = 10^5 with the duplicate in front, and at n = 20,000 with the duplicates at the end.
 */
class Tests {
    static final int MAX_N = 100_000;
    static final boolean WRITES_MARKS = hasHelper("markSeen");
    static final boolean QUADRATIC = hasHelper("appearsLater");
    static int cases = 0;

    public static void main(String[] args) {
        // Examples in section 1. The first one is also the dry run of every approach.
        check("example 1", new int[] {1, 3, 4, 2, 2}, 2);
        check("example 2", new int[] {3, 1, 3, 4, 2}, 3);
        check("example 3", new int[] {3, 3, 3, 3, 3}, 3);

        // Edge cases from sections 3 and 7, and the inputs of sections 9 and 11
        check("n = 1", new int[] {1, 1}, 1);
        check("duplicate is 1", new int[] {1, 4, 3, 1, 2}, 1);
        check("duplicate is n", new int[] {4, 1, 2, 3, 4}, 4);
        check("three copies, one value missing", new int[] {2, 1, 2, 4, 2}, 2);
        check("an element that points to itself", new int[] {3, 1, 3, 2}, 3);
        check("the duplicate points to itself", new int[] {2, 1, 2}, 2);
        check("sorted", new int[] {1, 2, 3, 4, 5, 5}, 5);
        check("copies far apart", new int[] {5, 1, 2, 3, 4, 5}, 5);
        check("n = 2, all equal", new int[] {2, 2, 2}, 2);

        // Constraint extremes
        int[] front = new int[MAX_N + 1];
        front[0] = MAX_N;
        front[1] = MAX_N;
        for (int i = 2; i <= MAX_N; i++) {
            front[i] = i - 1;
        }
        check("n = 10^5, duplicate in front", front, MAX_N);
        check("n = 20000, duplicates at the end", ascending(20_000), 20_000);
        int[] same = new int[MAX_N + 1];
        Arrays.fill(same, MAX_N);
        check("n = 10^5, all equal to n", same, MAX_N);
        Arrays.fill(same, 1);
        check("n = 10^5, all equal to 1", same, 1);
        checkSlow("n = 10^5, duplicates at the end", ascending(MAX_N), MAX_N);
        // One long walk: 0 -> 1 -> 2 -> ... -> n -> 1, so the cycle has n nodes
        int[] ring = new int[MAX_N + 1];
        for (int i = 0; i <= MAX_N; i++) {
            ring[i] = i < MAX_N ? i + 1 : 1;
        }
        check("n = 10^5, one cycle through every value", ring, 1);

        // Every valid array for n <= 5
        for (int n = 1; n <= 5; n++) {
            all(new int[n + 1], 0);
        }

        // Random valid arrays, with two or more copies
        Random random = new Random(20261222L);
        for (int t = 0; t < 3_000; t++) {
            int n = 1 + random.nextInt(t % 100 == 0 ? 2_000 : 40);
            int copies = random.nextInt(3) == 0 ? 2 + random.nextInt(n) : 2;
            int[] nums = randomCase(random, n, copies);
            check("random " + t, nums, bruteForce(nums));
        }
        for (int t = 0; t < 5; t++) {
            int[] nums = randomCase(random, MAX_N, t == 0 ? MAX_N / 2 : 2);
            checkSlow("random, n = 10^5, " + t, nums, bruteForce(nums));
        }

        // The guard itself must reject invalid cases
        rejects("no value repeats: 3 is outside 1..2", new int[] {1, 2, 3}, 1);
        rejects("two different values repeat", new int[] {1, 1, 2, 2}, 1);
        rejects("a zero", new int[] {0, 1, 1}, 1);
        rejects("too short", new int[] {1}, 1);
        rejects("wrong expected answer", new int[] {1, 2, 2}, 1);

        System.out.println("PASS " + cases + " cases");
    }

    static void checkSlow(String label, int[] nums, int expected) {
        if (!QUADRATIC) {
            check(label, nums, expected);
        }
    }

    static void check(String label, int[] nums, int expected) {
        guard(label, nums, expected);
        int[] input = nums.clone();
        int got = new Solution().findDuplicate(input);
        if (got != expected) {
            throw new AssertionError(label + ": expected " + expected + " but got " + got);
        }
        if (WRITES_MARKS) {
            for (int i = 0; i < input.length; i++) {
                input[i] = Math.abs(input[i]);
            }
        }
        if (!Arrays.equals(input, nums)) {
            throw new AssertionError(label + ": the input array was modified");
        }
        cases++;
    }

    static void guard(String label, int[] nums, int expected) {
        int n = nums.length - 1;
        if (n < 1 || n > MAX_N) {
            throw new IllegalStateException(label + ": bad test case, n = " + n);
        }
        int found = bruteForce(nums);
        if (found != expected) {
            throw new IllegalStateException(label + ": bad test case, the duplicate is " + found);
        }
    }

    /** Counts every value. Throws unless all values are in 1..n and exactly one of them repeats. */
    static int bruteForce(int[] nums) {
        int[] count = new int[nums.length];
        for (int v : nums) {
            if (v < 1 || v >= nums.length) {
                throw new IllegalStateException("bad test case, value " + v + " is outside 1..n");
            }
            count[v]++;
        }
        int found = 0;
        for (int v = 1; v < count.length; v++) {
            if (count[v] > 1) {
                if (found != 0) {
                    throw new IllegalStateException("bad test case, " + found + " and " + v + " both repeat");
                }
                found = v;
            }
        }
        return found;
    }

    static void rejects(String label, int[] nums, int expected) {
        try {
            guard(label, nums, expected);
        } catch (IllegalStateException e) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid case: " + label);
    }

    static void all(int[] nums, int filled) {
        if (filled < nums.length) {
            for (int v = 1; v < nums.length; v++) {
                nums[filled] = v;
                all(nums, filled + 1);
            }
            return;
        }
        int expected;
        try {
            expected = bruteForce(nums);
        } catch (IllegalStateException twoValuesRepeat) {
            return;
        }
        check("all arrays: " + Arrays.toString(nums), nums, expected);
    }

    static int[] ascending(int n) {
        int[] nums = new int[n + 1];
        for (int i = 0; i <= n; i++) {
            nums[i] = Math.min(i + 1, n);
        }
        return nums;
    }

    /** One value `copies` times and n + 1 - copies other distinct values, shuffled. */
    static int[] randomCase(Random random, int n, int copies) {
        int[] values = new int[n];
        for (int i = 0; i < n; i++) {
            values[i] = i + 1;
        }
        shuffle(random, values);
        int[] nums = new int[n + 1];
        for (int i = 0; i <= n; i++) {
            nums[i] = i < copies ? values[0] : values[i - copies + 1];
        }
        shuffle(random, nums);
        return nums;
    }

    static void shuffle(Random random, int[] a) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    static boolean hasHelper(String name) {
        for (java.lang.reflect.Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) {
                return true;
            }
        }
        return false;
    }
}
