import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Finding Patterns page (run by `npm run problems:verify`).
 * The expected answers come from the search methods of java.lang.String, once per different pattern. The texts
 * are all strings over a, ab and abc up to a small length, each with all short patterns; random ones; and
 * large shapes. For texts of equal letters the expected answers come from a formula.
 * Slow rungs: the program that tries every start (method "tryAll"), the one with one KMP search per pattern
 * (method "kmp") and the one that sorts the suffixes by comparing letters (method "compareSuffixes") get
 * the large shapes with 2,000 letters and 2,000 pattern letters instead of 100,000 and 500,000. The program with
 * fingerprints (method "times") gets 50,000 letters and 100,000 pattern letters.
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

    static void guard(String text, List<String> patterns) {
        if (text.length() < 1 || text.length() > 100_000) throw new IllegalStateException("bad length: " + text.length());
        if (patterns.size() < 1 || patterns.size() > 500_000) throw new IllegalStateException("bad k: " + patterns.size());
        long total = 0;
        letters(text);
        for (String p : patterns) {
            if (p.isEmpty()) throw new IllegalStateException("empty pattern");
            letters(p);
            total += p.length();
        }
        if (total > 500_000) throw new IllegalStateException("patterns too long: " + total);
    }

    static void letters(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) < 'a' || s.charAt(i) > 'z') throw new IllegalStateException("bad letter");
        }
    }

    static String plain(String text, String pattern) {
        return text.contains(pattern) ? "YES" : "NO";
    }

    static void compare(String text, List<String> patterns, List<String> want) throws Exception {
        guard(text, patterns);
        StringBuilder in = new StringBuilder(text).append('\n').append(patterns.size()).append('\n');
        for (String p : patterns) in.append(p).append('\n');
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != want.size()) throw new AssertionError("expected " + want.size() + " lines, got " + got.length);
        for (int i = 0; i < got.length; i++) {
            if (!got[i].equals(want.get(i))) {
                throw new AssertionError("text of " + text.length() + " letters (" + text.substring(0, Math.min(30, text.length()))
                    + "), pattern " + (i + 1) + ": expected " + want.get(i) + " but got " + got[i]);
            }
        }
        cases++;
    }

    static void check(String text, List<String> patterns) throws Exception {
        guard(text, patterns);
        Map<String, String> known = new HashMap<>();
        List<String> want = new ArrayList<>();
        for (String p : patterns) want.add(known.computeIfAbsent(p, q -> plain(text, q)));
        compare(text, patterns, want);
    }

    static void check(String text, String expected, String... patterns) throws Exception {
        List<String> want = List.of(expected.split(" ")), list = List.of(patterns);
        guard(text, list);
        for (int i = 0; i < patterns.length; i++) {
            if (!plain(text, patterns[i]).equals(want.get(i))) throw new IllegalStateException("bad expected value");
        }
        compare(text, list, want);
    }

    static void refuse(String text, String... patterns) throws Exception {
        try {
            check(text, List.of(patterns));
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** All strings over the first letters of the alphabet with 1 to most letters. */
    static List<String> all(int letters, int most) {
        List<String> list = new ArrayList<>();
        list.add("");
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).length() < most) for (int c = 0; c < letters; c++) list.add(list.get(i) + (char) ('a' + c));
        }
        return list.subList(1, list.size());
    }

    static String fibonacci(int n) {
        StringBuilder a = new StringBuilder("a"), b = new StringBuilder("ab");
        while (b.length() < n) {
            StringBuilder c = new StringBuilder(b).append(a);
            a = b;
            b = c;
        }
        return b.substring(0, n);
    }

    static String random(Random random, int n, int letters) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append((char) ('a' + random.nextInt(letters)));
        return sb.toString();
    }

    /** Pieces of the text with the lengths 1, 2, 3, ... until the sum of the lengths is used up. */
    static List<String> pieces(Random random, String text, int total) {
        List<String> list = new ArrayList<>();
        for (int len = 1; len <= total && len <= text.length(); len++) {
            int from = random.nextInt(text.length() - len + 1);
            String p = text.substring(from, from + len);
            list.add(len % 5 == 0 ? p.substring(1) + "z" : p);
            total -= len;
        }
        return list;
    }

    /** Text of n equal letters: the answer for a pattern of len equal letters. */
    static String equalLetters(int n, int len) {
        return len <= n ? "YES" : "NO";
    }

    public static void main(String[] args) throws Exception {
        boolean slow = false, hash = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("tryAll") || m.getName().equals("kmp") || m.getName().equals("compareSuffixes")) slow = true;
            if (m.getName().equals("times")) hash = true;
        }
        refuse("", "a");
        refuse("abc");
        refuse("abc", "a", "");
        refuse("aBc", "a");
        refuse("abc", "a-b");
        refuse("a".repeat(100_001), "a");
        refuse("abc", "a".repeat(500_001));

        // Examples, dry runs and edge cases of the page
        check("aybabtu", "YES NO YES", "bab", "abc", "ayba");
        check("banana", "YES YES NO YES NO", "ana", "nan", "bananas", "an", "nab");
        check("banana", "YES NO YES NO", "nan", "nab", "ana", "bananas");
        check("a", "YES NO NO", "a", "b", "aa");
        check("aaaa", "YES YES NO", "aa", "aaaa", "aaaaa");
        check("banana", "YES YES NO", "ana", "ana", "zz");
        check("banana", "YES YES NO", "banana", "a", "z");
        // The stored official tests
        check("acdefg", "YES YES YES", "acd", "cd", "fg");
        check("abcdef", "YES NO YES", "abcd", "cdlm", "d");
        check("codeforces", "YES YES NO", "code", "forces", "math");

        for (String text : all(1, 8)) check(text, all(1, 10));
        for (String text : all(2, 8)) check(text, all(2, 5));
        for (String text : all(3, 5)) check(text, all(3, 3));
        Random random = new Random(2102);
        for (int round = 0; round < 600; round++) {
            int letters = 1 + random.nextInt(round % 4 == 0 ? 26 : 3);
            String text = random(random, 1 + random.nextInt(round % 10 == 0 ? 300 : 40), letters);
            List<String> patterns = new ArrayList<>();
            for (int i = 1 + random.nextInt(30); i > 0; i--) {
                int from = random.nextInt(text.length()), to = from + 1 + random.nextInt(text.length() - from);
                patterns.add(i % 3 == 0 ? random(random, 1 + random.nextInt(8), letters) : text.substring(from, to));
            }
            check(text, patterns);
        }

        // Large shapes
        int n = slow ? 2_000 : hash ? 50_000 : 100_000, total = slow ? 2_000 : hash ? 100_000 : 500_000;
        String[] texts = {random(random, n, 26), random(random, n, 2), "ab".repeat(n / 2), "a".repeat(n - 1) + "b", fibonacci(n)};
        for (String text : texts) {
            List<String> single = new ArrayList<>();
            for (int i = 0; i < total; i++) single.add("" + (char) ('a' + i % 26));
            check(text, single);                            // as many patterns as possible
            check(text, List.of(text, text + "a", text.substring(1), text.substring(0, n - 1)));    // very long patterns
        }
        check(texts[0], pieces(random, texts[0], total));   // about 1,000 different lengths
        check(texts[1], pieces(random, texts[1], total));
        check(texts[1], List.of(random(random, total, 2))); // one pattern, longer than the text
        // Equal letters, with patterns of 1, 2, 3, ... letters
        List<String> patterns = new ArrayList<>(), want = new ArrayList<>();
        for (int len = 1, left = total; len <= left; left -= len, len++) {
            patterns.add("a".repeat(len));
            want.add(equalLetters(n, len));
        }
        compare("a".repeat(n), patterns, want);
        patterns = List.of("a".repeat(n), "a".repeat(n / 2), "a".repeat(n + 1));
        compare("a".repeat(n), patterns, List.of(equalLetters(n, n), equalLetters(n, n / 2), equalLetters(n, n + 1)));
        System.out.println("PASS " + cases + " cases");
    }
}
