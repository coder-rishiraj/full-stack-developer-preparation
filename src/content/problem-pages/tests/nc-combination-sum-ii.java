import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Combination Sum II page (run by `npm run problems:verify`).
 * The expected set comes from an independent method: count the copies of each value and decide for one
 * value after the other how many to take. Two rungs are too slow for large inputs. The rung that builds
 * all subsets (method "allSubsets") gets at most 14 numbers. The rung that finds equal combinations many
 * times (method "searchWithRepeats") gets only inputs with at most 300,000 subsets of sum <= target.
 */
class Tests {
    static int cases = 0;
    static boolean subsets = false, repeats = false;

    static void bruteForce(int[] copies, int value, int remain, List<Integer> chosen, Set<List<Integer>> all) {
        if (value > remain || value == copies.length) {
            if (remain == 0) all.add(chosen);
            return;
        }
        for (int take = 0; take <= copies[value] && take * value <= remain; take++) {
            List<Integer> next = new ArrayList<>(chosen);
            for (int j = 0; j < take; j++) next.add(value);
            bruteForce(copies, value + 1, remain - take * value, next, all);
        }
    }

    /** The number of subsets (by position) with sum at most target, capped to avoid overflow. */
    static long smallSubsets(int[] c, int target) {
        long[] ways = new long[target + 1];
        ways[0] = 1;
        for (int value : c) {
            for (int sum = target; sum >= value; sum--) ways[sum] = Math.min(1L << 40, ways[sum] + ways[sum - value]);
        }
        long total = 0;
        for (long w : ways) total += w;
        return total;
    }

    static void check(int[] c, int target) {
        String input = Arrays.toString(c) + ", target " + target;
        boolean ok = c.length >= 1 && c.length <= 100 && target >= 1 && target <= 30;
        for (int value : c) ok &= value >= 1 && value <= 50;
        if (!ok) throw new IllegalStateException("bad test case: " + input);
        if (subsets && c.length > 14 || repeats && smallSubsets(c, target) > 300_000) return;
        int[] copies = new int[51];
        for (int value : c) copies[value]++;
        Set<List<Integer>> want = new HashSet<>();
        bruteForce(copies, 1, target, new ArrayList<>(), want);
        int[] given = c.clone();
        compare(input, new Solution().combinationSum2(given, target), want);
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
        int[] copies = new int[51];
        for (int value : c) copies[value]++;
        bruteForce(copies, 1, target, new ArrayList<>(), brute);
        if (!brute.equals(want)) throw new IllegalStateException("bad expected value for " + Arrays.toString(c));
        check(c, target);
    }

    public static void main(String[] args) {
        for (java.lang.reflect.Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("allSubsets")) subsets = true;
            if (m.getName().equals("searchWithRepeats")) repeats = true;
        }
        refuse(new int[] {}, 5);
        refuse(new int[] {0, 1}, 5);
        refuse(new int[] {51}, 5);
        refuse(new int[] {1}, 31);
        refuse(new int[] {1}, 0);
        refuse(new int[101], 5);

        // Examples, dry runs and edge cases on the page
        example(new int[] {10, 1, 2, 7, 6, 1, 5}, 8, new Integer[][] {{1, 1, 6}, {1, 2, 5}, {1, 7}, {2, 6}});
        example(new int[] {2, 5, 2, 1, 2}, 5, new Integer[][] {{1, 2, 2}, {5}});
        example(new int[] {2, 1, 2, 1}, 4, new Integer[][] {{1, 1, 2}, {2, 2}});
        example(new int[] {1, 1, 1, 1, 1, 1}, 3, new Integer[][] {{1, 1, 1}});
        example(new int[] {2, 2, 2}, 5);
        example(new int[] {1, 2}, 4);
        example(new int[] {50, 40}, 30);
        example(new int[] {5}, 5, new Integer[][] {{5}});

        // The largest inputs
        int[] ones = new int[100];
        Arrays.fill(ones, 1);
        check(ones, 30);
        int[] high = new int[100];
        Arrays.fill(high, 50);
        check(high, 30);
        int[] full = new int[100];                                      // as many useful copies as fit
        int filled = 0;
        for (int value = 30; value >= 1; value--) {
            for (int copy = 0; copy < 30 / value && filled < 100; copy++) full[filled++] = value;
        }
        check(full, 30);

        Random random = new Random(7);
        for (int round = 0; round < 1500; round++) {
            int n = 1 + random.nextInt(round % 5 == 0 ? 100 : 12);
            int highest = 1 + random.nextInt(round % 3 == 0 ? 50 : 8);
            int[] c = new int[n];
            for (int i = 0; i < n; i++) c[i] = 1 + random.nextInt(highest);
            check(c, 1 + random.nextInt(n > 12 ? 20 : 30));
        }
        if (cases < 1000) throw new IllegalStateException("too few cases: " + cases);
        System.out.println("PASS " + cases + " cases");
    }
}
