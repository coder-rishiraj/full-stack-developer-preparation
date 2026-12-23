import java.util.Random;

/**
 * Tests for every "class Solution" on the Longest Palindromic Substring page (run by
 * `npm run problems:verify`). Any longest palindrome is accepted: the answer must occur in the string, read
 * the same backwards, and have the right length. The length comes from a brute force that turns pieces
 * round, or from a construction.
 * Slow rung: checking every piece needs 31,468,627 comparisons on its bad case with 1000 characters
 * (499 a, bc, 499 a). That is fast enough to run here once, so every approach gets every test.
 */
class Tests {
    static int cases = 0;

    static boolean symmetric(String t) {
        return new StringBuilder(t).reverse().toString().equals(t);
    }

    static int brute(String s) {
        for (int length = s.length(); length > 0; length--) {
            for (int from = 0; from + length <= s.length(); from++) {
                if (symmetric(s.substring(from, from + length))) return length;
            }
        }
        return 0;
    }

    /** Is this answer acceptable? Throws an AssertionError if not. */
    static void judge(String s, String answer, int length) {
        if (answer == null || answer.length() != length || !s.contains(answer) || !symmetric(answer)) {
            throw new AssertionError(s + ": expected a palindrome of length " + length + " but got " + answer);
        }
    }

    static void check(String s, int length) {
        if (s.length() < 1 || s.length() > 1000) throw new IllegalStateException("bad length " + s.length());
        for (char c : s.toCharArray()) {
            boolean ok = c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9';
            if (!ok) throw new IllegalStateException("bad character " + c);
        }
        if (s.length() <= 80 && brute(s) != length) throw new IllegalStateException("bad expected length for " + s);
        judge(s, new Solution().longestPalindrome(s), length);
        cases++;
    }

    static void refuse(String s, int length) {
        try {
            check(s, length);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s);
    }

    static void mustReject(String s, String answer, int length) {
        try {
            judge(s, answer, length);
        } catch (AssertionError e) {
            return;
        }
        throw new IllegalStateException("the judge accepted " + answer + " for " + s);
    }

    public static void main(String[] args) {
        refuse("", 0);
        refuse("a".repeat(1001), 1001);
        refuse("a b", 1);
        refuse("a#a", 3);
        refuse("babad", 5);
        judge("babad", "bab", 3);
        judge("babad", "aba", 3);
        mustReject("babad", "bad", 3);
        mustReject("babad", "b", 3);
        mustReject("babad", "aaa", 3);

        // Examples, dry run, edge cases
        check("babad", 3);
        check("cbbd", 2);
        check("a", 1);
        check("ac", 1);
        check("abaaba", 6);
        check("Aa", 1);
        check("aabaa", 5);
        check("abcdba", 1);
        check("ababbb", 3);
        check("12321x", 5);
        check("x12321", 5);
        check("Z0aa0Z9", 6);

        // The largest inputs
        check("a".repeat(1000), 1000);
        check("ab".repeat(500), 999);
        check("a".repeat(499) + "bc" + "a".repeat(499), 499);
        check("a".repeat(499) + "bb" + "a".repeat(499), 1000);
        StringBuilder alphabet = new StringBuilder();
        for (int i = 0; i < 1000; i++) alphabet.append((char) ('a' + i % 26));
        check(alphabet.toString(), 1);
        check(alphabet.substring(0, 300) + "xyyx".repeat(1) + "0".repeat(400) + alphabet.substring(0, 296), 400);

        // Every string with up to 7 letters over {a, b, c}
        for (int n = 1, size = 3; n <= 7; n++, size *= 3) {
            for (int v = 0; v < size; v++) {
                char[] c = new char[n];
                for (int i = 0, rest = v; i < n; i++, rest /= 3) c[i] = (char) ('a' + rest % 3);
                String s = new String(c);
                check(s, brute(s));
            }
        }
        Random random = new Random(37);
        String signs = "aB9c";
        for (int t = 0; t < 1200; t++) {
            int n = 1 + random.nextInt(40), kinds = 1 + random.nextInt(4), rare = 1 + random.nextInt(6);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) sb.append(signs.charAt(random.nextInt(rare) == 0 ? random.nextInt(kinds) : 0));
            if (random.nextInt(3) == 0) sb.append(new StringBuilder(sb).reverse());
            String s = sb.toString();
            check(s, brute(s));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
