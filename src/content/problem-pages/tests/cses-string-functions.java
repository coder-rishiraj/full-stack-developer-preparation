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
 * Tests for every "public class Main" on the String Functions page (run by `npm run problems:verify`).
 * The reference counts z letter by letter, and finds pi with String.endsWith for short strings. For long ones it derives pi from z: the longest piece that reaches a place
 * is the one with the earliest start. All-equal and similar long strings have values that are known in advance.
 * Slow rung: the program with the method "isPrefix" only gets strings of at most 300 letters, because pi by
 * the definition can take cubic time. All others get every input, also n = 1,000,000.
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

    static void check(String s) throws Exception {
        if (!letters(s, 1_000_000)) throw new IllegalStateException("bad input");
        int n = s.length();
        int[] z = new int[n], pi = new int[n];
        long steps = 0;
        for (int i = 1; i < n; i++) {
            while (i + z[i] < n && s.charAt(z[i]) == s.charAt(i + z[i])) z[i]++;
            steps += z[i] + 1;
            if (steps > 300_000_000) throw new IllegalStateException("give the values for " + brief(s));
        }
        if (n <= 300) {
            for (int end = 1; end < n; end++) {
                String upTo = s.substring(0, end + 1);
                for (int length = 1; length <= end; length++) if (upTo.endsWith(s.substring(0, length))) pi[end] = length;
            }
        } else {
            for (int i = n - 1; i > 0; i--) if (z[i] > 0) pi[i + z[i] - 1] = z[i];
            for (int i = n - 2; i > 0; i--) pi[i] = Math.max(pi[i], pi[i + 1] - 1);
        }
        check(s, z, pi);
    }

    static void check(String s, int[] z, int[] pi) throws Exception {
        if (!letters(s, 1_000_000)) throw new IllegalStateException("bad input");
        if (z.length != s.length() || pi.length != s.length() || z[0] != 0 || pi[0] != 0) throw new IllegalStateException("bad values");
        if (s.length() > mostSteps) return;
        String[] lines = run(s + "\n").split("\n");
        if (lines.length != 2) throw new AssertionError("expected 2 lines, got " + lines.length + " for " + brief(s));
        compare("z", s, lines[0], z);
        compare("pi", s, lines[1], pi);
        cases++;
    }

    static void compare(String name, String s, String line, int[] want) {
        StringTokenizer got = new StringTokenizer(line);
        if (got.countTokens() != want.length) throw new AssertionError(name + ": " + got.countTokens() + " numbers for " + brief(s));
        for (int i = 0; i < want.length; i++) {
            String next = got.nextToken();
            if (!next.equals("" + want[i])) {
                throw new AssertionError(name + "(" + (i + 1) + "): expected " + want[i] + " but got " + next + " for " + brief(s));
            }
        }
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
            if (m.getName().equals("isPrefix")) mostSteps = 300;
        }
        refuse("");
        refuse("aB");
        refuse("a b");
        refuse("a".repeat(1_000_001));

        // Examples, dry runs and edge cases of the page
        check("abaabca", new int[] {0, 0, 1, 2, 0, 0, 1}, new int[] {0, 0, 1, 1, 2, 0, 1});
        check("aabaabaaab", new int[] {0, 1, 0, 5, 1, 0, 2, 3, 1, 0}, new int[] {0, 1, 0, 1, 2, 3, 4, 5, 2, 3});
        check("a", new int[1], new int[1]);
        check("abcd", new int[4], new int[4]);
        check("aaaa", new int[] {0, 3, 2, 1}, new int[] {0, 1, 2, 3});
        check("aaab", new int[] {0, 2, 1, 0}, new int[] {0, 1, 2, 0});
        check("abab", new int[] {0, 0, 2, 0}, new int[] {0, 0, 1, 2});
        // Every string over a, b with up to 11 letters and over a, b, c with up to 7
        for (int length = 1; length <= 11; length++) {
            for (int i = 0; i < 1 << length; i++) check(word(i, length, 2));
        }
        for (int length = 1, all = 3; length <= 7; length++, all *= 3) {
            for (int i = 0; i < all; i++) check(word(i, length, 3));
        }
        Random random = new Random(2107);
        for (int round = 0; round < 1500; round++) check(random(random, 1 + random.nextInt(60), 1 + random.nextInt(4)));
        for (int length : new int[] {1000, 5000}) for (int k = 1; k <= 3; k++) check(random(random, length, k));

        // Largest inputs. In all of these the plain way would be too slow for the reference, or the values are easy
        int n = 1_000_000;
        int[] z = new int[n], pi = new int[n];
        for (int i = 1; i < n; i++) {
            z[i] = n - i;
            pi[i] = i;
        }
        String same = "a".repeat(n);
        check(same, z, pi);
        for (int i = 1; i < n; i++) z[i] = n - 1 - i;       // a...ab
        pi[n - 1] = 0;
        check(same.substring(1) + "b", z, pi);
        for (int i = 1; i < n; i++) {                       // abab...
            z[i] = i % 2 == 0 ? n - i : 0;
            pi[i] = i - 1;
        }
        check("ab".repeat(n / 2), z, pi);
        check(fibonacci(n));
        check(random(random, n, 26));
        check(random(random, n, 2));
        System.out.println("PASS " + cases + " cases");
    }
}
