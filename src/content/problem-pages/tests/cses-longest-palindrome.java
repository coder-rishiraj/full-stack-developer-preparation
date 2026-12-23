import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Longest Palindrome page (run by `npm run problems:verify`).
 * Any longest palindrome is accepted: the output must occur in the string, read the same backwards and have
 * the greatest length. That length comes from checking all pieces by reversing them (short strings), from walking
 * outwards from each middle (long strings with few steps), or from the way the string was built.
 * Slow rungs: the program that checks every piece (method "isPalindrome") only gets strings with at most 400
 * letters. The one that walks outwards (method "walk") only gets strings with at most 100 million steps in total.
 */
class Tests {
    static int cases = 0;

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

    static int mostLetters = 1_000_000;
    static long mostSteps = Long.MAX_VALUE;

    static int byReversing(String s) {
        for (int length = s.length(); ; length--) {
            for (int from = 0; from + length <= s.length(); from++) {
                String piece = s.substring(from, from + length);
                if (new StringBuilder(piece).reverse().toString().equals(piece)) return length;
            }
        }
    }

    /** The greatest length and the number of steps, or null after 100 million steps. */
    static long[] byWalking(String s) {
        long steps = 0;
        int best = 1;
        for (int centre = 0; centre < s.length(); centre++) {
            for (int gap = 0; gap < 2; gap++) {
                int l = centre, r = centre + gap;
                while (l >= 0 && r < s.length() && s.charAt(l) == s.charAt(r)) {
                    l--;
                    r++;
                    if (++steps > 100_000_000) return null;
                }
                best = Math.max(best, r - l - 1);
            }
        }
        return new long[] {best, steps};
    }

    static void validInput(String s) {
        if (s.isEmpty() || s.length() > 1_000_000) throw new IllegalStateException("bad length: " + s.length());
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) < 'a' || s.charAt(i) > 'z') throw new IllegalStateException("bad letter: " + s.charAt(i));
        }
    }

    static void judge(String s, String output, int best) {
        String got = output.trim();
        String shown = s.length() <= 100 ? " for " + s : "";
        if (got.length() != best) throw new AssertionError("length " + got.length() + " instead of " + best + shown);
        if (!new StringBuilder(got).reverse().toString().equals(got)) throw new AssertionError("no palindrome: " + got + shown);
        if (got.length() < s.length() ? !s.contains(got) : !s.equals(got)) throw new AssertionError("not in the string: " + got + shown);
    }

    /** expected = the greatest length if it is known from the way the string was built, otherwise 0. */
    static void check(String s, int expected) throws Exception {
        validInput(s);
        if (s.length() > mostLetters) return;
        long[] walked = byWalking(s);
        if (walked == null && expected == 0) throw new IllegalStateException("too many steps for the reference");
        if (walked != null && expected != 0 && walked[0] != expected) throw new IllegalStateException("bad expected length: " + expected);
        if (walked == null && mostSteps < Long.MAX_VALUE) return;
        int best = walked == null ? expected : (int) walked[0];
        if (s.length() <= 12 && byReversing(s) != best) throw new IllegalStateException("the reference is wrong");
        judge(s, run(s + "\n"), best);
        cases++;
    }

    static void refuseInput(String s) throws Exception {
        try {
            check(s, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid input was accepted: " + s);
    }

    static void refuseOutput(String s, String output) {
        try {
            judge(s, output, byReversing(s));
        } catch (AssertionError e) {
            return;
        }
        throw new IllegalStateException("a wrong output was accepted: " + output);
    }

    static String fibonacci(int n) {
        StringBuilder a = new StringBuilder("a"), b = new StringBuilder("ab");
        while (b.length() < n) {
            StringBuilder next = new StringBuilder(b).append(a);
            a = b;
            b = next;
        }
        return b.substring(0, n);
    }

    /** Letter i tells whether i has an odd number of 1 bits: many palindromes, but never three equal letters in a row. */
    static String thueMorse(int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(Integer.bitCount(i) % 2 == 0 ? 'a' : 'b');
        return b.toString();
    }

    static String random(Random random, int n, int letters) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append((char) ('a' + random.nextInt(letters)));
        return b.toString();
    }
    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("isPalindrome")) mostLetters = 400;
            if (m.getName().equals("walk")) mostSteps = 100_000_000;
        }
        refuseInput("");
        refuseInput("aBa");
        refuseInput("a b");
        refuseOutput("aybabtu", "a");
        refuseOutput("aybabtu", "bax");
        refuseOutput("aybabtu", "aba");
        refuseOutput("aybabtu", "ybab");

        // Examples, dry runs and edge cases of the page
        check("aybabtu", 3);
        check("aabaab", 5);
        for (String s : new String[] {"a", "ab", "abb", "abaaba", "aaaaaa", "abcdba", "abcde", "zzabc", "abcba"}) check(s, 0);

        // Every string with at most 8 letters over a, b and at most 6 letters over a, b, c
        for (int letters = 2; letters <= 3; letters++) {
            for (int n = 1; n <= (letters == 2 ? 8 : 6); n++) {
                int all = (int) Math.pow(letters, n);
                for (int code = 0; code < all; code++) {
                    StringBuilder b = new StringBuilder();
                    for (int i = 0, rest = code; i < n; i++, rest /= letters) b.append((char) ('a' + rest % letters));
                    check(b.toString(), 0);
                }
            }
        }
        Random random = new Random(1111);
        for (int round = 0; round < 300; round++) check(random(random, 1 + random.nextInt(300), 1 + random.nextInt(4)), 0);
        for (int n : new int[] {128, 400, 512, 2048, 8192, 100_000}) {
            check(fibonacci(n), 0);
            check(thueMorse(n), 0);
        }

        // The largest inputs
        int n = 1_000_000;
        String a = "a".repeat(n), ab = "ab".repeat(n / 2);
        check(a, n);
        check(ab, n - 1);
        check(a.substring(1) + "b", n - 1);
        check("b" + a.substring(1), n - 1);
        check(a.substring(n / 2 + 1) + "bc" + a.substring(n / 2 + 1), n / 2 - 1);
        check(random(random, n, 26), 0);
        check(random(random, n, 2), 0);
        check(fibonacci(n), 0);
        check(thueMorse(n), 0);
        String half = random(random, n / 2, 26);
        check(half + new StringBuilder(half).reverse(), n);
        System.out.println("PASS " + cases + " cases");
    }
}
