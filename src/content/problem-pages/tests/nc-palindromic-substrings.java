import java.util.Random;

/**
 * Tests for every "class Solution" on the Palindromic Substrings page (run by `npm run problems:verify`).
 * Expected values come from a brute force that turns each piece round and compares, or from a formula.
 * Slow rung: checking every piece needs 83,458,250 letter comparisons for 1000 equal letters. That is
 * fast enough to run here once, so every approach gets every test.
 */
class Tests {
    static int cases = 0;

    static int brute(String s) {
        int found = 0;
        for (int from = 0; from < s.length(); from++) {
            for (int to = from + 1; to <= s.length(); to++) {
                String piece = s.substring(from, to);
                if (new StringBuilder(piece).reverse().toString().equals(piece)) found++;
            }
        }
        return found;
    }

    static void check(String s, int want) {
        if (s.length() < 1 || s.length() > 1000) throw new IllegalStateException("bad length " + s.length());
        for (char c : s.toCharArray()) if (c < 'a' || c > 'z') throw new IllegalStateException("bad letter " + c);
        if (s.length() <= 60 && brute(s) != want) throw new IllegalStateException("bad expected value for " + s);
        int got = new Solution().countSubstrings(s);
        if (got != want) throw new AssertionError(s + ": expected " + want + " but got " + got);
        cases++;
    }

    static void refuse(String s, int want) {
        try {
            check(s, want);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s);
    }

    public static void main(String[] args) {
        refuse("", 0);
        refuse("a".repeat(1001), 501501);
        refuse("A", 1);
        refuse("a b", 3);
        refuse("aaa", 4);

        // Examples, dry run, edge cases
        check("abc", 3);
        check("aaa", 6);
        check("aabaa", 9);
        check("a", 1);
        check("ab", 2);
        check("aa", 3);
        check("abca", 4);
        check("abaaba", 11);
        check("babad", 7);
        check("aabba", 8);
        check("noon", 6);

        // The largest inputs, with formulas
        check("a".repeat(1000), 500500);
        check("ab".repeat(500), 250500);
        StringBuilder alphabet = new StringBuilder();
        for (int i = 0; i < 1000; i++) alphabet.append((char) ('a' + i % 26));
        check(alphabet.toString(), 1000);
        // 499 a, b, 500 a: all pieces of equal letters, plus the pieces around the b
        check("a".repeat(499) + "b" + "a".repeat(500), 499 * 500 / 2 + 500 * 501 / 2 + 500);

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
        for (int t = 0; t < 1500; t++) {
            int n = 1 + random.nextInt(60), letters = 1 + random.nextInt(4), rare = 1 + random.nextInt(8);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) sb.append((char) ('a' + (random.nextInt(rare) == 0 ? random.nextInt(letters) : 0)));
            if (random.nextInt(3) == 0) sb.append(new StringBuilder(sb).reverse());
            String s = sb.toString();
            check(s, brute(s));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
