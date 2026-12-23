import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Repeating Substring page (run by `npm run problems:verify`).
 * Any longest repeating substring is accepted: the tests check that it occurs twice and that its length is right.
 * All strings over ab up to 9 letters and over abc up to 6 letters are checked against plain sets of substrings.
 * Large inputs (100,000 letters): known formulas for aaa…a, abab…ab and aaa…ab, and for random and Fibonacci
 * strings a separate list of suffixes, sorted with a comparator. It shares no code with the page.
 * Slow rungs are found by the name of a helper method and only get shorter strings:
 * "commonLetters" (all pairs) up to 500 letters, "fillRow" (one row per start) up to 5,000.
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

    /** The length of the longest repeating substring, by definition. */
    static int plain(String s) {
        for (int length = s.length() - 1; length > 0; length--) {
            for (int i = 0; i + length <= s.length(); i++) {
                if (s.indexOf(s.substring(i, i + length), i + 1) >= 0) return length;
            }
        }
        return 0;
    }

    static int bySuffixes(String s) {
        int best = 0;
        for (int same : new Suffixes(s).same) best = Math.max(best, same);
        return best;
    }

    /** Null if the answer is right, otherwise what is wrong. */
    static String judge(String s, int length, String answer) {
        if (length == 0) return answer.equals("-1") ? null : "expected -1";
        if (answer.length() != length) return "expected length " + length + " but got " + answer.length();
        int first = s.indexOf(answer);
        return first >= 0 && s.indexOf(answer, first + 1) >= 0 ? null : "does not occur twice";
    }

    static void check(String s, int length) throws Exception {
        guard(s);
        if (s.length() > longest) return;
        String answer = run(s + "\n").trim(), wrong = judge(s, length, answer);
        if (wrong != null) throw new AssertionError(s.substring(0, Math.min(30, s.length())) + ": " + wrong);
        cases++;
    }

    static void exact(String s, String expected) throws Exception {
        if (judge(s, plain(s), expected) != null) throw new IllegalStateException("bad expected value: " + s);
        check(s, plain(s));
        if (!run(s + "\n").trim().equals(expected)) throw new AssertionError(s + ": expected " + expected);
    }

    static void refuse(String s) throws Exception {
        try {
            check(s, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("commonLetters")) longest = 500;
            if (m.getName().equals("fillRow")) longest = 5_000;
        }
        refuse("");
        refuse("aBa");
        refuse("a b");
        if (judge("banana", 3, "nan") == null || judge("banana", 3, "an") == null || judge("aabb", 1, "c") == null
            || judge("abc", 0, "a") == null) throw new AssertionError("the judge accepts a wrong answer");
        // Examples, dry runs and edge cases with one right answer
        exact("cabababc", "abab");
        exact("banana", "ana");
        exact("a", "-1");
        exact("abc", "-1");
        exact("aaaa", "aaa");
        exact("xyzabxyz", "xyz");
        exact("pvkkexhpapehpzkuh", "hp");
        check("aabb", 1);
        check("abcdefghijklmnopqrstuvwxyz", 0);
        for (int length = 1; length <= 9; length++) for (String s : all(2, length)) check(s, plain(s));
        for (int length = 1; length <= 6; length++) for (String s : all(3, length)) check(s, plain(s));
        Random random = new Random(2106);
        for (int round = 0; round < 300; round++) {
            String s = random(random, 1 + random.nextInt(60), 1 + random.nextInt(5));
            check(s, plain(s));
        }
        for (int n : new int[] {500, 5_000, 100_000}) {
            check("a".repeat(n), n - 1);
            check("ab".repeat(n / 2), n - 2);
            check("a".repeat(n - 1) + "b", n - 2);
            for (int letters : new int[] {2, 26}) {
                String s = random(random, n, letters);
                check(s, bySuffixes(s));
            }
            String block = random(random, n / 4, 26);       // planted at the start and at the end
            String s = block + random(random, n - 2 * block.length(), 26) + block;
            check(s, bySuffixes(s));
        }
        String fib = fibonacci(28_657);
        check(fib, bySuffixes(fib));
        check(fib.substring(0, 5_000), bySuffixes(fib.substring(0, 5_000)));
        System.out.println("PASS " + cases + " cases");
    }
}
