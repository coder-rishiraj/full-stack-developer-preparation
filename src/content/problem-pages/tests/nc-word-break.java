import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Word Break page (run by `npm run problems:verify`).
 * Small texts are compared with a brute force that builds every text the words can form, so it never
 * cuts the text into pieces.
 * Slow rung: the plain recursion (method "canBreak") only gets texts up to 18 letters. On 299 times "a"
 * followed by "b" it would make about 2^299 calls.
 */
class Tests {
    static int cases = 0;
    static int limit = 300;

    /** Builds all texts up to the length of s by appending words, and looks whether s is one of them. */
    static boolean brute(String s, List<String> words) {
        Set<String> seen = new HashSet<>();
        List<String> todo = new ArrayList<>();
        todo.add("");
        while (!todo.isEmpty()) {
            String text = todo.remove(todo.size() - 1);
            for (String word : words) {
                String longer = text + word;
                if (longer.length() <= s.length() && seen.add(longer)) todo.add(longer);
            }
        }
        return seen.contains(s);
    }

    static boolean lower(String t) {
        for (char c : t.toCharArray()) if (c < 'a' || c > 'z') return false;
        return true;
    }

    static void check(String s, List<String> words, boolean want) {
        if (s.length() < 1 || s.length() > 300 || !lower(s)) throw new IllegalStateException("bad text");
        if (words.size() < 1 || words.size() > 1000) throw new IllegalStateException("bad number of words");
        for (String w : words) {
            if (w.length() < 1 || w.length() > 20 || !lower(w)) throw new IllegalStateException("bad word " + w);
        }
        if (new HashSet<>(words).size() != words.size()) throw new IllegalStateException("the words are not unique");
        if (s.length() <= 8 && brute(s, words) != want) throw new IllegalStateException("bad expected value for " + s);
        if (s.length() > limit) return;
        List<String> given = Collections.unmodifiableList(new ArrayList<>(words));
        boolean got = new Solution().wordBreak(s, given);
        if (got != want) throw new AssertionError(s + " " + words + ": expected " + want + " but got " + got);
        cases++;
    }

    static void refuse(String s, List<String> words, boolean want) {
        try {
            check(s, words, want);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s + " " + words);
    }

    static String text(Random random, int length, int letters) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) sb.append((char) ('a' + random.nextInt(letters)));
        return sb.toString();
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("canBreak")) limit = 18;
        }
        refuse("", List.of("a"), false);
        refuse("a", List.of(), false);
        refuse("a", List.of("a", "a"), true);
        refuse("a", List.of(""), false);
        refuse("A", List.of("a"), false);
        refuse("a", List.of("a".repeat(21)), false);
        refuse("a".repeat(301), List.of("a"), true);
        refuse("ab", List.of("a"), true);

        // Examples and the dry run
        List<String> cats = List.of("cats", "dog", "sand", "and", "cat");
        check("leetcode", List.of("leet", "code"), true);
        check("applepenapple", List.of("apple", "pen"), true);
        check("catsandog", cats, false);
        check("catsanddog", cats, true);
        // Edge cases
        check("a", List.of("a"), true);
        check("a", List.of("b"), false);
        check("a", List.of("aa"), false);
        check("ab", List.of("a"), false);
        check("abcd", List.of("a", "abc", "b", "cd"), true);
        check("aaaaaaa", List.of("aaaa", "aaa"), true);
        check("xcat", List.of("cat"), false);
        check("lee", List.of("leet"), false);
        check("abcdefghijklmnopqrst", List.of("abcdefghijklmnopqrst"), true);

        // Repetitive texts and the limits
        List<String> as = new ArrayList<>();
        for (int i = 1; i <= 20; i++) as.add("a".repeat(i));
        check("a".repeat(17) + "b", as, false);
        check("a".repeat(299) + "b", as, false);
        check("b" + "a".repeat(299), as, false);
        check("a".repeat(300), as, true);
        check("a".repeat(300), List.of("a"), true);
        check("a".repeat(300), List.of("a".repeat(7), "a".repeat(11)), true);
        check("a".repeat(299), List.of("a".repeat(2), "a".repeat(20)), false);
        Random random = new Random(37);
        Set<String> many = new HashSet<>();
        while (many.size() < 1000) many.add(text(random, 20, 26));
        List<String> thousand = new ArrayList<>(many);
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < 15; i++) joined.append(thousand.get(random.nextInt(1000)));
        check(joined.toString(), thousand, true);
        joined.setCharAt(299, joined.charAt(299) == 'a' ? 'b' : 'a');
        Set<String> tails = new HashSet<>(thousand);
        if (tails.contains(joined.substring(280))) throw new IllegalStateException("the changed tail is a word");
        check(joined.toString(), thousand, false);

        // Random texts against the brute force
        int yes = 0;
        for (int t = 0; t < 3000; t++) {
            int letters = 1 + random.nextInt(3);
            String s = text(random, 1 + random.nextInt(8), letters);
            Set<String> words = new HashSet<>();
            int count = 1 + random.nextInt(5);
            for (int i = 0; i < count; i++) words.add(text(random, 1 + random.nextInt(4), letters));
            List<String> list = new ArrayList<>(words);
            boolean want = brute(s, list);
            if (want) yes++;
            check(s, list, want);
        }
        if (yes < 500 || yes > 2500) throw new IllegalStateException("one-sided random tests: " + yes);
        System.out.println("PASS " + cases + " cases");
    }
}
