import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Palindrome Partitioning page (run by `npm run problems:verify`).
 * The answer may come in any order, so it is compared as a set, and no partition may appear twice.
 * The slowest approach tries all 2^(n - 1) ways to cut, 32,768 for n = 16, so every approach gets
 * every case. The expected answer comes from an independent method: peel the LAST piece off the
 * string, test it by reversing it, and combine it with all answers for what stands in front.
 */
class Tests {
    static int cases = 0;

    static void guard(String s) {
        if (!s.matches("[a-z]{1,16}")) throw new IllegalStateException("bad test case: '" + s + "'");
    }

    static List<List<String>> brute(String s) {
        List<List<String>> all = new ArrayList<>();
        if (s.isEmpty()) {
            all.add(new ArrayList<>());
            return all;
        }
        for (int cut = 0; cut < s.length(); cut++) {
            String last = s.substring(cut);
            if (!new StringBuilder(last).reverse().toString().equals(last)) continue;
            for (List<String> front : brute(s.substring(0, cut))) {
                front.add(last);
                all.add(front);
            }
        }
        return all;
    }

    static void check(String s, Set<List<String>> expected) {
        guard(s);
        List<List<String>> got = new Solution().partition(s);
        if (got.size() != expected.size()) {
            throw new AssertionError(s + ": expected " + expected.size() + " partitions, got " + got.size());
        }
        if (!new HashSet<>(got).equals(expected)) throw new AssertionError(s + ": wrong partitions");
        got.get(0).set(0, "?");                  // the lists must be independent copies
        for (int i = 1; i < got.size(); i++) {
            if (got.get(i).contains("?")) throw new AssertionError(s + ": lists are shared");
        }
        cases++;
    }

    static void check(String s, int size) {
        guard(s);
        Set<List<String>> expected = new HashSet<>(brute(s));
        if (expected.size() != size) throw new IllegalStateException("bad expected size for " + s);
        check(s, expected);
    }

    static void mustReject(String s) {
        try {
            guard(s);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted '" + s + "'");
    }

    public static void main(String[] args) {
        for (String bad : new String[] {"", "aaaaaaaaaaaaaaaaa", "Aa", "a a", "1"}) mustReject(bad);

        check("aab", Set.of(List.of("a", "a", "b"), List.of("aa", "b")));
        check("a", Set.of(List.of("a")));
        check("noon", Set.of(List.of("n", "o", "o", "n"), List.of("n", "oo", "n"), List.of("noon")));
        check("ab", Set.of(List.of("a", "b")));
        check("aa", 2);                          // edge cases and traces
        check("aaa", 4);
        check("aba", 2);
        check("abc", 1);
        check("abcdefghijklmnop", 1);
        check("aaaaaaaaaaaaaaaa", 32768);
        check("aaaaaaaabaaaaaaa", new HashSet<>(brute("aaaaaaaabaaaaaaa")).size());
        check("abababababababab", new HashSet<>(brute("abababababababab")).size());
        check("abcdefghhgfedcba", 9);
        check("zzzzzzzzzzzzzzza", 16384);

        Random random = new Random(131);
        for (int round = 0; round < 300; round++) {
            int n = 1 + random.nextInt(11), kinds = 1 + random.nextInt(4);
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < n; i++) s.append((char) ('a' + random.nextInt(kinds)));
            check(s.toString(), new HashSet<>(brute(s.toString())));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
