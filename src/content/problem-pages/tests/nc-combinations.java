import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Combinations page (run by `npm run problems:verify`).
 * There are only 210 legal inputs, so all of them are tested. Up to n = 12 the expected set comes from
 * an independent method (Pascal's rule: groups with n and groups without n). Above that, every returned
 * group is checked on its own, repeats are rejected, and the number of groups must be C(n, k), which
 * together leave no room for a wrong answer. The slow rungs do about 2^20 steps at most, so none is skipped.
 */
class Tests {
    static int cases = 0;

    static Set<List<Integer>> bruteForce(int n, int k) {
        Set<List<Integer>> all = new HashSet<>();
        if (k == 0) {
            all.add(new ArrayList<>());
            return all;
        }
        if (n < k) return all;
        all.addAll(bruteForce(n - 1, k));
        for (List<Integer> smaller : bruteForce(n - 1, k - 1)) {
            List<Integer> group = new ArrayList<>(smaller);
            group.add(n);
            all.add(group);
        }
        return all;
    }

    static long choose(int n, int k) {
        long c = 1;
        for (int i = 1; i <= k; i++) c = c * (n - k + i) / i;
        return c;
    }

    static void check(int n, int k) {
        if (n < 1 || n > 20 || k < 1 || k > n) throw new IllegalStateException("bad test case: n = " + n + ", k = " + k);
        String input = "n = " + n + ", k = " + k;
        List<List<Integer>> got = new Solution().combine(n, k);
        if (n <= 12) {
            compare(input, got, bruteForce(n, k));
            return;
        }
        Set<List<Integer>> objects = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Integer> seen = new HashSet<>();
        for (List<Integer> group : got) {
            int mask = 0;
            for (int number : group) {
                if (number < 1 || number > n) throw new AssertionError(input + ": bad number in " + group);
                mask |= 1 << number;
            }
            if (group.size() != k || Integer.bitCount(mask) != k) throw new AssertionError(input + ": bad group " + group);
            if (!seen.add(mask)) throw new AssertionError(input + ": " + group + " appears twice");
            if (!objects.add(group)) throw new AssertionError(input + ": the same list object is returned twice");
        }
        if (got.size() != choose(n, k)) throw new AssertionError(input + ": " + got.size() + " groups");
        cases++;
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

    static void refuse(int n, int k) {
        try {
            check(n, k);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + ", " + k);
    }

    static void example(int n, int k, Integer[]... expected) {
        Set<List<Integer>> want = new HashSet<>();
        for (Integer[] group : expected) want.add(Arrays.asList(group));
        if (!bruteForce(n, k).equals(want)) throw new IllegalStateException("bad expected value for " + n + ", " + k);
        compare("n = " + n + ", k = " + k, new Solution().combine(n, k), want);
    }

    public static void main(String[] args) {
        refuse(0, 0);
        refuse(3, 0);
        refuse(3, 4);
        refuse(21, 2);

        // Examples, dry runs and edge cases on the page
        example(4, 2, new Integer[][] {{1, 2}, {1, 3}, {1, 4}, {2, 3}, {2, 4}, {3, 4}});
        example(1, 1, new Integer[][] {{1}});
        example(4, 3, new Integer[][] {{1, 2, 3}, {1, 2, 4}, {1, 3, 4}, {2, 3, 4}});
        example(4, 1, new Integer[][] {{1}, {2}, {3}, {4}});
        example(4, 4, new Integer[][] {{1, 2, 3, 4}});

        // Every legal input, with C(20, 10) = 184,756 as the largest answer
        for (int n = 1; n <= 20; n++) {
            for (int k = 1; k <= n; k++) check(n, k);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
