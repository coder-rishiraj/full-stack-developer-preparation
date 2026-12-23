import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.TreeSet;

/**
 * Tests for every "public class Main" on the Substring Order I page (run by `npm run problems:verify`).
 * For short strings, every legal k is asked.
 * All strings over ab up to 9 letters and over abc up to 6 letters are checked against plain sets of substrings.
 * Large inputs (100,000 letters): known formulas for aaa…a, abab…ab and aaa…ab, and for random and Fibonacci
 * strings a separate list of suffixes, sorted with a comparator. It shares no code with the page.
 * Slow rungs are found by the name of a helper method and only get shorter strings:
 * "collect" (a sorted set) up to 300 letters, "insertSuffix" (a trie) up to 1,500.
 */
class Tests {
    static int cases = 0;
    static int longest = 100_000;                           // longest string that this program gets

    static String run(String input) throws Exception {
        InputStream oldIn = System.in;
        PrintStream oldOut = System.out;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.US_ASCII)));
            System.setOut(new PrintStream(buf, true, "US-ASCII"));
            Main.main(new String[0]);
        } finally {
            System.setIn(oldIn);
            System.setOut(oldOut);
        }
        return buf.toString("US-ASCII");
    }

    static void guard(String s) {
        if (s.length() < 1 || s.length() > 100_000) throw new IllegalStateException("bad length: " + s.length());
        for (char c : s.toCharArray()) if (c < 'a' || c > 'z') throw new IllegalStateException("bad letter: " + c);
    }

    /** A sorted list of all suffixes and the common beginnings of neighbours, made by comparing letters or hashes. */
    static class Suffixes {
        final Integer[] start;
        final int[] same;

        Suffixes(String s) {
            int n = s.length();
            long[] hash = new long[n + 1], power = new long[n + 1];
            power[0] = 1;
            for (int i = 0; i < n; i++) {
                hash[i + 1] = (hash[i] * 1_000_003 + s.charAt(i)) % 2_147_483_647L;
                power[i + 1] = power[i] * 1_000_003 % 2_147_483_647L;
            }
            start = new Integer[n];
            for (int i = 0; i < n; i++) start[i] = i;
            Arrays.sort(start, (a, b) -> {
                int c = common(s, hash, power, a, b);
                if (Math.max(a, b) + c == n) return b - a;  // the shorter suffix is the smaller one
                return s.charAt(a + c) - s.charAt(b + c);
            });
            same = new int[n];
            for (int j = 1; j < n; j++) same[j] = common(s, hash, power, start[j - 1], start[j]);
        }

        static int common(String s, long[] hash, long[] power, int a, int b) {
            int most = s.length() - Math.max(a, b), c = 0;
            if (a == b) return most;
            while (c < most && c < 40 && s.charAt(a + c) == s.charAt(b + c)) c++;
            if (c < 40) return c;
            int yes = c, no = most + 1;
            while (no - yes > 1) {
                int mid = (yes + no) / 2;
                if (part(hash, power, a, mid) == part(hash, power, b, mid)) yes = mid;
                else no = mid;
            }
            return yes;
        }

        static long part(long[] hash, long[] power, int from, int length) {
            long h = (hash[from + length] - hash[from] * power[length]) % 2_147_483_647L;
            return h < 0 ? h + 2_147_483_647L : h;
        }
    }

    /** All strings over the first `letters` letters with this length. */
    static String[] all(int letters, int length) {
        int size = (int) Math.round(Math.pow(letters, length));
        String[] out = new String[size];
        for (int code = 0; code < size; code++) {
            char[] t = new char[length];
            for (int i = 0, rest = code; i < length; i++, rest /= letters) t[i] = (char) ('a' + rest % letters);
            out[code] = new String(t);
        }
        return out;
    }

    static String random(Random random, int n, int letters) {
        char[] t = new char[n];
        for (int i = 0; i < n; i++) t[i] = (char) ('a' + random.nextInt(letters));
        return new String(t);
    }

    static String fibonacci(int n) {
        String a = "a", b = "ab";
        while (b.length() < n) {
            String next = b + a;
            a = b;
            b = next;
        }
        return b.substring(0, n);
    }

    static String[] plain(String s) {
        TreeSet<String> sorted = new TreeSet<>();
        for (int i = 0; i < s.length(); i++) for (int j = i + 1; j <= s.length(); j++) sorted.add(s.substring(i, j));
        return sorted.toArray(new String[0]);
    }

    static void check(String s, long k, String expected) throws Exception {
        guard(s);
        if (k < 1 || k > (long) s.length() * (s.length() + 1) / 2) throw new IllegalStateException("bad k: " + k);
        if (s.length() <= 100) {
            String[] sorted = plain(s);
            if (k > sorted.length) throw new IllegalStateException("k is larger than the number of substrings");
            if (!sorted[(int) k - 1].equals(expected)) throw new IllegalStateException("bad expected value: " + s);
        }
        if (s.length() > longest) return;
        String got = run(s + "\n" + k + "\n").trim();
        if (!got.equals(expected)) {
            throw new AssertionError(s.substring(0, Math.min(30, s.length())) + ", k = " + k + ": expected length "
                + expected.length() + " but got " + got.substring(0, Math.min(30, got.length())));
        }
        cases++;
    }

    static void every(String s) throws Exception {
        String[] sorted = plain(s);
        for (int k = 1; k <= sorted.length; k++) check(s, k, sorted[k - 1]);
    }

    /** First, last and some other k, with the answers taken from the separate list of suffixes. */
    static void some(String s, Random random, int rounds) throws Exception {
        Suffixes list = new Suffixes(s);
        int n = s.length();
        long total = 0;
        for (int j = 0; j < n; j++) total += n - list.start[j] - list.same[j];
        for (int round = 0; round < rounds; round++) {
            long k = round == 0 ? 1 : round == 1 ? total : 1 + (long) (random.nextDouble() * total), rest = k;
            for (int j = 0; j < n; j++) {
                int from = list.start[j], fresh = n - from - list.same[j];
                if (rest <= fresh) {
                    check(s, k, s.substring(from, from + list.same[j] + (int) rest));
                    break;
                }
                rest -= fresh;
            }
        }
    }

    static void refuse(String s, long k, String expected) throws Exception {
        try {
            check(s, k, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("collect")) longest = 300;
            if (m.getName().equals("insertSuffix")) longest = 1_500;
        }
        refuse("", 1, "");
        refuse("aBa", 1, "a");
        refuse("abaa", 0, "a");
        refuse("abaa", 9, "baa");                           // only 8 different substrings
        refuse("abaa", 2, "ab");
        // Examples, dry runs and edge cases
        check("babaacbaab", 10, "aba");
        check("abaab", 6, "abaa");
        check("abaab", 1, "a");
        check("abaab", 11, "baab");
        check("a", 1, "a");
        check("aaa", 3, "aaa");
        check("cba", 6, "cba");
        check("abaab", 7, "abaab");
        check("abaab", 8, "b");
        check("ababbaaabbabaabaabbaababa", 10, "aaabbabaab");
        check("rmnxvouggsdgespsltsldcvkxtg", 33, "esps");
        for (int length = 1; length <= 7; length++) for (String s : all(2, length)) every(s);
        for (int length = 1; length <= 5; length++) for (String s : all(3, length)) every(s);
        Random random = new Random(2108);
        for (int round = 0; round < 300; round++) {
            String s = random(random, 1 + random.nextInt(60), 1 + random.nextInt(5));
            String[] sorted = plain(s);
            int k = 1 + random.nextInt(sorted.length);
            check(s, k, sorted[k - 1]);
        }
        for (int n : new int[] {300, 1_500, 100_000}) {
            check("a".repeat(n), n, "a".repeat(n));
            check("a".repeat(n), n / 3, "a".repeat(n / 3));
            check("ab".repeat(n / 2), n, "ab".repeat(n / 2));
            check("ab".repeat(n / 2), n + 4, "baba");
            check("a".repeat(n - 1) + "b", 2, "aa");
            some(random(random, n, 2), random, 5);
            some(random(random, n, 26), random, 5);
        }
        some(fibonacci(28_657), random, 4);
        some(fibonacci(1_500), random, 4);
        System.out.println("PASS " + cases + " cases");
    }
}
