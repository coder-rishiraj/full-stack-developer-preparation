import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Interleaving String page (run by `npm run problems:verify`).
 * Short inputs are compared with the set of all mixes. Longer ones are compared with a walk over s3 that keeps
 * the set of possible numbers of letters used from s1; it shares no table with the page.
 * Slow rung: the plain recursion (method "weave") only gets s3 with up to 24 letters.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

    static void allMixes(String a, String b, String done, Set<String> out) {
        if (a.isEmpty() || b.isEmpty()) {
            out.add(done + a + b);
            return;
        }
        allMixes(a.substring(1), b, done + a.charAt(0), out);
        allMixes(a, b.substring(1), done + b.charAt(0), out);
    }

    static boolean byLetters(String a, String b, String c) {
        if (a.length() + b.length() != c.length()) return false;
        Set<Integer> used = new HashSet<>();
        used.add(0);
        for (int k = 0; k < c.length(); k++) {
            Set<Integer> next = new HashSet<>();
            for (int i : used) {
                int j = k - i;
                if (i < a.length() && a.charAt(i) == c.charAt(k)) next.add(i + 1);
                if (j < b.length() && b.charAt(j) == c.charAt(k)) next.add(i);
            }
            used = next;
        }
        return used.contains(a.length());
    }

    static void check(String a, String b, String c) {
        if (a.length() > 100 || b.length() > 100 || c.length() > 200 || !(a + b + c).matches("[a-z]*")) {
            throw new IllegalStateException("invalid case");
        }
        boolean want = byLetters(a, b, c);
        if (a.length() + b.length() <= 12) {
            Set<String> mixes = new HashSet<>();
            allMixes(a, b, "", mixes);
            if (mixes.contains(c) != want) throw new IllegalStateException("the two references disagree");
        }
        if (slow && c.length() > 24) return;
        boolean got = new Solution().isInterleave(a, b, c);
        if (got != want) throw new AssertionError(a + " + " + b + " -> " + c + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(boolean want, String a, String b, String c) {
        if (byLetters(a, b, c) != want) throw new IllegalStateException("bad expected value for " + c);
        check(a, b, c);
    }

    static void refuse(String a, String b, String c) {
        try {
            check(a, b, c);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static String word(Random random, int length, int letters) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < length; i++) s.append((char) ('a' + random.nextInt(letters)));
        return s.toString();
    }

    /** A random mix; with `damage`, two letters are exchanged afterwards. */
    static String mix(Random random, String a, String b, boolean damage) {
        StringBuilder s = new StringBuilder();
        int i = 0, j = 0;
        while (i < a.length() || j < b.length()) {
            if (j == b.length() || i < a.length() && random.nextBoolean()) s.append(a.charAt(i++));
            else s.append(b.charAt(j++));
        }
        if (damage && s.length() > 1) {
            int x = random.nextInt(s.length()), y = random.nextInt(s.length());
            char c = s.charAt(x);
            s.setCharAt(x, s.charAt(y));
            s.setCharAt(y, c);
        }
        return s.toString();
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("weave")) slow = true;
        refuse("a".repeat(101), "", "a");
        refuse("", "a".repeat(101), "a");
        refuse("", "", "a".repeat(201));
        refuse("A", "b", "Ab");

        // Examples, dry runs and edge cases
        expect(true, "aabcc", "dbbca", "aadbbcbcac");
        expect(false, "aabcc", "dbbca", "aadbbbaccc");
        expect(true, "", "", "");
        expect(true, "aba", "aab", "abaaba");
        expect(false, "aab", "aac", "aaaabb");
        expect(true, "a", "ab", "aba");
        expect(true, "ab", "a", "aba");
        expect(true, "", "abc", "abc");
        expect(true, "abc", "", "abc");
        expect(false, "", "abc", "acb");
        expect(false, "a", "b", "abc");
        expect(false, "a", "b", "a");
        expect(false, "", "", "a");
        expect(false, "a", "", "");
        expect(false, "a", "b", "bb");
        expect(false, "a".repeat(10) + "bc", "a".repeat(10) + "bc", "a".repeat(20) + "bccb");
        expect(false, "a".repeat(98) + "bc", "a".repeat(98) + "bc", "a".repeat(196) + "bccb");
        expect(true, "a".repeat(100), "a".repeat(100), "a".repeat(200));
        expect(false, "a".repeat(100), "a".repeat(100), "a".repeat(199) + "b");
        expect(true, "a".repeat(100), "", "a".repeat(100));
        expect(false, "", "a".repeat(100), "a".repeat(200));

        Random random = new Random(97);
        for (int t = 0; t < 3000; t++) {
            int letters = 1 + random.nextInt(3);
            String a = word(random, random.nextInt(7), letters), b = word(random, random.nextInt(7), letters);
            String c = random.nextInt(4) == 0 ? word(random, a.length() + b.length(), letters) : mix(random, a, b, random.nextBoolean());
            check(a, b, c);
        }
        for (int t = 0; t < 300; t++) {
            int letters = 1 + random.nextInt(4);
            String a = word(random, random.nextInt(101), letters), b = word(random, random.nextInt(101), letters);
            check(a, b, mix(random, a, b, t % 2 == 0));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
