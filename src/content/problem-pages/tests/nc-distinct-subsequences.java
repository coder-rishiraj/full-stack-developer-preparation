import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Distinct Subsequences page (run by `npm run problems:verify`).
 * The expected number is computed exactly with BigInteger, from the end of both strings. For short strings it is
 * checked against a test of every choice of positions. A case is only accepted if its answer fits into an int,
 * as the statement promises; numbers inside a table may be far larger.
 * Slow rung: the plain recursion (method "count") only gets s with up to 22 letters.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

    /** For each letter of t from the last one on: rest[i] = ways to form the rest of t from s[i..]. */
    static BigInteger exact(String s, String t) {
        int m = s.length();
        BigInteger[] rest = new BigInteger[m + 1];
        Arrays.fill(rest, BigInteger.ONE);
        for (int j = t.length() - 1; j >= 0; j--) {
            BigInteger[] now = new BigInteger[m + 1];
            now[m] = BigInteger.ZERO;
            for (int i = m - 1; i >= 0; i--) {
                now[i] = s.charAt(i) == t.charAt(j) ? now[i + 1].add(rest[i + 1]) : now[i + 1];
            }
            rest = now;
        }
        return rest[0];
    }

    static int allChoices(String s, String t) {
        int found = 0;
        for (int mask = 0; mask < 1 << s.length(); mask++) {
            if (Integer.bitCount(mask) != t.length()) continue;
            StringBuilder kept = new StringBuilder();
            for (int i = 0; i < s.length(); i++) if ((mask >> i & 1) == 1) kept.append(s.charAt(i));
            if (kept.toString().equals(t)) found++;
        }
        return found;
    }

    static void check(String s, String t) {
        for (String x : new String[] {s, t}) {
            if (x.isEmpty() || x.length() > 1000 || !x.matches("[a-zA-Z]*")) throw new IllegalStateException("invalid string");
        }
        BigInteger want = exact(s, t);
        if (want.bitLength() > 31) throw new IllegalStateException("the answer does not fit into an int");
        if (slow && s.length() > 22) return;
        int got = new Solution().numDistinct(s, t);
        if (got != want.intValueExact()) {
            throw new AssertionError((s.length() > 60 ? "long input" : s + ", " + t) + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(int want, String s, String t) {
        if (!exact(s, t).equals(BigInteger.valueOf(want))) throw new IllegalStateException("bad expected value " + want);
        check(s, t);
    }

    static void refuse(String s, String t) {
        try {
            check(s, t);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static String word(Random random, int length, String letters) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < length; i++) s.append(letters.charAt(random.nextInt(letters.length())));
        return s.toString();
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("count")) slow = true;
        refuse("", "a");
        refuse("a", "");
        refuse("a".repeat(1001), "a");
        refuse("a1", "a");
        refuse("a".repeat(34), "a".repeat(17));             // 2,333,606,220 is too large

        // Examples, dry runs and edge cases
        expect(3, "rabbbit", "rabbit");
        expect(5, "babgbag", "bag");
        expect(3, "abab", "ab");
        expect(0, "ab", "abc");
        expect(1, "abc", "abc");
        expect(3, "aaa", "a");
        expect(0, "abc", "d");
        expect(0, "b", "bb");
        expect(3, "bbb", "bb");
        expect(1, "aA", "a");
        expect(1, "Zz", "Z");
        expect(184_756, "a".repeat(20), "a".repeat(10));
        // Small answers with huge numbers inside a table
        expect(1, "a".repeat(20) + "b" + "a".repeat(20), "a".repeat(20) + "b");
        expect(0, "a".repeat(1000), "a".repeat(500) + "b");
        expect(0, "a".repeat(1000), "b" + "a".repeat(499));
        expect(0, "a".repeat(28), "b" + "a".repeat(14));
        // Large answers
        expect(1_166_803_110, "a".repeat(33), "a".repeat(16));
        expect(499_500, "a".repeat(1000), "aa");
        // Largest inputs
        expect(1, "a".repeat(1000), "a".repeat(1000));
        expect(1000, "a".repeat(1000), "a".repeat(999));
        expect(1000, "a".repeat(1000), "a");
        expect(0, "a", "a".repeat(1000));

        Random random = new Random(115);
        for (int t = 0; t < 1500; t++) {
            String letters = "abA".substring(0, 1 + random.nextInt(3));
            String a = word(random, 1 + random.nextInt(11), letters), b = word(random, 1 + random.nextInt(5), letters);
            if (exact(a, b).intValueExact() != allChoices(a, b)) throw new IllegalStateException("the two references disagree");
            check(a, b);
        }
        String all = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
        int large = 0;
        for (int t = 0; t < 200; t++) {
            String letters = all.substring(0, 2 + random.nextInt(51));
            String a = word(random, 1 + random.nextInt(1000), letters);
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < a.length(); i++) if (random.nextInt(100) < 97) b.append(a.charAt(i));
            if (b.length() > 0 && exact(a, b.toString()).bitLength() <= 31) {
                check(a, b.toString());
                large++;
            }
        }
        if (large < 20) throw new IllegalStateException("too few large random cases: " + large);
        System.out.println("PASS " + cases + " cases");
    }
}
