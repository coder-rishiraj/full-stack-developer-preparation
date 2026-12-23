import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the String Matching page (run by `npm run problems:verify`).
 * The reference compares the pattern at every start and counts its comparisons. For large inputs on which
 * that would take more than 300 million comparisons, the right answer is known from the way the input is built.
 * Slow rung: the program with the method "tryEveryStart" only gets inputs that need at most 100 million
 * comparisons. All others get every input, also n = 1,000,000 with the worst patterns.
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

    static void check(String text, String pattern) throws Exception {
        check(text, pattern, -1);
    }

    /** expected = -1: not known in advance. */
    static void check(String text, String pattern, int expected) throws Exception {
        if (!letters(text, 1_000_000) || !letters(pattern, 1_000_000)) throw new IllegalStateException("bad input");
        long steps = 0;
        int plain = 0, n = text.length(), m = pattern.length();
        for (int i = 0; i + m <= n && steps <= 300_000_000; i++) {
            int k = 0;
            while (k < m && text.charAt(i + k) == pattern.charAt(k)) k++;
            if (k == m) plain++;
            steps += k + 1;
        }
        if (steps <= 300_000_000) {
            if (expected >= 0 && expected != plain) throw new IllegalStateException("bad expected value " + expected + ", not " + plain);
            expected = plain;
        }
        if (expected < 0) throw new IllegalStateException("no expected value for " + brief(text));
        if (steps > mostSteps) return;
        String got = run(text + "\n" + pattern + "\n").trim();
        if (!got.equals("" + expected)) {
            throw new AssertionError("expected " + expected + " but got " + got + " for " + brief(text) + " / " + brief(pattern));
        }
        cases++;
    }

    static void refuse(String text, String pattern) throws Exception {
        try {
            check(text, pattern);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("tryEveryStart")) mostSteps = 100_000_000;
        }
        refuse("", "a");
        refuse("a", "");
        refuse("aB", "a");
        refuse("a b", "a");
        refuse("a", "a".repeat(1_000_001));

        // Examples, dry runs and edge cases of the page
        check("saippuakauppias", "pp", 2);
        check("abacababab", "abab", 2);
        check("aaaaa", "aa", 4);
        check("abc", "abcd", 0);
        check("abc", "abc", 1);
        check("abc", "abd", 0);
        check("banana", "a", 3);
        check("a", "a", 1);
        check("a", "b", 0);
        check("aabaaabaaac", "aabaaac", 1);
        check("aaaaaaaa", "aaab", 0);

        // Every text over a, b with up to 9 letters and every pattern with up to 5
        for (int n = 1; n <= 9; n++) {
            for (int i = 0; i < 1 << n; i++) {
                String text = word(i, n, 2);
                for (int m = 1; m <= 5; m++) for (int j = 0; j < 1 << m; j++) check(text, word(j, m, 2));
            }
        }
        Random random = new Random(1753);
        for (int round = 0; round < 3000; round++) {
            int alphabet = 1 + random.nextInt(3);
            check(random(random, 1 + random.nextInt(200), alphabet), random(random, 1 + random.nextInt(8), alphabet));
        }
        // Patterns cut out of the text, so that there is a match
        for (int round = 0; round < 1000; round++) {
            String text = random(random, 100, 2);
            int a = random.nextInt(100), b = random.nextInt(100);
            check(text, text.substring(Math.min(a, b), Math.max(a, b) + 1));
        }

        // Largest inputs
        int n = 1_000_000;
        String same = "a".repeat(n);
        check(same, "a", n);
        check(same, same, 1);
        check(same, "a".repeat(n / 2), n / 2 + 1);
        check(same, "a".repeat(n / 2 - 1) + "b", 0);
        check(same.substring(1) + "b", "a".repeat(n / 2) + "b", 1);
        check("ab".repeat(n / 2), "ab".repeat(n / 4), n / 4 + 1);
        String letters = random(random, n, 26);
        check(letters, letters.substring(n / 2, n / 2 + 1000));
        check(letters, "z");
        String fibonacci = fibonacci(n);
        check(fibonacci, fibonacci(1000));
        check(fibonacci, "aabaab");
        check(letters.substring(n / 2), letters, 0);
        System.out.println("PASS " + cases + " cases");
    }
}
