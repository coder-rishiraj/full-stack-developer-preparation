import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Substring Distribution page (run by `npm run problems:verify`).
 * The answer is one line with n numbers.
 * All strings over ab up to 9 letters and over abc up to 6 letters are checked against plain sets of substrings.
 * Large inputs (100,000 letters): known formulas for aaa…a, abab…ab and aaa…ab, and for random and Fibonacci
 * strings a separate list of suffixes, sorted with a comparator. It shares no code with the page.
 * Slow rungs are found by the name of a helper method and only get shorter strings:
 * "countDistinct" (a set of strings per length) up to 300 letters, "extendNames" (n rounds) up to 5,000.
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

    static int[] plain(String s) {
        int[] count = new int[s.length()];
        for (int length = 1; length <= s.length(); length++) {
            Set<String> seen = new HashSet<>();
            for (int i = 0; i + length <= s.length(); i++) seen.add(s.substring(i, i + length));
            count[length - 1] = seen.size();
        }
        return count;
    }

    /** From the separate list of suffixes: windows of a length, minus those that repeat the neighbour before. */
    static int[] bySuffixes(String s) {
        int n = s.length();
        int[] exactly = new int[n + 1], count = new int[n];
        for (int same : new Suffixes(s).same) exactly[same]++;
        for (int length = n, atLeast = 0; length >= 1; length--) {
            atLeast += exactly[length];
            count[length - 1] = n - length + 1 - atLeast;
        }
        return count;
    }

    static void check(String s, int... expected) throws Exception {
        guard(s);
        if (s.length() != expected.length || s.length() <= 100 && !Arrays.equals(plain(s), expected)) {
            throw new IllegalStateException("bad expected value: " + s);
        }
        if (s.length() > longest) return;
        String[] got = run(s + "\n").trim().split("\\s+");
        if (got.length != expected.length) throw new AssertionError("expected " + expected.length + " numbers, got " + got.length);
        for (int i = 0; i < got.length; i++) {
            if (!got[i].equals("" + expected[i])) {
                throw new AssertionError(s.substring(0, Math.min(30, s.length())) + ", length " + (i + 1) + ": expected "
                    + expected[i] + " but got " + got[i]);
            }
        }
        cases++;
    }

    static int[] twoThenOne(int n) {
        int[] count = new int[n];
        Arrays.fill(count, 2);
        count[n - 1] = 1;
        return count;
    }

    static void refuse(String s, int... expected) throws Exception {
        try {
            check(s, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("countDistinct")) longest = 300;
            if (m.getName().equals("extendNames")) longest = 5_000;
        }
        refuse("");
        refuse("aBa", 2, 2, 1);
        refuse("abab", 2, 2, 2);
        refuse("abab", 4, 3, 2, 1);
        // Examples, dry runs and edge cases
        check("abab", 2, 2, 2, 1);
        check("aabaa", 2, 3, 3, 2, 1);
        check("a", 1);
        check("aaaa", 1, 1, 1, 1);
        check("abcd", 4, 3, 2, 1);
        check("abcabc", 3, 3, 3, 3, 2, 1);
        check("abb", 2, 2, 1);
        check("aaaaaaaaa", 1, 1, 1, 1, 1, 1, 1, 1, 1);
        check("dfgfglrisgdsdgskd", 8, 15, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        for (int length = 1; length <= 9; length++) for (String s : all(2, length)) check(s, plain(s));
        for (int length = 1; length <= 6; length++) for (String s : all(3, length)) check(s, plain(s));
        Random random = new Random(2110);
        for (int round = 0; round < 300; round++) {
            String s = random(random, 1 + random.nextInt(60), 1 + random.nextInt(5));
            check(s, plain(s));
        }
        for (int n : new int[] {300, 5_000, 100_000}) {
            int[] ones = new int[n];
            Arrays.fill(ones, 1);
            check("a".repeat(n), ones);
            check("ab".repeat(n / 2), twoThenOne(n));
            check("a".repeat(n - 1) + "b", twoThenOne(n));
            for (int letters : new int[] {2, 26}) {
                String s = random(random, n, letters);
                check(s, bySuffixes(s));
            }
        }
        String fib = fibonacci(28_657);
        check(fib, bySuffixes(fib));
        check(fib.substring(0, 5_000), bySuffixes(fib.substring(0, 5_000)));
        System.out.println("PASS " + cases + " cases");
    }
}
