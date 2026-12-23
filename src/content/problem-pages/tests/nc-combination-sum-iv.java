import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Combination Sum IV page (run by `npm run problems:verify`).
 * The expected number is computed exactly with BigInteger, sorted by the length of the sequences.
 * For small targets this is checked against a list of all sequences. A case is only accepted if its
 * answer fits into an int, as the statement promises.
 * Slow rung: the plain recursion (method "count") only gets cases whose answer is at most 20,000 and
 * whose target is at most 40, because it finds the sequences one by one.
 */
class Tests {
    static final BigInteger MAX = BigInteger.valueOf(Integer.MAX_VALUE);
    static int cases = 0;
    static boolean slow = false;

    /** Exact counts: row[s] = sequences with the present length and the sum s, added up over all lengths. */
    static BigInteger exact(int target, int[] nums) {
        BigInteger total = BigInteger.ZERO;
        BigInteger[] row = new BigInteger[target + 1];
        Arrays.fill(row, BigInteger.ZERO);
        row[0] = BigInteger.ONE;
        int smallest = Arrays.stream(nums).min().getAsInt();
        for (int length = 1; length * smallest <= target; length++) {
            BigInteger[] next = new BigInteger[target + 1];
            Arrays.fill(next, BigInteger.ZERO);
            for (int s = 0; s <= target; s++) {
                if (row[s].signum() == 0) continue;
                for (int x : nums) if (s + x <= target) next[s + x] = next[s + x].add(row[s]);
            }
            row = next;
            total = total.add(row[target]);
        }
        return total;
    }

    /** The same rule as the page, for the largest cases, where the sorted version takes too long. */
    static BigInteger exactFast(int target, int[] nums) {
        BigInteger[] ways = new BigInteger[target + 1];
        ways[0] = BigInteger.ONE;
        for (int s = 1; s <= target; s++) {
            ways[s] = BigInteger.ZERO;
            for (int x : nums) if (x <= s) ways[s] = ways[s].add(ways[s - x]);
        }
        return ways[target];
    }

    static int enumerate(int[] nums, int sum, int target) {
        if (sum == target) return 1;
        int total = 0;
        for (int x : nums) if (sum + x <= target) total += enumerate(nums, sum + x, target);
        return total;
    }

    static void check(int target, int... nums) {
        if (target < 1 || target > 1000) throw new IllegalStateException("bad target: " + target);
        if (nums.length < 1 || nums.length > 200) throw new IllegalStateException("bad length");
        for (int x : nums) if (x < 1 || x > 1000) throw new IllegalStateException("bad number: " + x);
        if (Arrays.stream(nums).distinct().count() != nums.length) throw new IllegalStateException("equal numbers");
        BigInteger want = exactFast(target, nums);
        if (want.compareTo(MAX) > 0) throw new IllegalStateException("the answer does not fit into an int");
        if (target <= 150 && !exact(target, nums).equals(want)) throw new IllegalStateException("the two references disagree");
        if (slow && (target > 40 || want.intValueExact() > 20_000)) return;
        int got = new Solution().combinationSum4(nums.clone(), target);
        if (got != want.intValueExact()) {
            throw new AssertionError("target " + target + ", nums " + Arrays.toString(nums) + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(int want, int target, int... nums) {
        if (!exactFast(target, nums).equals(BigInteger.valueOf(want))) throw new IllegalStateException("bad expected value");
        check(target, nums);
    }

    static void refuse(int target, int... nums) {
        try {
            check(target, nums);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + target + " " + Arrays.toString(nums));
    }

    static int[] range(int from, int to) {
        int[] a = new int[to - from + 1];
        for (int i = 0; i < a.length; i++) a[i] = from + i;
        return a;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("count")) slow = true;
        refuse(0, 1);
        refuse(1001, 1);
        refuse(5);
        refuse(5, 0);
        refuse(5, -1, 1);
        refuse(5, 1001);
        refuse(5, 2, 2);
        refuse(5, range(1, 201));
        refuse(37, 1, 2, 3);                                // 3,831,006,429 sequences
        refuse(74, 2, 4, 6);

        // Examples, dry runs and edge cases
        expect(7, 4, 1, 2, 3);
        expect(0, 3, 9);
        expect(4, 3, 1, 2, 3);
        expect(1, 4, 4);
        expect(7, 4, 3, 1, 2);
        expect(2, 9, 2, 4, 7);
        expect(53_798_080, 30, 1, 2, 3);
        expect(2_082_876_103, 36, 1, 2, 3);
        expect(1 << 30, 31, range(1, 200));
        expect(1, 1000, 1);
        expect(1, 1000, 1000);
        // The answers are small, but other entries of a table have up to 150 digits
        int[] evens = new int[200];
        for (int i = 0; i < 199; i++) evens[i] = 2 * (i + 1);
        evens[199] = 999;
        expect(1, 999, evens);
        evens[199] = 997;
        expect(2, 999, evens);
        evens[199] = 400;
        expect(0, 999, evens);
        int[] deep = range(801, 1000);
        deep[0] = 1;
        for (int i = 1; i < 200; i++) deep[i] = 800 + i;
        expect(20_100, 1000, deep);

        Random random = new Random(377);
        for (int t = 0; t < 400; t++) {
            int target = 1 + random.nextInt(14);
            int[] nums = random.ints(1, 13).distinct().limit(1 + random.nextInt(5)).toArray();
            if (enumerate(nums, 0, target) != exact(target, nums).intValueExact()) {
                throw new IllegalStateException("the references disagree");
            }
            check(target, nums);
        }
        for (int t = 0; t < 200; t++) {
            int target = 1 + random.nextInt(1000);
            int[] nums = random.ints(1 + random.nextInt(400), 1001).distinct().limit(1 + random.nextInt(60)).toArray();
            if (exactFast(target, nums).compareTo(MAX) <= 0) check(target, nums);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
