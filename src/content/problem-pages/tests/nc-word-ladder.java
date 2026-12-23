import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Word Ladder page (run by `npm run problems:verify`).
 * The expected length comes from a table of all distances between the words (Floyd-Warshall) for small lists,
 * and from the construction for large ones. No rung is slow: comparing all pairs of 5,000 words
 * takes at most about 12.5 million comparisons, so every version gets the largest lists.
 */
class Tests {
    static int cases = 0;

    static boolean neighbours(String a, String b) {
        int different = 0;
        for (int i = 0; i < a.length(); i++) if (a.charAt(i) != b.charAt(i)) different++;
        return different == 1;
    }

    static int brute(String begin, String end, List<String> list) {
        List<String> words = new ArrayList<>(list);
        if (!words.contains(end)) return 0;
        if (!words.contains(begin)) words.add(begin);
        int n = words.size(), far = 1_000_000;
        int[][] d = new int[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) d[i][j] = i == j ? 0 : neighbours(words.get(i), words.get(j)) ? 1 : far;
        }
        for (int k = 0; k < n; k++) {
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) d[i][j] = Math.min(d[i][j], d[i][k] + d[k][j]);
            }
        }
        int steps = d[words.indexOf(begin)][words.indexOf(end)];
        return steps >= far ? 0 : steps + 1;
    }

    static void check(String begin, String end, List<String> list, int expected) {
        Set<String> different = new HashSet<>(list);
        boolean fine = list.size() >= 1 && list.size() <= 5000 && different.size() == list.size() && !begin.equals(end);
        List<String> all = new ArrayList<>(list);
        all.add(begin);
        all.add(end);
        for (String w : all) fine &= w.length() == begin.length() && w.length() <= 10 && w.matches("[a-z]+");
        if (!fine) throw new IllegalStateException("bad test case");
        if (list.size() <= 60 && brute(begin, end, list) != expected) throw new IllegalStateException("wrong expected value " + expected);
        List<String> before = List.copyOf(list);
        int got = new Solution().ladderLength(begin, end, list);
        if (got != expected) throw new AssertionError(begin + " -> " + end + " with " + list.size() + " words: expected " + expected + " but got " + got);
        if (!before.equals(list)) throw new AssertionError("the word list was changed");
        cases++;
    }

    static void check(String begin, String end, int expected, String... list) {
        check(begin, end, new ArrayList<>(Arrays.asList(list)), expected);
    }

    static void refuse(Runnable attempt) {
        try {
            attempt.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        refuse(() -> check("hot", "hot", 1, "hot"));
        refuse(() -> check("hit", "hot", 2, "hot", "hot"));
        refuse(() -> check("hit", "cold", 0, "cold"));
        refuse(() -> check("hit", "hot", 3, "hot"));

        // Examples, dry runs and edge cases on the page
        check("hit", "cog", 5, "hot", "dot", "dog", "lot", "log", "cog");
        check("hit", "cog", 0, "hot", "dot", "dog", "lot", "log");
        check("a", "c", 2, "a", "b", "c");
        check("hot", "dog", 0, "hot", "dog");
        check("hot", "dog", 3, "hot", "dog", "dot");
        check("hit", "hot", 2, "hot");
        check("aa", "bb", 3, "ab", "bb", "aa");
        check("cat", "dog", 4, "cot", "cog", "dog", "dat", "dot");
        // Large lists: all 1,024 words over {a, b} of length 10
        List<String> bits = new ArrayList<>();
        for (int i = 0; i < 1024; i++) {
            StringBuilder w = new StringBuilder();
            for (int j = 0; j < 10; j++) w.append((i >> j & 1) == 0 ? 'a' : 'b');
            bits.add(w.toString());
        }
        check("aaaaaaaaaa", "bbbbbbbbbb", new ArrayList<>(bits), 11);
        check("aaaaaaaaaa", "zzzzzzzzzz", new ArrayList<>(bits), 0);
        // A long ladder without shortcuts: aa, ab, bb, bc, cc, ... zz in each pair of positions
        List<String> chain = new ArrayList<>();
        char[] w = "aaaaaaaaaa".toCharArray();
        for (int pair = 0; pair < 10; pair += 2) {
            while (w[pair] < 'z') {
                w[w[pair] == w[pair + 1] ? pair + 1 : pair]++;
                chain.add(new String(w));
            }
        }
        check("aaaaaaaaaa", "zzzzzzzzzz", chain, 251);
        // 5,000 words of length 4 over ten letters, and 5,000 words without any ladder to the end
        Random random = new Random(127);
        for (int t = 0; t < 3; t++) {
            Set<String> set = new HashSet<>();
            while (set.size() < 4_998) set.add(word(random, 4, 10));
            set.add("aaaa");
            set.add("jjjj");
            List<String> list = new ArrayList<>(new java.util.TreeSet<>(set));
            check("aaaa", "jjjj", list, layers("aaaa", "jjjj", list));
        }
        Set<String> far = new HashSet<>();
        while (far.size() < 4_999) far.add(word(random, 9, 3) + "a");
        List<String> list = new ArrayList<>(far);
        list.add("aaaaaaaaaz");
        check("zzzzzzzzzy", "aaaaaaaaaz", list, layers("zzzzzzzzzy", "aaaaaaaaaz", list));
        // Small random lists
        for (int t = 0; t < 6_000; t++) {
            int length = 1 + random.nextInt(4), letters = 2 + random.nextInt(3);
            Set<String> set = new HashSet<>();
            for (int i = 1 + random.nextInt(14); i > 0; i--) set.add(word(random, length, letters));
            String begin = word(random, length, letters), end = word(random, length, letters);
            if (begin.equals(end)) continue;
            List<String> small = new ArrayList<>(set);
            check(begin, end, small, brute(begin, end, small));
        }
        System.out.println("PASS " + cases + " cases");
    }

    static String word(Random random, int length, int letters) {
        StringBuilder w = new StringBuilder();
        for (int i = 0; i < length; i++) w.append((char) ('a' + random.nextInt(letters)));
        return w.toString();
    }

    /** Distances by repeated rounds: a word gets round r + 1 if a neighbour has round r. */
    static int layers(String begin, String end, List<String> list) {
        int[] round = new int[list.size()];
        List<String> last = List.of(begin);
        for (int r = 2; !last.isEmpty(); r++) {
            List<String> next = new ArrayList<>();
            for (int i = 0; i < round.length; i++) {
                if (round[i] != 0) continue;
                for (String w : last) {
                    if (neighbours(w, list.get(i))) {
                        round[i] = r;
                        next.add(list.get(i));
                        break;
                    }
                }
            }
            last = next;
        }
        return Math.max(0, round[list.indexOf(end)]);
    }
}
