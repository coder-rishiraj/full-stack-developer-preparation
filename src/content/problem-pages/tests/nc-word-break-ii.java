import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Word Break II page (run by `npm run problems:verify`).
 * The order of the sentences is free, so answers are compared as sets, and a sentence may not appear twice.
 * Small texts are compared with a brute force that grows sentences from the words and never cuts the text.
 * For large answers the number of sentences is checked, and each sentence must rebuild the text.
 * Slow rungs: Approach 1 (method "cutAt") tries all 2^19 sets of cuts of a text with 20 letters, and
 * Approach 2 makes about as many calls. Both are fast enough for that, so every case runs on every rung;
 * the random texts stay short.
 */
class Tests {
    static int cases = 0;

    static boolean lower(String t) {
        for (char c : t.toCharArray()) if (c < 'a' || c > 'z') return false;
        return true;
    }

    /** All sentences whose letters are s, built by appending words to texts that s starts with. */
    static Set<String> brute(String s, List<String> words) {
        Set<String> done = new HashSet<>();
        List<String> open = new ArrayList<>();
        open.add("");
        while (!open.isEmpty()) {
            String sentence = open.remove(open.size() - 1);
            for (String word : words) {
                String longer = sentence.isEmpty() ? word : sentence + " " + word;
                String letters = longer.replace(" ", "");
                if (letters.equals(s)) done.add(longer);
                else if (s.startsWith(letters)) open.add(longer);
            }
        }
        return done;
    }

    /** The number of sentences, counted without building them. */
    static long count(String s, Set<String> words) {
        long[] ways = new long[s.length() + 1];
        ways[0] = 1;
        for (int end = 1; end <= s.length(); end++) {
            for (int start = 0; start < end; start++) {
                if (words.contains(s.substring(start, end))) ways[end] += ways[start];
            }
        }
        return ways[s.length()];
    }

    static List<String> solve(String s, List<String> words) {
        if (s.length() < 1 || s.length() > 20 || !lower(s)) throw new IllegalStateException("bad text");
        if (words.size() < 1 || words.size() > 1000) throw new IllegalStateException("bad number of words");
        for (String w : words) {
            if (w.length() < 1 || w.length() > 10 || !lower(w)) throw new IllegalStateException("bad word " + w);
        }
        Set<String> set = new HashSet<>(words);
        if (set.size() != words.size()) throw new IllegalStateException("the words are not unique");
        long sentences = count(s, set);
        if (sentences > 100_000) throw new IllegalStateException("too many sentences: " + sentences);

        List<String> got = new Solution().wordBreak(s, Collections.unmodifiableList(new ArrayList<>(words)));
        if (got == null) throw new AssertionError(s + ": null instead of a list");
        if (got.size() != sentences) {
            throw new AssertionError(s + ": expected " + sentences + " sentences but got " + got.size());
        }
        if (new HashSet<>(got).size() != got.size()) throw new AssertionError(s + ": a sentence appears twice");
        for (String sentence : got) {
            if (!sentence.replace(" ", "").equals(s)) throw new AssertionError("wrong letters: " + sentence);
            for (String word : sentence.split(" ", -1)) {
                if (!set.contains(word)) throw new AssertionError("not a word in: '" + sentence + "'");
            }
        }
        cases++;
        return got;
    }

    static void check(String s, List<String> words, String... want) {
        Set<String> wanted = new HashSet<>(List.of(want));
        List<String> got = solve(s, words);
        if (!wanted.equals(brute(s, words))) throw new IllegalStateException("bad expected value for " + s);
        if (!wanted.equals(new HashSet<>(got))) throw new AssertionError(s + ": expected " + wanted + " but got " + got);
    }

    static void refuse(String s, List<String> words) {
        try {
            solve(s, words);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s + " " + words);
    }

    static List<String> repeated(int longest) {
        List<String> words = new ArrayList<>();
        for (int i = 1; i <= longest; i++) words.add("a".repeat(i));
        return words;
    }

    static String text(Random random, int length, int letters) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) sb.append((char) ('a' + random.nextInt(letters)));
        return sb.toString();
    }

    public static void main(String[] args) {
        boolean slow = false;
        for (Method m : Solution.class.getDeclaredMethods()) slow |= m.getName().equals("cutAt");

        refuse("", List.of("a"));
        refuse("a", List.of());
        refuse("a", List.of("a", "a"));
        refuse("a", List.of(""));
        refuse("A", List.of("a"));
        refuse("a".repeat(21), List.of("a"));
        refuse("a", List.of("a".repeat(11)));
        refuse("a".repeat(20), repeated(10));               // 2^19 or so sentences: not allowed by the statement
        refuse("a".repeat(20), repeated(3));

        // Examples and the dry run
        check("catsanddog", List.of("cat", "cats", "and", "sand", "dog"), "cats and dog", "cat sand dog");
        check("pineapplepenapple", List.of("apple", "pen", "applepen", "pine", "pineapple"),
              "pine apple pen apple", "pineapple pen apple", "pine applepen apple");
        check("catsandog", List.of("cats", "dog", "sand", "and", "cat"));
        check("catsanddog", List.of("cat", "cats", "an", "and", "sand", "dog"), "cats and dog", "cat sand dog");
        // Edge cases
        check("a", List.of("a"), "a");
        check("a", List.of("b"));
        check("a", List.of("aa"));
        check("ab", List.of("a"));
        check("ab", List.of("b"));
        check("ab", List.of("ab", "a", "b"), "ab", "a b");
        check("aaa", List.of("a", "aa"), "a a a", "aa a", "a aa");
        check("abcdefghij", List.of("abcdefghij"), "abcdefghij");
        check("abcdefghijabcdefghij", List.of("abcdefghij"), "abcdefghij abcdefghij");

        // Dead ends, and the largest answers
        if (!solve("a".repeat(19) + "b", repeated(10)).isEmpty()) throw new AssertionError("not empty");
        if (!solve("b" + "a".repeat(19), repeated(10)).isEmpty()) throw new AssertionError("not empty");
        if (solve("a".repeat(20), repeated(2)).size() != 10_946) throw new AssertionError("wrong number");
        if (solve("a".repeat(19), repeated(3)).size() != 66_012) throw new AssertionError("wrong number");
        solve("a".repeat(20), repeated(1));
        Random random = new Random(404);
        Set<String> many = new HashSet<>();
        while (many.size() < 1000) many.add(text(random, 1 + random.nextInt(10), 3));
        for (int t = 0; t < 20; t++) {
            String s = text(random, 20, 3);
            if (count(s, many) <= 100_000) solve(s, new ArrayList<>(many));
        }

        // Random texts against the brute force
        int some = 0;
        for (int t = 0; t < 3000; t++) {
            int letters = 1 + random.nextInt(3);
            String s = text(random, 1 + random.nextInt(slow ? 8 : 10), letters);
            Set<String> words = new HashSet<>();
            int size = 1 + random.nextInt(7);
            for (int i = 0; i < size; i++) words.add(text(random, 1 + random.nextInt(4), letters));
            List<String> list = new ArrayList<>(words);
            Set<String> want = brute(s, list);
            if (!want.isEmpty()) some++;
            check(s, list, want.toArray(new String[0]));
        }
        if (some < 500 || some > 2500) throw new IllegalStateException("one-sided random tests: " + some);
        System.out.println("PASS " + cases + " cases");
    }
}
