import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Reorganize String page (run by `npm run problems:verify`).
 * Any valid rearrangement is accepted: the same letters, and no two equal neighbours. Whether one
 * exists is decided by a search over (letters left, last letter) for small inputs. For long strings
 * it is known from the way the input was made. The rung that tries arrangements (method "place")
 * only gets strings of at most 10 letters, and one long string that it solves without a wrong turn.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

    static void requireValid(String s) {
        if (!s.matches("[a-z]{1,500}")) throw new IllegalStateException("bad test case: " + s);
    }

    /** Can the letters in `left` follow after `last` (-1: nothing yet)? */
    static boolean exists(int[] left, int last, Map<String, Boolean> known) {
        boolean empty = true;
        for (int c : left) empty &= c == 0;
        if (empty) return true;
        String key = Arrays.toString(left) + last;
        Boolean before = known.get(key);
        if (before != null) return before;
        boolean found = false;
        for (int c = 0; c < left.length && !found; c++) {
            if (c == last || left[c] == 0) continue;
            left[c]--;
            found = exists(left, c, known);
            left[c]++;
        }
        known.put(key, found);
        return found;
    }

    static boolean exists(String s) {
        return exists(counts(s), -1, new HashMap<>());
    }

    static int[] counts(String s) {
        int[] count = new int[26];
        for (char ch : s.toCharArray()) count[ch - 'a']++;
        return count;
    }

    static void check(String s, boolean possible) {
        requireValid(s);
        String name = s.length() > 40 ? s.length() + " letters" : s;
        String got = new Solution().reorganizeString(s);
        if (got == null) throw new AssertionError(name + ": got null");
        if (!possible) {
            if (!got.isEmpty()) throw new AssertionError(name + ": expected \"\" but got " + got);
        } else {
            if (!Arrays.equals(counts(s), counts(got))) throw new AssertionError(name + ": other letters in " + got);
            for (int i = 1; i < got.length(); i++) {
                if (got.charAt(i) == got.charAt(i - 1)) throw new AssertionError(name + ": equal neighbours in " + got);
            }
        }
        cases++;
    }

    static void small(String s) {
        check(s, exists(s));
    }

    static void small(String s, boolean expected) {
        if (exists(s) != expected) throw new IllegalStateException("wrong expected value for " + s);
        check(s, expected);
    }

    static void refuse(String s) {
        try {
            requireValid(s);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s);
    }

    static String shuffle(String s, Random random) {
        char[] a = s.toCharArray();
        for (int i = a.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            char x = a[i];
            a[i] = a[j];
            a[j] = x;
        }
        return new String(a);
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("place")) slow = true;
        refuse("");
        refuse("aBc");
        refuse("a".repeat(501));

        // Examples, dry run, edge cases and traces on the page
        small("aab", true);
        small("aaab", false);
        small("aaabbcc", true);
        small("a", true);
        small("aa", false);
        small("ab", true);
        small("aabb", true);
        small("abb", true);
        small("aabbb", true);
        small("vvvlo", true);
        small("aabbccc", true);

        // Every string over three letters up to length 7
        for (int n = 1, total = 3; n <= 7; n++, total *= 3) {
            for (int code = 0; code < total; code++) {
                char[] s = new char[n];
                for (int i = 0, rest = code; i < n; i++, rest /= 3) s[i] = (char) ('a' + rest % 3);
                small(new String(s));
            }
        }
        check("ab".repeat(250), true);
        Random random = new Random(211);
        for (int t = 0; t < 400; t++) {
            char[] s = new char[1 + random.nextInt(10)];
            for (int i = 0; i < s.length; i++) s[i] = (char) ('a' + (random.nextBoolean() ? 0 : random.nextInt(6)));
            small(new String(s));
        }
        if (!slow) {
            // The limit exactly, and one copy too many, at the largest sizes
            check(shuffle("z".repeat(250) + "a".repeat(250), random), true);
            check(shuffle("z".repeat(251) + "a".repeat(249), random), false);
            check(shuffle("m".repeat(250) + "abcde".repeat(49) + "abcd", random), true);   // 499 letters
            check(shuffle("m".repeat(251) + "abcde".repeat(49) + "abc", random), false);   // 499 letters
            check("q".repeat(500), false);
            check("abcdefghijklmnopqrstuvwxyz".repeat(19) + "zzzzzz", true);
            for (int t = 0; t < 2000; t++) {
                // Taken from a valid arrangement, so one exists
                char[] s = new char[1 + random.nextInt(500)];
                int letters = 2 + random.nextInt(25);
                for (int i = 0; i < s.length; i++) {
                    do {
                        s[i] = (char) ('a' + (random.nextInt(3) > 0 ? 0 : random.nextInt(letters)));
                    } while (i > 0 && s[i] == s[i - 1]);
                }
                check(shuffle(new String(s), random), true);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
