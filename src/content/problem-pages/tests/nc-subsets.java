import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tests for every "class Solution" on the Subsets page (run by `npm run problems:verify`).
 * Answers are compared as sets of sets, because any order is allowed. Every answer must have 2^n
 * different lists, contain only elements of nums, and equal a brute force that asks for each of
 * the 2^n on/off patterns. The lists must be independent objects, and nums must not change.
 * The rung that picks in every order (method "pickAnyOrder") makes 9,864,101 calls for n = 10,
 * so it only gets n up to 7 here.
 */
class Tests {
    static int cases = 0;
    static int most = 10;

    static boolean allowed(int[] nums) {
        if (nums.length < 1 || nums.length > 10) return false;
        Set<Integer> seen = new HashSet<>();
        for (int x : nums) if (x < -10 || x > 10 || !seen.add(x)) return false;
        return true;
    }

    /** One text per subset, elements sorted. */
    static String key(List<Integer> list) {
        return new ArrayList<>(new TreeSet<>(list)).toString();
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

    /** Null if the answer is right, otherwise what is wrong with it. */
    static String problem(int[] nums, List<List<Integer>> answer) {
        if (answer.size() != 1 << nums.length) return answer.size() + " lists instead of " + (1 << nums.length);
        Set<String> seen = new HashSet<>();
        for (List<Integer> list : answer) {
            if (new HashSet<>(list).size() != list.size()) return "an element twice in " + list;
            if (!seen.add(key(list))) return "the same subset twice: " + list;
        }
        return seen.equals(brute(nums)) ? null : "wrong subsets: " + seen;
    }

    static void check(int... nums) {
        if (!allowed(nums)) throw new IllegalStateException("bad test case: " + Arrays.toString(nums));
        if (nums.length > most) return;
        int[] given = nums.clone();
        List<List<Integer>> answer = new Solution().subsets(given);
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
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("pickAnyOrder")) most = 7;
        }
        refuse();
        refuse(1, 1);
        refuse(11);
        refuse(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        List<Integer> none = List.of();
        rejects(new int[] {1, 2}, List.of(none, List.of(1), List.of(2)));
        rejects(new int[] {1, 2}, List.of(none, List.of(1), List.of(2), List.of(2)));
        rejects(new int[] {1, 2}, List.of(none, List.of(1), List.of(2), List.of(1, 1)));
        rejects(new int[] {1, 2}, List.of(none, List.of(1), List.of(2), List.of(1, 3)));

        // Examples, dry runs, edge cases and traces on the page
        check(1, 2, 3);
        check(0);
        check(7);
        check(1, 2);
        check(3, 1, 2);
        check(0, -1);
        check(-10, 10);
        check(9, -3, 0, 5);
        // The largest n
        check(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        check(-10, -9, -8, -7, -6, -5, -4, -3, -2, -1);
        check(10, -10, 9, -9, 8, -8, 7, -7, 0, 1);

        Random random = new Random(19);
        for (int t = 0; t < 200; t++) {
            int n = 1 + random.nextInt(Math.min(most, t % 20 == 0 ? 10 : 6));
            List<Integer> values = new ArrayList<>();
            while (values.size() < n) {
                int x = random.nextInt(21) - 10;
                if (!values.contains(x)) values.add(x);
            }
            check(values.stream().mapToInt(Integer::intValue).toArray());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
