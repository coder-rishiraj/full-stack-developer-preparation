import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "class Solution" on the LeetCode Edit Distance page (run by `npm run problems:verify`).
 * Short words are compared with a breadth-first search that really changes the word, one operation at a time.
 * Longer ones are compared with "the furthest place on each diagonal after d operations".
 * If a solution has a method "operations", its list is replayed: every entry must be one legal operation on the
 * word before it, and the last word must be word2.
 * Slow rung: the plain recursion (method "convert") only gets words with together at most 16 letters.
 */
class Tests {
    static int cases = 0;
    static int maxSum = 1000;
    static Method operations = null;

    static int search(String s, String t, int longest) {
        Map<String, Integer> steps = new HashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        steps.put(s, 0);
        queue.add(s);
        while (!steps.containsKey(t)) {
            String word = queue.remove();
            for (int p = 0; p <= word.length(); p++) {
                String left = word.substring(0, p), right = word.substring(p);
                for (char c = 'a'; c <= 'c'; c++) {
                    if (word.length() < longest) visit(left + c + right, word, steps, queue);
                    if (!right.isEmpty()) visit(left + c + right.substring(1), word, steps, queue);
                }
                if (!right.isEmpty()) visit(left + right.substring(1), word, steps, queue);
            }
        }
        return steps.get(t);
    }

    static void visit(String next, String word, Map<String, Integer> steps, ArrayDeque<String> queue) {
        if (steps.putIfAbsent(next, steps.get(word) + 1) == null) queue.add(next);
    }

    /** reach[k] = the largest j that d operations can reach with j - i = k. */
    static int byDiagonals(String s, String t) {
        int n = s.length(), m = t.length(), shift = n + 1;
        int[] reach = new int[n + m + 3];
        Arrays.fill(reach, -9);
        for (int d = 0; ; d++) {
            int[] next = new int[n + m + 3];
            Arrays.fill(next, -9);
            for (int k = Math.max(-n, -d); k <= Math.min(m, d); k++) {
                int j = d == 0 ? 0 : Math.max(reach[k + shift] + 1, Math.max(reach[k + shift - 1] + 1, reach[k + shift + 1]));
                j = Math.min(j, Math.min(m, n + k));
                if (j < 0 || j < k) continue;
                while (j < m && j - k < n && s.charAt(j - k) == t.charAt(j)) j++;
                next[k + shift] = j;
            }
            if (next[m - n + shift] == m) return d;
            reach = next;
        }
    }

    /** Is `after` the result of the operation named in `text` on some place of `before`? */
    static boolean oneOperation(String before, String after, String text) {
        for (int p = 0; p <= before.length(); p++) {
            String left = before.substring(0, p), right = before.substring(p);
            if (text.startsWith("insert ") && after.equals(left + text.charAt(7) + right)) return true;
            if (right.isEmpty()) continue;
            char old = right.charAt(0);
            if (text.startsWith("delete " + old) && after.equals(left + right.substring(1))) return true;
            if (text.startsWith("replace " + old + " with ") && after.equals(left + text.charAt(15) + right.substring(1))) {
                return true;
            }
        }
        return false;
    }

    static void replay(String word1, String word2, int want) throws Exception {
        String word = word1;
        List<?> steps = (List<?>) operations.invoke(null, word1, word2);
        for (Object step : steps) {
            String text = (String) step, after = text.substring(text.indexOf(": ") + 2);
            if (!oneOperation(word, after, text)) throw new AssertionError("not one operation on " + word + ": " + text);
            word = after;
        }
        if (!word.equals(word2) || steps.size() != want) throw new AssertionError("wrong list for " + word1 + " " + word2);
    }

    static void check(String word1, String word2) throws Exception {
        if (!word1.matches("[a-z]{0,500}") || !word2.matches("[a-z]{0,500}")) throw new IllegalStateException("invalid case");
        if (word1.length() + word2.length() > maxSum) return;
        int want = byDiagonals(word1, word2);
        int got = new Solution().minDistance(word1, word2);
        if (got != want) {
            throw new AssertionError("\"" + word1 + "\" \"" + word2 + "\": expected " + want + " but got " + got);
        }
        if (operations != null) replay(word1, word2, want);
        cases++;
    }

    static void expect(int want, String word1, String word2) throws Exception {
        if (byDiagonals(word1, word2) != want) throw new IllegalStateException("bad expected value " + want);
        check(word1, word2);
        check(word2, word1);
    }

    static void refuse(String word1, String word2) throws Exception {
        try {
            check(word1, word2);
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

    public static void main(String[] args) throws Exception {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("convert")) maxSum = 16;
            if (m.getName().equals("operations")) operations = m;
        }
        refuse("A", "a");
        refuse("a", "a b");
        refuse("a".repeat(501), "a");
        if (oneOperation("abc", "abd", "replace a with d: abd") || oneOperation("abc", "a", "delete b: a")) {
            throw new IllegalStateException("the replay accepts a wrong operation");
        }

        expect(3, "horse", "ros");                          // Example 1 and the dry runs
        expect(5, "intention", "execution");
        expect(2, "or", "ro");                              // the call tree
        expect(0, "", "");
        expect(3, "", "abc");
        expect(1, "a", "");
        expect(0, "same", "same");
        expect(1, "a", "b");
        expect(1, "abc", "abcd");
        expect(3, "aaa", "bbb");
        expect(2, "abcd", "bcda");                          // comparing place by place gives 4

        Random random = new Random(72);
        for (int t = 0; t < 150; t++) {
            String a = word(random, random.nextInt(6), 3), b = word(random, random.nextInt(6), 3);
            if (search(a, b, 6) != byDiagonals(a, b)) throw new IllegalStateException("the references disagree");
            check(a, b);
        }
        for (int t = 0; t < 300; t++) {
            int letters = 1 + random.nextInt(5);
            check(word(random, random.nextInt(9), letters), word(random, random.nextInt(9), letters));
        }
        for (int t = 0; t < 60; t++) {
            int letters = 1 + random.nextInt(26);
            check(word(random, random.nextInt(120), letters), word(random, random.nextInt(120), letters));
        }
        expect(500, "a".repeat(500), "b".repeat(500));      // 500 replacements
        expect(500, "", "a".repeat(500));
        expect(499, "a", "a".repeat(500));
        String big = word(random, 500, 26);
        expect(0, big, big);
        check(big, word(random, 500, 26));
        check(word(random, 500, 2), word(random, 499, 2));
        System.out.println("PASS " + cases + " cases");
    }
}
