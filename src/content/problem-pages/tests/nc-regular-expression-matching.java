import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Regular Expression Matching page (run by `npm run problems:verify`).
 * The expected value is computed unit by unit: for each unit of the pattern, the set of text positions that can
 * be reached. For short texts it is also compared with java.util.regex, which has the same meaning here.
 * Slow rung: the plain recursion is exponential, but finishes for 20 characters. Its worst inputs (24 and 31
 * million calls) are tested once each.
 */
class Tests {
    static int cases = 0;

    static boolean byUnits(String s, String p) {
        boolean[] at = new boolean[s.length() + 1];
        at[0] = true;
        for (int j = 0; j < p.length(); j++) {
            char c = p.charAt(j);
            boolean star = j + 1 < p.length() && p.charAt(j + 1) == '*';
            boolean[] next = new boolean[at.length];
            for (int from = 0; from < at.length; from++) {
                if (!at[from]) continue;
                if (star) next[from] = true;                // zero letters
                for (int to = from; to < s.length() && (c == '.' || c == s.charAt(to)); to++) {
                    next[to + 1] = true;
                    if (!star) break;                       // exactly one letter
                }
            }
            at = next;
            if (star) j++;
        }
        return at[s.length()];
    }

    static void check(String s, String p) {
        if (!s.matches("[a-z]{1,20}") || p.length() > 20 || !p.matches("([a-z.]\\*?)+")) {
            throw new IllegalStateException("invalid case");
        }
        boolean want = byUnits(s, p);
        if (s.length() <= 8 && s.matches(p) != want) throw new IllegalStateException("the two references disagree");
        boolean got = new Solution().isMatch(s, p);
        if (got != want) throw new AssertionError(s + ", " + p + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(boolean want, String s, String p) {
        if (byUnits(s, p) != want) throw new IllegalStateException("bad expected value for " + s + ", " + p);
        check(s, p);
    }

    static void refuse(String s, String p) {
        try {
            check(s, p);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s + ", " + p);
    }

    static String pattern(Random random, int maxLength, int letters) {
        StringBuilder p = new StringBuilder();
        while (p.length() < maxLength) {
            p.append(random.nextInt(4) == 0 ? '.' : (char) ('a' + random.nextInt(letters)));
            if (p.length() < maxLength && random.nextInt(5) < 2) p.append('*');
        }
        return p.toString();
    }

    /** A text that fits p (cut to 20 letters, so it may stop fitting). */
    static String textFor(Random random, String p, int letters) {
        StringBuilder s = new StringBuilder();
        for (int j = 0; j < p.length(); j++) {
            boolean star = j + 1 < p.length() && p.charAt(j + 1) == '*';
            for (int times = star ? random.nextInt(4) : 1; times > 0; times--) {
                s.append(p.charAt(j) == '.' ? (char) ('a' + random.nextInt(letters)) : p.charAt(j));
            }
            if (star) j++;
        }
        return s.length() > 20 ? s.substring(0, 20) : s.toString();
    }

    public static void main(String[] args) {
        refuse("", "a");
        refuse("a", "");
        refuse("a", "*a");
        refuse("a", "a**");
        refuse("a.", "a.");
        refuse("A", "A");
        refuse("a".repeat(21), "a*");
        refuse("a", "a".repeat(21));

        // Examples, dry runs and edge cases
        expect(false, "aa", "a");
        expect(true, "aa", "a*");
        expect(true, "ab", ".*");
        expect(true, "aab", "c*a*b");
        expect(false, "ab", "a*.*c");
        expect(true, "a", "ab*");
        expect(true, "a", "ab*c*");
        expect(true, "b", "a*b");
        expect(true, "aa", "a*a");
        expect(true, "aa", "aa");
        expect(true, "ab", ".*b");
        expect(false, "ab", ".*c");
        expect(false, "ab", "a*");
        expect(false, "mississippi", "mis*is*p*.");
        expect(true, "mississippi", "mis*is*ip*.");
        expect(true, "aaa", "ab*a*c*a");
        expect(true, "z", ".");
        expect(false, "z", "..");
        // The largest inputs
        String text = "a".repeat(20);
        expect(true, text, text);
        expect(true, text, ".".repeat(20));
        expect(true, text, "a*".repeat(10));
        expect(false, text, "a*".repeat(9) + "b");
        expect(false, text, "a*".repeat(9) + "ab");
        expect(true, text, "a*".repeat(9) + "aa");
        expect(false, "a".repeat(19), text);
        expect(true, "abcdefghijklmnopqrst", ".*t");
        expect(false, "a", "b*".repeat(9) + "aa");

        Random random = new Random(10);
        List<Integer> hits = new ArrayList<>();
        for (int t = 0; t < 6000; t++) {
            int letters = 1 + random.nextInt(3), size = t < 5000 ? 8 : 14;
            String p = pattern(random, 1 + random.nextInt(size), letters);
            String s = textFor(random, p, letters);
            if (random.nextInt(3) == 0) s += (char) ('a' + random.nextInt(letters));
            if (s.isEmpty() || s.length() > 20) continue;
            if (byUnits(s, p)) hits.add(t);
            check(s, p);
        }
        if (hits.size() < 1000 || cases - hits.size() < 500) throw new IllegalStateException("the random cases are one-sided");
        System.out.println("PASS " + cases + " cases");
    }
}
