import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Letter Combinations of Phone page (run by
 * `npm run problems:verify`). There are only 8 + 64 + 512 + 4096 = 4680 legal inputs, so all of them
 * are tested. The expected set comes from an independent method: go through all words over a..z of the
 * right length whose letters lie on the right keys, one position after the other. No rung is slow.
 */
class Tests {
    static final String KEY_OF_LETTER = "22233344455566677778889999";   // the key of a, b, c, …, z
    static int cases = 0;

    static Set<String> bruteForce(String digits) {
        Set<String> words = new HashSet<>();
        words.add("");
        for (int i = digits.length() - 1; i >= 0; i--) {                // from the last digit to the first
            Set<String> longer = new HashSet<>();
            for (char letter = 'a'; letter <= 'z'; letter++) {
                if (KEY_OF_LETTER.charAt(letter - 'a') != digits.charAt(i)) continue;
                for (String word : words) longer.add(letter + word);
            }
            words = longer;
        }
        return words;
    }

    static void check(String digits) {
        if (!digits.matches("[2-9]{1,4}")) throw new IllegalStateException("bad test case: " + digits);
        compare("digits = " + digits, new Solution().letterCombinations(digits), bruteForce(digits));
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

    static void refuse(String digits) {
        try {
            check(digits);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + digits);
    }

    static void example(String digits, String... expected) {
        Set<String> want = new HashSet<>(Arrays.asList(expected));
        if (!bruteForce(digits).equals(want)) throw new IllegalStateException("bad expected value for " + digits);
        compare("digits = " + digits, new Solution().letterCombinations(digits), want);
    }

    static void all(String digits) {
        if (!digits.isEmpty()) check(digits);
        if (digits.length() == 4) return;
        for (char d = '2'; d <= '9'; d++) all(digits + d);
    }

    public static void main(String[] args) {
        refuse("");
        refuse("1");
        refuse("20");
        refuse("23456");

        // Examples, dry runs and edge cases on the page
        example("23", "ad", "ae", "af", "bd", "be", "bf", "cd", "ce", "cf");
        example("2", "a", "b", "c");
        example("27", "ap", "aq", "ar", "as", "bp", "bq", "br", "bs", "cp", "cq", "cr", "cs");
        example("9", "w", "x", "y", "z");
        example("22", "aa", "ab", "ac", "ba", "bb", "bc", "ca", "cb", "cc");
        check("79");
        check("7979");
        if (new Solution().letterCombinations("7979").size() != 256) throw new AssertionError("7979 needs 256 answers");

        all("");                                                        // every legal input
        System.out.println("PASS " + cases + " cases");
    }
}
