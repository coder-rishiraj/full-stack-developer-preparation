import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "public class Main" on the String Reorder page (run by `npm run problems:verify`).
 * The expected string is known, or it comes from an exact table over all (counts, last letter) states,
 * which uses no counting rule, or, for the longest strings, from a pattern that is easy to write down.
 * Slow rungs: the one with "nextOrder" can go through all n! / (product of the count factorials) orders,
 * so it gets only strings with at most 200,000 orders. The one with "canBuildRest" needs more than
 * n * n / 2 steps, so it gets at most 1,500 letters. The others run on 10^6 letters.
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
        return buf.toString("US-ASCII").trim();
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static String shorten(String text) {
        return text.length() > 200 ? text.substring(0, 200) + "..." : text;
    }

    static void validate(String s) {
        if (s.isEmpty() || s.length() > 1_000_000) throw new IllegalStateException("bad length " + s.length());
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) < 'A' || s.charAt(i) > 'Z') throw new IllegalStateException("bad letter in " + shorten(s));
        }
    }

    /** Different orders of s, or a number above the limit if there are more. */
    static double orders(String s) {
        int[] seen = new int[26];
        double result = 1;
        for (int i = 0; i < s.length() && result < 1e15; i++) {
            result = result * (i + 1) / ++seen[s.charAt(i) - 'A'];
        }
        return result;
    }

    static void check(String s, String expected) throws Exception {
        validate(s);
        if (has("nextOrder") && (s.length() > 40 || orders(s) > 200_000)) return;
        if (has("canBuildRest") && s.length() > 1_500) return;
        String got = run(s + "\n");
        if (!got.equals(expected)) {
            throw new AssertionError(shorten(s) + ": expected " + shorten(expected) + ", got " + shorten(got));
        }
        cases++;
    }

    static void refuse(String s) throws Exception {
        int before = cases;
        try {
            check(s, "-1");
        } catch (IllegalStateException e) {
            cases = before;
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + shorten(s));
    }

    /** Independent: the smallest way to place the letters that are left behind last, or null. */
    static String table(int[] left, int last, Map<String, String> memo) {
        String key = Arrays.toString(left) + last;
        if (memo.containsKey(key)) return memo.get(key);
        String best = null;
        boolean empty = true;
        for (int c = 0; c < left.length; c++) {
            if (left[c] == 0) continue;
            empty = false;
            if (c == last) continue;
            left[c]--;
            String rest = table(left, c, memo);
            left[c]++;
            if (rest != null) {
                String whole = (char) ('A' + c) + rest;
                if (best == null || whole.compareTo(best) < 0) best = whole;
            }
        }
        if (empty) best = "";
        memo.put(key, best);
        return best;
    }

    static String expected(String s, int letters) {
        int[] left = new int[letters];
        for (char ch : s.toCharArray()) left[ch - 'A']++;
        String best = table(left, -1, new HashMap<>());
        return best == null ? "-1" : best;
    }

    static String shuffled(String s, Random random) {
        char[] text = s.toCharArray();
        for (int i = text.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            char letter = text[i];
            text[i] = text[j];
            text[j] = letter;
        }
        return new String(text);
    }

    public static void main(String[] args) throws Exception {
        refuse("");
        refuse("ABa");
        refuse("A B");
        refuse("A".repeat(1_000_001));

        // Examples, dry runs, edge cases and mistakes on the page
        check("HATTIVATTI", "AHATITITVT");
        check("AABCCC", "ACACBC");
        check("CACBCA", "ACACBC");
        check("Q", "Q");
        check("AA", "-1");
        check("ABB", "BAB");
        check("ABBB", "-1");
        check("AAABB", "ABABA");
        check("ZYX", "XYZ");
        check("AABB", "ABAB");
        check("AABBCC", "ABACBC");
        check("AAAABBZZZZZ", "ABZAZAZAZBZ");

        // Random strings against the table
        Random random = new Random(1743);
        for (int t = 0; t < 4_000; t++) {
            int letters = 1 + random.nextInt(4), n = 1 + random.nextInt(11);
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < n; i++) {
                s.append((char) ('A' + (random.nextInt(3) == 0 ? letters - 1 : random.nextInt(letters))));
            }
            check(s.toString(), expected(s.toString(), letters));
        }
        for (int t = 0; t < 40; t++) {
            StringBuilder s = new StringBuilder();
            int n = 15 + random.nextInt(20);
            for (int i = 0; i < n; i++) s.append((char) ('A' + (random.nextInt(4) == 0 ? 3 : random.nextInt(4))));
            check(s.toString(), expected(s.toString(), 4));
        }

        // Long strings with a known answer, for every size limit above
        for (int n : new int[] {1_000, 1_000_000}) {
            check("A".repeat(n), "-1");
            check("B".repeat(n / 2) + "A".repeat(n / 2), "AB".repeat(n / 2));
            check("A".repeat(n / 2 - 1) + "B".repeat(n / 2 + 1), "-1");
            check("A".repeat(n / 2 - 1) + "B".repeat(n / 2), "BA".repeat(n / 2 - 1) + "B");
            // Half of the letters are Z: the others stand between them in sorted order
            StringBuilder others = new StringBuilder(), woven = new StringBuilder();
            for (int i = 0; i < n / 2; i++) {
                char letter = (char) ('A' + (long) i * 25 / (n / 2));
                others.append(letter);
                woven.append(letter).append('Z');
            }
            check(shuffled(others + "Z".repeat(n / 2), random), woven.toString());
            // All letters equally often: AB..AB, then CD..CD, and so on
            StringBuilder equal = new StringBuilder(), pairs = new StringBuilder();
            for (char c = 'A'; c <= 'Z'; c++) equal.append(String.valueOf(c).repeat(n / 26));
            for (char c = 'A'; c <= 'Z'; c += 2) pairs.append((c + "" + (char) (c + 1)).repeat(n / 26));
            check(shuffled(equal.toString(), random), pairs.toString());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
