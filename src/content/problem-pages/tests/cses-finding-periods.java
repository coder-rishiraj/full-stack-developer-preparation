import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Finding Periods page (run by `npm run problems:verify`).
 * The reference shifts the string against itself and counts its comparisons. For large inputs on which that
 * would take more than 300 million comparisons, the right answer is known from the way the string is built.
 * Slow rung: the program with the method "repeats" only gets inputs that need at most 100 million
 * comparisons. All others get every input, also n = 1,000,000.
 */
class Tests {
    static int cases = 0;
    static long mostSteps = Long.MAX_VALUE;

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

    static String brief(String s) {
        return s.length() <= 60 ? s : s.substring(0, 30) + "... (" + s.length() + " letters)";
    }

    static boolean letters(String s, int most) {
        if (s.length() < 1 || s.length() > most) return false;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) < 'a' || s.charAt(i) > 'z') return false;
        return true;
    }

    static String random(Random random, int n, int alphabet) {
        char[] s = new char[n];
        for (int i = 0; i < n; i++) s[i] = (char) ('a' + random.nextInt(alphabet));
        return new String(s);
    }

    /** a, ab, aba, abaab, abaababa, ...: the first n letters. */
    static String fibonacci(int n) {
        StringBuilder now = new StringBuilder("ab");
        int before = 1;
        while (now.length() < n) {
            int length = now.length();
            now.append(now, 0, before);
            before = length;
        }
        return now.substring(0, n);
    }

    /** The number-th string of this length over the first letters of the alphabet. */
    static String word(int number, int length, int alphabet) {
        char[] s = new char[length];
        for (int i = 0; i < length; i++, number /= alphabet) s[i] = (char) ('a' + number % alphabet);
        return new String(s);
    }

    /** All period lengths, or null if that takes too many comparisons. */
    static int[] plain(String s, long[] steps) {
        int n = s.length(), size = 0;
        int[] found = new int[n];
        for (int p = 1; p <= n; p++) {
            StringBuilder built = null;
            if (n <= 60) {                                  // word for word: repeat the prefix, cut at n letters
                built = new StringBuilder();
                while (built.length() < n) built.append(s, 0, p);
                built.setLength(n);
            }
            int i = p;
            while (i < n && s.charAt(i) == s.charAt(i - p)) i++;
            if (built != null && (i == n) != built.toString().equals(s)) throw new IllegalStateException("the reference is wrong");
            if (i == n) found[size++] = p;
            steps[0] += i - p + 1;
            if (steps[0] > 300_000_000) return null;
        }
        return Arrays.copyOf(found, size);
    }

    /** No numbers in want: not known in advance. */
    static void check(String s, int... want) throws Exception {
        if (!letters(s, 1_000_000)) throw new IllegalStateException("bad input");
        long[] steps = {0};
        int[] plain = plain(s, steps);
        if (plain != null) {
            if (want.length > 0 && !Arrays.equals(want, plain)) throw new IllegalStateException("bad expected value for " + brief(s));
            want = plain;
        } else if (want.length == 0) {
            throw new IllegalStateException("no expected value for " + brief(s));
        }
        compare(s, want, steps[0]);
    }

    static void compare(String s, int[] want, long steps) throws Exception {
        if (steps > mostSteps) return;
        StringTokenizer got = new StringTokenizer(run(s + "\n"));
        if (got.countTokens() != want.length) {
            throw new AssertionError("expected " + want.length + " numbers, got " + got.countTokens() + " for " + brief(s));
        }
        for (int v : want) {
            String next = got.nextToken();
            if (!next.equals("" + v)) throw new AssertionError("expected " + v + " but got " + next + " for " + brief(s));
        }
        cases++;
    }

    /** first, first + step, ..., last. */
    static int[] steps(int first, int step, int last) {
        int[] all = new int[(last - first) / step + 1];
        for (int i = 0; i < all.length; i++) all[i] = first + i * step;
        return all;
    }

    static void refuse(String s) throws Exception {
        try {
            check(s);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("repeats")) mostSteps = 100_000_000;
        }
        refuse("");
        refuse("aB");
        refuse("a b");
        refuse("a".repeat(1_000_001));

        // Examples, dry runs, official tests and edge cases of the page
        check("abcabca", 3, 6, 7);
        check("abaababaab", 5, 8, 10);
        check("a", 1);
        check("ab", 2);
        check("abc", 3);
        check("aaaa", 1, 2, 3, 4);
        check("aaab", 4);
        check("abab", 2, 4);
        check("ababa", 2, 4, 5);
        check("abcda", 4, 5);
        check("aaaaaaaaaa", 1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        check("ababababab", 2, 4, 6, 8, 10);
        check("aabababaaa", 8, 9, 10);
        check("ahtqqkhrrn", 10);
        check("mqdozmqdoz", 5, 10);
        check("aaabaaaabaaaabaaaa", 5, 10, 15, 16, 17, 18);
        // Every string over a, b with up to 11 letters and over a, b, c with up to 8
        for (int length = 1; length <= 11; length++) {
            for (int i = 0; i < 1 << length; i++) check(word(i, length, 2));
        }
        for (int length = 1, all = 3; length <= 8; length++, all *= 3) {
            for (int i = 0; i < all; i++) check(word(i, length, 3));
        }
        Random random = new Random(1733);
        for (int round = 0; round < 1500; round++) check(random(random, 1 + random.nextInt(60), 1 + random.nextInt(4)));

        // Largest inputs
        int n = 1_000_000;
        String same = "a".repeat(n);
        check(same, steps(1, 1, n));
        check("ab".repeat(n / 2), steps(2, 2, n));
        check(same.substring(1) + "b", n);
        check("a".repeat(n / 2 - 1) + "b" + "a".repeat(n / 2), steps(n / 2 + 1, 1, n));
        check(fibonacci(n));
        String letters = random(random, n, 26);
        check(letters);
        check(letters.substring(0, 300_000).repeat(4).substring(0, n), 300_000, 600_000, 900_000, n);
        System.out.println("PASS " + cases + " cases");
    }
}
