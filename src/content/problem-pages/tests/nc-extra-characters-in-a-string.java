import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Extra Characters in a String page (run by `npm run problems:verify`).
 * Expected answers for short strings come from an independent brute force: every way to cut s into pieces,
 * where a piece that is not a word counts with its full length. For 50 letters a second reference is used,
 * the most letters that words can cover, filled from left to right; it is checked against the brute force.
 * The plain recursion (method "fewest") is exponential, so it only gets strings of up to 13 letters.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

    static int brute(String s, Set<String> words) {
        int n = s.length(), best = n;
        for (int mask = 0; mask < 1 << (n - 1); mask++) {       // bit p set: cut after letter p
            int extra = 0, from = 0;
            for (int p = 0; p < n; p++) {
                if (p == n - 1 || (mask >> p & 1) == 1) {
                    if (!words.contains(s.substring(from, p + 1))) extra += p + 1 - from;
                    from = p + 1;
                }
            }
            best = Math.min(best, extra);
        }
        return best;
    }

    static int covered(String s, Set<String> words) {
        int[] most = new int[s.length() + 1];
        for (int end = 1; end <= s.length(); end++) {
            most[end] = most[end - 1];
            for (String w : words) {
                if (s.startsWith(w, end - w.length())) most[end] = Math.max(most[end], most[end - w.length()] + w.length());
            }
        }
        return s.length() - most[s.length()];
    }

    static void validate(String s, String[] words) {
        if (!s.matches("[a-z]{1,50}")) throw new IllegalStateException("bad test case: " + s);
        if (words.length < 1 || words.length > 50) throw new IllegalStateException("bad test case: " + words.length + " words");
        for (String w : words) {
            if (!w.matches("[a-z]{1,50}")) throw new IllegalStateException("bad test case: word " + w);
        }
        if (new HashSet<>(Arrays.asList(words)).size() != words.length) throw new IllegalStateException("bad test case: a word twice");
    }

    static void check(String s, String... words) {
        validate(s, words);
        Set<String> set = new HashSet<>(Arrays.asList(words));
        int want = covered(s, set);
        if (s.length() <= 13 && brute(s, set) != want) throw new IllegalStateException("the two references differ on " + s);
        if (slow && s.length() > 13) return;
        String[] given = words.clone();
        int got = new Solution().minExtraChar(s, given);
        if (got != want) throw new AssertionError(s + " " + Arrays.toString(words) + ": expected " + want + " but got " + got);
        if (!Arrays.equals(given, words)) throw new AssertionError("the dictionary was changed");
        cases++;
    }

    static void onPage(int answer, String s, String... words) {
        if (covered(s, new HashSet<>(Arrays.asList(words))) != answer) throw new IllegalStateException("the page is wrong about " + s);
        check(s, words);
    }

    static void refuse(String s, String... words) {
        try {
            validate(s, words);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s);
    }

    static String word(Random random, int length, int letters) {
        StringBuilder w = new StringBuilder();
        while (w.length() < length) w.append((char) ('a' + random.nextInt(letters)));
        return w.toString();
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("fewest")) slow = true;
        }
        refuse("", "a");
        refuse("a");
        refuse("a", "a", "a");
        refuse("a", "");
        refuse("aB", "a");
        refuse("a".repeat(51), "a");

        // Examples, dry runs, edge cases and mistakes on the page
        onPage(1, "leetscode", "leet", "code", "leetcode");
        onPage(3, "sayhelloworld", "hello", "world");
        onPage(0, "abcde", "ab", "abc", "cde");
        onPage(1, "abcd", "abc", "bcd");
        onPage(3, "xyz", "a");
        onPage(0, "xyz", "xyz");
        onPage(2, "ab", "abc");
        onPage(0, "aaaa", "aa");
        onPage(1, "aaa", "aa");
        onPage(1, "a", "b");
        onPage(0, "a", "a");
        onPage(1, "abxcd", "ab", "cd", "bxc");
        onPage(2, "xaby", "ab");

        // 50 letters
        check("a".repeat(50), "a");
        check("a".repeat(50), "a".repeat(50));
        check("a".repeat(50), "aaa", "aaaaaaa");
        String[] lengths = new String[50];
        for (int i = 0; i < 50; i++) lengths[i] = "a".repeat(i + 1);
        check("a".repeat(50), lengths);
        check("a".repeat(49) + "b", lengths);
        check("b" + "a".repeat(49), lengths);

        Random random = new Random(268);
        for (int t = 0; t < 4000; t++) {
            int letters = 1 + random.nextInt(4);
            boolean big = t % 4 == 0;
            String s = word(random, 1 + random.nextInt(big ? 50 : 11), letters);
            Set<String> words = new HashSet<>();
            for (int k = 1 + random.nextInt(big ? 50 : 8); k > 0; k--) words.add(word(random, 1 + random.nextInt(big ? 9 : 5), letters));
            List<String> list = new ArrayList<>(words);
            check(s, list.toArray(new String[0]));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
