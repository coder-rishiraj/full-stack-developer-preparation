import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Generate Parentheses page (run by `npm run problems:verify`).
 * All eight legal inputs are tested. The expected set comes from an independent method: go through all
 * bit patterns of length 2n and erase "()" until nothing is left. The slowest rung writes all 65,536
 * strings for n = 8, which is fast enough, so no rung is skipped.
 */
class Tests {
    static final int[] CATALAN = {1, 1, 2, 5, 14, 42, 132, 429, 1430};
    static int cases = 0;

    static Set<String> bruteForce(int n) {
        Set<String> all = new HashSet<>();
        for (int bits = 0; bits < 1 << 2 * n; bits++) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 2 * n; i++) sb.append((bits >> i & 1) == 1 ? '(' : ')');
            String rest = sb.toString();
            while (rest.contains("()")) rest = rest.replace("()", "");
            if (rest.isEmpty()) all.add(sb.toString());
        }
        return all;
    }

    static void check(int n) {
        if (n < 1 || n > 8) throw new IllegalStateException("bad test case: n = " + n);
        Set<String> want = bruteForce(n);
        if (want.size() != CATALAN[n]) throw new IllegalStateException("the brute force is wrong for n = " + n);
        compare("n = " + n, new Solution().generateParenthesis(n), want);
    }

    static void compare(String input, List<String> got, Set<String> want) {
        Set<String> seen = new HashSet<>();
        for (String s : got) {
            if (!seen.add(s)) throw new AssertionError(input + ": \"" + s + "\" appears twice");
        }
        if (!seen.equals(want)) {
            throw new AssertionError(input + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void refuse(int n) {
        try {
            check(n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n);
    }

    static void example(int n, String... expected) {
        if (!bruteForce(n).equals(new HashSet<>(Arrays.asList(expected)))) {
            throw new IllegalStateException("bad expected value for n = " + n);
        }
        compare("n = " + n, new Solution().generateParenthesis(n), new HashSet<>(Arrays.asList(expected)));
    }

    public static void main(String[] args) {
        refuse(0);
        refuse(9);

        // Examples, dry runs and edge cases on the page
        example(3, "((()))", "(()())", "(())()", "()(())", "()()()");
        example(1, "()");
        example(2, "(())", "()()");
        if (!new Solution().generateParenthesis(4).contains("(())(())")) {
            throw new AssertionError("n = 4: (())(()) is missing");
        }

        // Every legal input, then once more in the other direction: no state may survive a call
        for (int n = 1; n <= 8; n++) check(n);
        for (int n = 8; n >= 1; n--) check(n);
        System.out.println("PASS " + cases + " cases");
    }
}
