import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the String Transform page (run by `npm run problems:verify`).
 * The tests go the other way: they take a string, transform it, and expect the string back.
 * Up to 300 letters, the transformation follows the statement: write all rotations and sort them. For 1,000,000
 * letters, there are three formulas (aaa…a, abab…ab, aaa…ab), which are compared with the rotations for short
 * strings, and for random letters a sort by the first 8 letters with an insertion sort for equal ones.
 * Slow rungs are found by the name of a helper method: "addColumn" (the whole table) gets at most 150 letters,
 * "rowThatStartsWith" (counting again for each letter) at most 5,000.
 */
class Tests {
    static int cases = 0;
    static int longest = 1_000_000;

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

    /** All strings over the first `letters` letters with this length. */
    static String[] all(int letters, int length) {
        String[] out = new String[(int) Math.round(Math.pow(letters, length))];
        for (int code = 0; code < out.length; code++) {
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

    static void guard(String s) {
        if (s.length() < 1 || s.length() > 1_000_000) throw new IllegalStateException("bad length: " + s.length());
        for (char c : s.toCharArray()) if (c < 'a' || c > 'z') throw new IllegalStateException("bad letter: " + c);
    }

    /** The transformation, as the statement describes it. */
    static String transform(String s) {
        String t = s + "#";
        String[] rows = new String[t.length()];
        for (int i = 0; i < rows.length; i++) rows[i] = t.substring(i) + t.substring(0, i);
        Arrays.sort(rows);
        StringBuilder last = new StringBuilder();
        for (String row : rows) last.append(row.charAt(row.length() - 1));
        return last.toString();
    }

    /** For long random strings: sorts the suffixes by 8 letters (5 bits each), then repairs equal ones. */
    static String transformRandom(String s) {
        int n = s.length();
        long[] key = new long[n + 1];
        long window = 0;
        for (int i = n; i >= 0; i--) {
            window = (window >> 5) | (i < n ? (long) (s.charAt(i) - 'a' + 1) << 35 : 0);
            key[i] = window << 20 | i;
        }
        Arrays.sort(key);
        int[] start = new int[n + 1];
        for (int j = 0; j <= n; j++) {
            int v = (int) (key[j] & 0xFFFFF), at = j;
            while (at > 0 && key[at - 1] >> 20 == key[at] >> 20 && smaller(s, v, start[at - 1])) {
                start[at] = start[at - 1];
                at--;
            }
            start[at] = v;
        }
        char[] last = new char[n + 1];
        for (int j = 0; j <= n; j++) last[j] = start[j] == 0 ? '#' : s.charAt(start[j] - 1);
        return new String(last);
    }

    static boolean smaller(String s, int a, int b) {
        while (a < s.length() && b < s.length() && s.charAt(a) == s.charAt(b)) {
            a++;
            b++;
        }
        return b < s.length() && (a == s.length() || s.charAt(a) < s.charAt(b));
    }

    static void check(String transformed, String s) throws Exception {
        guard(s);
        if (s.length() <= 300 && !transform(s).equals(transformed)) throw new IllegalStateException("not the transformation of " + s);
        if (s.length() > longest) return;
        String got = run(transformed + "\n");
        if (!got.equals(s)) {
            throw new AssertionError(transformed.substring(0, Math.min(40, transformed.length())) + ": expected "
                + s.substring(0, Math.min(40, s.length())) + " but got " + got.substring(0, Math.min(40, got.length())));
        }
        cases++;
    }

    static void check(String s) throws Exception {
        check(transform(s), s);
    }

    static void refuse(String transformed, String s) throws Exception {
        try {
            check(transformed, s);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void formulas(int n) throws Exception {
        check("a".repeat(n) + "#", "a".repeat(n));
        check("b".repeat(n / 2) + "#" + "a".repeat(n / 2), "ab".repeat(n / 2));
        check("b#" + "a".repeat(n - 1), "a".repeat(n - 1) + "b");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("addColumn")) longest = 150;
            if (m.getName().equals("rowThatStartsWith")) longest = 5_000;
        }
        refuse("#", "");
        refuse("#a", "a");                                  // no string has this transformation
        refuse("annb#aa", "banane");
        refuse("A#", "A");

        // Examples, dry runs, edge cases and the stored official tests
        check("cb#ab", "babc");
        check("annb#aa", "banana");
        check("z#", "z");
        check("aaaa#", "aaaa");
        check("bb#aa", "abab");
        check("b#aaa", "aaab");
        check("aaaaaaaaaa#", "aaaaaaaaaa");
        check("b#bbabbbbba", "ababbbbbbb");
        check("knwdl#pvaku", "lkvpnauwdk");

        for (int length = 1; length <= 10; length++) for (String s : all(2, length)) check(s);
        for (int length = 1; length <= 6; length++) for (String s : all(3, length)) check(s);
        Random random = new Random(1113);
        for (int round = 0; round < 300; round++) check(random(random, 1 + random.nextInt(150), 1 + random.nextInt(26)));
        check(fibonacci(300));
        for (int n = 2; n <= 40; n += 2) formulas(n);
        for (int round = 0; round < 50; round++) {          // the fast transformation against the plain one
            String s = random(random, 200, 2 + round % 5);
            if (!transform(s).equals(transformRandom(s))) throw new IllegalStateException("transformRandom is wrong");
        }

        formulas(5_000);
        String middle = random(random, 5_000, 3);
        check(transformRandom(middle), middle);
        if (longest >= 1_000_000) {
            formulas(1_000_000);
            String s = random(random, 1_000_000, 26);
            check(transformRandom(s), s);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
