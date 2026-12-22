import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * Tests for every "class Solution" on the Subsets II page (run by `npm run problems:verify`).
 * Lists are compared as multisets (sorted), in any order. The number of answers must be the
 * product of (copies + 1) over the distinct values, and the answers must equal a brute force
 * over all on/off patterns. The lists must be independent objects, and nums must not change.
 * No rung is slow: the one that makes all 2^n subsets (n = 10) needs 1024 lists.
 */
class Tests {
    static int cases = 0;

    static boolean allowed(int[] nums) {
        if (nums.length < 1 || nums.length > 10) return false;
        for (int x : nums) if (x < -10 || x > 10) return false;
        return true;
    }

    static String key(List<Integer> list) {
        List<Integer> sorted = new ArrayList<>(list);
        Collections.sort(sorted);
        return sorted.toString();
    }

    static Set<String> brute(int[] nums) {
        Set<String> all = new HashSet<>();
        int patterns = 1;
        for (int i = 0; i < nums.length; i++) patterns *= 2;
        for (int p = 0; p < patterns; p++) {
            List<Integer> list = new ArrayList<>();
            int rest = p;
            for (int x : nums) {
                if (rest % 2 == 1) list.add(x);
                rest /= 2;
            }
            all.add(key(list));
        }
        return all;
    }

    static int expectedCount(int[] nums) {
        TreeMap<Integer, Integer> copies = new TreeMap<>();
        for (int x : nums) copies.merge(x, 1, Integer::sum);
        int product = 1;
        for (int c : copies.values()) product *= c + 1;
        return product;
    }

    /** Null if the answer is right, otherwise what is wrong with it. */
    static String problem(int[] nums, List<List<Integer>> answer) {
        Set<String> seen = new HashSet<>();
        for (List<Integer> list : answer) {
            if (!seen.add(key(list))) return "the same subset twice: " + list;
        }
        if (answer.size() != expectedCount(nums)) return answer.size() + " lists instead of " + expectedCount(nums);
        return seen.equals(brute(nums)) ? null : "wrong subsets: " + seen;
    }

    static void check(int... nums) {
        if (!allowed(nums)) throw new IllegalStateException("bad test case: " + Arrays.toString(nums));
        int[] given = nums.clone();
        List<List<Integer>> answer = new Solution().subsetsWithDup(given);
        String wrong = problem(nums, answer);
        if (wrong != null) throw new AssertionError(Arrays.toString(nums) + ": " + wrong);
        if (!Arrays.equals(given, nums)) throw new AssertionError("nums was changed: " + Arrays.toString(nums));
        // Independent copies: changing one list must change no other one
        int before = 0, after = 0;
        for (List<Integer> list : answer) before += list.size();
        for (List<Integer> list : answer) list.add(99);
        for (List<Integer> list : answer) after += list.size();
        if (after != before + answer.size()) throw new AssertionError("lists are shared");
        for (List<Integer> list : answer) {
            if (list.indexOf(99) != list.size() - 1) throw new AssertionError("lists are shared: " + list);
        }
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

    static void rejects(int[] nums, List<List<Integer>> answer) {
        if (problem(nums, answer) == null) throw new IllegalStateException("the checker accepted " + answer);
    }

    public static void main(String[] args) {
        refuse();
        refuse(-11);
        refuse(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1);
        List<Integer> none = List.of();
        rejects(new int[] {2, 2}, List.of(none, List.of(2)));
        rejects(new int[] {2, 2}, List.of(none, List.of(2), List.of(2)));
        rejects(new int[] {1, 2, 2}, List.of(none, List.of(1), List.of(2), List.of(1, 2), List.of(2, 1), List.of(2, 2)));
        rejects(new int[] {2, 2}, List.of(none, List.of(2), List.of(2, 2, 2)));

        // Examples, dry runs, edge cases and traces on the page
        check(1, 2, 2);
        check(0);
        check(2, 1, 2);
        check(2, 2);
        check(2, 2, 2);
        check(1, 2, 3);
        check(1, 1, 2, 2);
        check(4, 4, 4, 1, 4);
        check(-1, 0, -1);
        // The largest n: all equal, all different, five pairs, one block among others
        check(5, 5, 5, 5, 5, 5, 5, 5, 5, 5);
        check(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        check(1, 1, 2, 2, 3, 3, 4, 4, 5, 5);
        check(1, 2, 3, 4, 5, 5, 4, 3, 2, 1);
        check(-10, 10, -10, 10, -10, 10, -10, 10, -10, 10);
        check(10, 9, 8, 7, 7, 7, 7, 6, 5, -10);

        Random random = new Random(19);
        for (int t = 0; t < 600; t++) {
            int n = 1 + random.nextInt(t % 10 == 0 ? 10 : 7);
            int values = 1 + random.nextInt(5);
            int low = random.nextInt(21 - values) - 10;
            int[] nums = new int[n];
            for (int i = 0; i < n; i++) nums[i] = low + random.nextInt(values);
            check(nums);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
