import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the LeetCode Longest Common Subsequence page (run by `npm run problems:verify`).
 * The expected length comes from "the smallest end in text2 for each length", which is not a method of the page
 * in this form. For short texts it is checked against all subsequences of text1.
 * Slow rung: the plain recursion (method "search") only gets texts with together at most 20 letters.
 */
class Tests {
    static int cases = 0;
    static int maxSum = 2000;

    static int byEnds(String a, String b) {
        int none = b.length() + 1;
        int[] end = new int[Math.min(a.length(), b.length()) + 1];
        Arrays.fill(end, none);
        end[0] = 0;
        for (char c : a.toCharArray()) {
            for (int k = end.length - 1; k >= 1; k--) {
                if (end[k - 1] == none) continue;
                int p = b.indexOf(c, end[k - 1]);
                if (p >= 0) end[k] = Math.min(end[k], p + 1);
            }
        }
        int k = end.length - 1;
        while (end[k] == none) k--;
        return k;
    }

    static int allSubsequences(String a, String b) {
        int best = 0;
        for (int mask = 0; mask < 1 << a.length(); mask++) {
            int at = 0;
            for (int i = 0; i < a.length() && at >= 0; i++) {
                if ((mask >> i & 1) == 1) at = b.indexOf(a.charAt(i), at) + 1;
                if ((mask >> i & 1) == 1 && at == 0) at = -1;
            }
            if (at >= 0) best = Math.max(best, Integer.bitCount(mask));
        }
        return best;
    }

    static void check(String a, String b) {
        if (!a.matches("[a-z]{1,1000}") || !b.matches("[a-z]{1,1000}")) throw new IllegalStateException("invalid case");
        if (a.length() + b.length() > maxSum) return;
        int want = byEnds(a, b);
        if (a.length() <= 10 && allSubsequences(a, b) != want) throw new IllegalStateException("the references disagree");
        int got = new Solution().longestCommonSubsequence(a, b);
        if (got != want) {
            String shown = a.length() + b.length() > 60 ? "lengths " + a.length() + " and " + b.length() : a + " " + b;
            throw new AssertionError(shown + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(int want, String a, String b) {
        if (byEnds(a, b) != want) throw new IllegalStateException("bad expected value " + want + " for " + a + " " + b);
        check(a, b);
        check(b, a);
    }

    static void refuse(String a, String b) {
        try {
            check(a, b);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static String word(Random random, int length, int letters) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) sb.append((char) ('a' + random.nextInt(letters)));
        return sb.toString();
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("search")) maxSum = 20;
        refuse("", "a");
        refuse("a", "");
        refuse("A", "a");
        refuse("a".repeat(1001), "a");

        expect(3, "abcde", "ace");                          // Example 1 and all dry runs
        expect(3, "abc", "abc");
        expect(0, "abc", "def");
        expect(1, "a", "a");
        expect(0, "a", "b");
        expect(2, "aaa", "aa");                             // equal letters must not be used twice
        expect(1, "a", "aaaa");
        expect(1, "abc", "cba");
        expect(2, "aab", "azb");
        expect(3, "abcab", "acb");                          // the first letters are the same, and more than one match

        Random random = new Random(1143);
        for (int t = 0; t < 600; t++) {
            int letters = 1 + random.nextInt(5);
            check(word(random, 1 + random.nextInt(10), letters), word(random, 1 + random.nextInt(10), letters));
        }
        for (int t = 0; t < 60; t++) {
            int letters = 1 + random.nextInt(26);
            check(word(random, 1 + random.nextInt(200), letters), word(random, 1 + random.nextInt(200), letters));
        }
        expect(1000, "a".repeat(1000), "a".repeat(1000));
        expect(0, "a".repeat(1000), "b".repeat(1000));      // the deepest recursion
        expect(1, "a", "a".repeat(1000));
        expect(500, "ab".repeat(500), "b".repeat(1000));
        check(word(random, 1000, 26), word(random, 1000, 26));
        check(word(random, 1000, 2), word(random, 999, 2));
        for (int length : new int[] {31, 32, 33, 63, 64, 65}) check(word(random, 100, 2), word(random, length, 2));
        System.out.println("PASS " + cases + " cases");
    }
}
