import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Combination Sum page (run by `npm run problems:verify`).
 * The expected set comes from an independent method: for one candidate after the other, decide how many
 * copies to take. The rung that tries every order (method "tryEveryOrder") would need up to about
 * 10^8 calls for a legal input, so it only gets inputs with at most 200,000 calls (counted beforehand).
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

    static void bruteForce(int[] c, int i, int remain, List<Integer> chosen, Set<List<Integer>> all) {
        if (i == c.length) {
            if (remain != 0) return;
            List<Integer> sorted = new ArrayList<>(chosen);
            Collections.sort(sorted);
            all.add(sorted);
            return;
        }
        for (int copies = 0; copies * c[i] <= remain; copies++) {
            List<Integer> next = new ArrayList<>(chosen);
            for (int j = 0; j < copies; j++) next.add(c[i]);
            bruteForce(c, i + 1, remain - copies * c[i], next, all);
        }
    }

    /** The number of different combinations, counted without listing them. */
    static long count(int[] c, int target) {
        long[] ways = new long[target + 1];
        ways[0] = 1;
        for (int value : c) {
            for (int sum = value; sum <= target; sum++) ways[sum] += ways[sum - value];
        }
        return ways[target];
    }

    /** How many calls the rung makes that tries every order. */
    static long callsInEveryOrder(int[] c, int target) {
        long[] sequences = new long[target + 1];
        sequences[0] = 1;
        long calls = 1;
        for (int sum = 0; sum < target; sum++) {
            for (int value : c) {
                if (sum > 0 && value <= sum) sequences[sum] += sequences[sum - value];
            }
            calls += sequences[sum] * c.length;
        }
        return calls;
    }

    static boolean allowed(int[] c, int target) {
        if (c.length < 1 || c.length > 30 || target < 1 || target > 40) return false;
        Set<Integer> values = new HashSet<>();
        for (int value : c) {
            if (value < 2 || value > 40 || !values.add(value)) return false;
        }
        return count(c, target) < 150;
    }

    static void check(int[] c, int target) {
        String input = Arrays.toString(c) + ", target " + target;
        if (!allowed(c, target)) throw new IllegalStateException("bad test case: " + input);
        if (slow && callsInEveryOrder(c, target) > 200_000) return;
        Set<List<Integer>> want = new HashSet<>();
        bruteForce(c, 0, target, new ArrayList<>(), want);
        int[] given = c.clone();
        compare(input, new Solution().combinationSum(given, target), want);
        if (!Arrays.equals(given, c)) throw new AssertionError(input + ": the input array was changed");
    }

    /** Any order of the answers and of the numbers is fine, but no repeats and no shared lists. */
    static void compare(String input, List<List<Integer>> got, Set<List<Integer>> want) {
        Set<List<Integer>> seen = new HashSet<>();
        Set<List<Integer>> objects = Collections.newSetFromMap(new IdentityHashMap<>());
        for (List<Integer> group : got) {
            if (!objects.add(group)) throw new AssertionError(input + ": the same list object is returned twice");
            List<Integer> sorted = new ArrayList<>(group);
            Collections.sort(sorted);
            if (!seen.add(sorted)) throw new AssertionError(input + ": " + sorted + " appears twice");
        }
        if (!seen.equals(want)) {
            throw new AssertionError(input + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void refuse(int[] c, int target) {
        try {
            check(c, target);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(c) + ", " + target);
    }

    static void example(int[] c, int target, Integer[]... expected) {
        Set<List<Integer>> want = new HashSet<>(), brute = new HashSet<>();
        for (Integer[] group : expected) want.add(Arrays.asList(group));
        bruteForce(c, 0, target, new ArrayList<>(), brute);
        if (!brute.equals(want)) throw new IllegalStateException("bad expected value for " + Arrays.toString(c));
        check(c, target);
    }

    public static void main(String[] args) {
        for (java.lang.reflect.Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("tryEveryOrder")) slow = true;
        }
        refuse(new int[] {}, 5);
        refuse(new int[] {1, 2}, 5);
        refuse(new int[] {2, 2}, 5);
        refuse(new int[] {41}, 5);
        refuse(new int[] {2}, 41);
        refuse(new int[] {2}, 0);
        refuse(new int[] {2, 3, 4, 5, 6, 7, 8}, 40);                    // 150 combinations or more

        // Examples, dry runs and edge cases on the page
        example(new int[] {2, 3, 6, 7}, 7, new Integer[][] {{2, 2, 3}, {7}});
        example(new int[] {2, 3, 5}, 8, new Integer[][] {{2, 2, 2, 2}, {2, 3, 3}, {3, 5}});
        example(new int[] {2}, 1);
        example(new int[] {3, 2, 7}, 7, new Integer[][] {{2, 2, 3}, {7}});
        example(new int[] {8, 3, 5}, 8, new Integer[][] {{3, 5}, {8}});
        example(new int[] {2, 4, 6}, 5);
        example(new int[] {2, 5, 7}, 1);
        example(new int[] {40}, 40, new Integer[][] {{40}});
        check(new int[] {2}, 40);                                       // the longest combination: 20 numbers
        check(new int[] {2, 3, 5}, 5);

        // Large legal inputs: 149 combinations each
        check(new int[] {2, 3, 4, 5, 34, 38, 39}, 40);
        check(new int[] {2, 4, 6, 8, 10, 11, 12, 14, 16, 18, 20, 22, 24, 26, 27, 28, 30, 32, 34, 36, 38, 40}, 39);
        int[] thirty = new int[30];
        for (int i = 0; i < 30; i++) thirty[i] = 40 - i;                // 40, 39, …, 11
        check(thirty, 40);

        Random random = new Random(7);
        for (int round = 0; round < 3000; round++) {
            int highest = 2 + random.nextInt(39);
            Set<Integer> values = new HashSet<>();
            int size = 1 + random.nextInt(Math.min(30, highest - 1));
            while (values.size() < size) values.add(2 + random.nextInt(highest - 1));
            List<Integer> mixed = new ArrayList<>(values);
            Collections.shuffle(mixed, random);
            int[] c = mixed.stream().mapToInt(Integer::intValue).toArray();
            int target = 1 + random.nextInt(round % 2 == 0 ? 12 : 40);
            if (allowed(c, target)) check(c, target);
        }
        if (cases < 1000) throw new IllegalStateException("too few cases: " + cases);
        System.out.println("PASS " + cases + " cases");
    }
}
