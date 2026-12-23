import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the All Palindromes page (run by `npm run problems:verify`).
 * Short strings are compared with a program that cuts out each piece and reverses it. For long strings, the reference
 * walks outwards from each middle, or the answers follow from the way the string was built.
 * Slow rungs: the program that tries every start (method "isPalindrome") only gets strings with at most 400 letters.
 * The one that walks outwards (method "walk") only gets strings with at most 100 million steps in total.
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

    static int mostLetters = 200_000;
    static long mostSteps = Long.MAX_VALUE;

    static int[] byReversing(String s) {
        int[] answers = new int[s.length()];
        for (int to = 1; to <= s.length(); to++) {
            for (int from = to - 1; from >= 0; from--) {
                String piece = s.substring(from, to);
                if (new StringBuilder(piece).reverse().toString().equals(piece)) answers[to - 1] = to - from;
            }
        }
        return answers;
    }

    /** The answers, or null after 100 million steps. */
    static int[] byWalking(String s) {
        int[] answers = new int[s.length()];
        long steps = 0;
        for (int centre = s.length() - 1; centre >= 0; centre--) {
            for (int gap = 1; gap >= 0; gap--) {            // from right to left: a later centre is overwritten
                int l = centre, r = centre + gap;
                while (l >= 0 && r < s.length() && s.charAt(l) == s.charAt(r)) {
                    answers[r] = r - l + 1;
                    l--;
                    r++;
                    if (++steps > 100_000_000) return null;
                }
            }
        }
        return answers;
    }

    /** expected = the answers if they are known from the way the string was built, otherwise null. */
    static void check(String s, int... expected) throws Exception {
        if (s.isEmpty() || s.length() > 200_000) throw new IllegalStateException("bad length: " + s.length());
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) < 'a' || s.charAt(i) > 'z') throw new IllegalStateException("bad letter: " + s.charAt(i));
        }
        if (s.length() > mostLetters) return;
        int[] want = byWalking(s);
        if (want == null && mostSteps < Long.MAX_VALUE) return;
        if (want == null) want = expected;
        if (want == null || want.length != s.length()) throw new IllegalStateException("no reference for this string");
        if (expected != null && !Arrays.equals(want, expected)) throw new IllegalStateException("bad expected answers");
        if (s.length() <= 60 && !Arrays.equals(want, byReversing(s))) throw new IllegalStateException("the reference is wrong");

        String[] got = run(s + "\n").trim().split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("place " + i + ": expected " + want[i] + " but got " + got[i] + (s.length() <= 100 ? " for " + s : ""));
            }
        }
        cases++;
    }

    static void refuse(String s, int... expected) throws Exception {
        try {
            check(s, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s);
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
        int[] unknown = null;
        refuse("", unknown);
        refuse("aBa", unknown);
        refuse("aba", 1, 1, 1);
        refuse("aba", 1, 1);

        // Examples, dry runs and edge cases of the page
        check("ababbababaa", 1, 1, 3, 3, 2, 4, 6, 8, 5, 5, 2);
        check("aabaab", 1, 2, 1, 3, 5, 4);
        check("a", 1);
        check("abcd", 1, 1, 1, 1);
        check("aaaa", 1, 2, 3, 4);
        check("aaab", 1, 2, 3, 1);
        check("abaaba", 1, 1, 3, 2, 4, 6);
        check("abcba", 1, 1, 1, 3, 5);
        check("baaa", 1, 1, 2, 3);

        // Every string with at most 8 letters over a, b and at most 6 letters over a, b, c
        for (int letters = 2; letters <= 3; letters++) {
            for (int n = 1; n <= (letters == 2 ? 8 : 6); n++) {
                int all = (int) Math.pow(letters, n);
                for (int code = 0; code < all; code++) {
                    StringBuilder b = new StringBuilder();
                    for (int i = 0, rest = code; i < n; i++, rest /= letters) b.append((char) ('a' + rest % letters));
                    check(b.toString(), unknown);
                }
            }
        }
        Random random = new Random(3138);
        for (int round = 0; round < 300; round++) check(random(random, 1 + random.nextInt(300), 1 + random.nextInt(4)), unknown);
        for (int n : new int[] {128, 400, 512, 2048, 8192, 100_000, 200_000}) {
            check(fibonacci(n), unknown);
            check(thueMorse(n), unknown);
        }

        // The largest inputs with the most steps for the slow programs
        int n = 200_000;
        int[] all = new int[n], alternating = new int[n], last = new int[n], first = new int[n], middle = new int[n];
        for (int i = 0; i < n; i++) {
            all[i] = i + 1;
            alternating[i] = (i / 2) * 2 + 1;          // 1 1 3 3 5 5 ...
            last[i] = i == n - 1 ? 1 : i + 1;
            first[i] = i == 0 ? 1 : i;
            middle[i] = i < n / 2 ? i + 1 : 2 * (i - n / 2) + 1;
        }
        String a = "a".repeat(n);
        check(a, all);
        check("ab".repeat(n / 2), alternating);
        check(a.substring(1) + "b", last);
        check("b" + a.substring(1), first);
        // n/2 times a, then b, then n/2 - 1 times a
        check(a.substring(n / 2) + "b" + a.substring(n / 2 + 1), middle);
        check(random(random, n, 26), unknown);
        check(random(random, n, 2), unknown);
        System.out.println("PASS " + cases + " cases");
    }
}
