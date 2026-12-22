import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Partition Labels page (run by `npm run problems:verify`).
 * Short strings are compared with a brute force over all 2^(n-1) sets of cuts, which also checks that
 * the best answer is unique. Longer ones are compared with bit masks: a cut is allowed if the letters
 * on its left and on its right have no common bit. The cubic rung needs about 10^7 comparisons for
 * its worst strings with 500 letters, so no rung has to be capped.
 */
class Tests {
    static int cases = 0;

    static void validate(String s) {
        if (s.length() < 1 || s.length() > 500) throw new IllegalStateException("bad length: " + s.length());
        for (char c : s.toCharArray()) {
            if (c < 'a' || c > 'z') throw new IllegalStateException("bad character: " + c);
        }
    }

    static int letters(String part) {
        int mask = 0;
        for (char c : part.toCharArray()) mask |= 1 << (c - 'a');
        return mask;
    }

    static List<Integer> byMasks(String s) {
        List<Integer> sizes = new ArrayList<>();
        int start = 0;
        for (int cut = 1; cut <= s.length(); cut++) {
            if ((letters(s.substring(0, cut)) & letters(s.substring(cut))) == 0) {
                sizes.add(cut - start);
                start = cut;
            }
        }
        return sizes;
    }

    static List<Integer> brute(String s) {
        int n = s.length(), ties = 0;
        List<Integer> best = new ArrayList<>();
        for (int cuts = 0; cuts < 1 << (n - 1); cuts++) {
            List<Integer> sizes = new ArrayList<>();
            int used = 0, start = 0;
            boolean ok = true;
            for (int i = 1; i <= n && ok; i++) {
                if (i == n || (cuts >> (i - 1) & 1) == 1) {
                    int mask = letters(s.substring(start, i));
                    ok = (used & mask) == 0;
                    used |= mask;
                    sizes.add(i - start);
                    start = i;
                }
            }
            if (!ok) continue;
            if (sizes.size() == best.size()) ties++;
            if (sizes.size() > best.size()) {
                best = sizes;
                ties = 0;
            }
        }
        if (ties > 0) throw new IllegalStateException("two best answers for " + s);
        return best;
    }

    static List<Integer> check(String s) {
        validate(s);
        List<Integer> want = byMasks(s);
        if (s.length() <= 10 && !brute(s).equals(want)) throw new IllegalStateException("the brute forces disagree on " + s);
        List<Integer> got = new Solution().partitionLabels(s);
        if (!want.equals(got)) throw new AssertionError(s + ": expected " + want + " but got " + got);
        cases++;
        return want;
    }

    static void check(String s, Integer... expected) {
        if (!check(s).equals(Arrays.asList(expected))) throw new IllegalStateException("bad expected value for " + s);
    }

    static void refuse(String s) {
        try {
            check(s);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s);
    }

    public static void main(String[] args) {
        refuse("");
        refuse("aB");
        refuse("a b");
        refuse("a".repeat(501));

        // Examples, dry runs, edge cases and mistakes on the page
        check("ababcbacadefegdehijhklij", 9, 7, 8);
        check("eccbbbbdec", 10);
        check("abacbddefe", 5, 2, 3);
        check("a", 1);
        check("zzzz", 4);
        check("abc", 1, 1, 1);
        check("abca", 4);
        check("abab", 4);
        check("aba", 3);
        check("ababcc", 4, 2);
        check("abcdefghijklmnopqrstuvwxyz", Collections.nCopies(26, 1).toArray(new Integer[0]));

        // The largest length: one letter, two blocks (slow for the first rungs), 26 blocks, one long span
        check("q".repeat(500), 500);
        check("a".repeat(250) + "b".repeat(250), 250, 250);
        check("a".repeat(167) + "b".repeat(333), 167, 333);
        check("a".repeat(499) + "b", 499, 1);
        check("a" + "b".repeat(498) + "a", 500);
        StringBuilder blocks = new StringBuilder();
        for (char c = 'z'; c >= 'a'; c--) blocks.append(String.valueOf(c).repeat(19));
        check(blocks.toString());

        // Every string with up to 7 characters over 4 letters
        for (int n = 1; n <= 7; n++) {
            for (int code = 0; code < 1 << 2 * n; code++) {
                char[] s = new char[n];
                for (int i = 0; i < n; i++) s[i] = (char) ('a' + (code >> 2 * i & 3));
                check(new String(s));
            }
        }
        // Random strings whose letters stay close together, so that there are several pieces
        Random random = new Random(254);
        for (int t = 0; t < 2_000; t++) {
            int n = 1 + random.nextInt(t % 40 == 0 ? 500 : 30), spread = 1 + random.nextInt(4);
            char[] s = new char[n];
            for (int i = 0; i < n; i++) s[i] = (char) ('a' + Math.min(25, i * 26 / n + random.nextInt(spread)));
            check(new String(s));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
