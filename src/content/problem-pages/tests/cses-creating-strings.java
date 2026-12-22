import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Creating Strings page (run by `npm run problems:verify`).
 * The slowest program builds all n! orders, at most 8! = 40,320, so every program gets every case.
 * The expected output comes from an independent method: count in base k (k = number of different
 * letters) through all strings of length n, in alphabetical order, and keep those that use the
 * right number of each letter. That is up to 8^8 strings, so random cases stop at length 6. Longer
 * inputs are checked by rules: right letters, strictly rising order, and n! / (product of factorials) lines.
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

    static void guard(String s) {
        if (!s.matches("[a-z]{1,8}")) throw new IllegalStateException("bad test case: '" + s + "'");
    }

    static String sorted(String s) {
        char[] c = s.toCharArray();
        Arrays.sort(c);
        return new String(c);
    }

    /** Every string over the used letters, in alphabetical order, kept if it is a rearrangement. */
    static String brute(String s) {
        String want = sorted(s), letters = "";
        for (char ch : want.toCharArray()) if (letters.indexOf(ch) < 0) letters += ch;
        int n = s.length(), k = letters.length(), total = 1, count = 0;
        for (int i = 0; i < n; i++) total *= k;
        StringBuilder lines = new StringBuilder();
        char[] word = new char[n];
        for (int code = 0; code < total; code++) {
            int rest = code;
            for (int i = n - 1; i >= 0; i--) {
                word[i] = letters.charAt(rest % k);
                rest /= k;
            }
            String w = new String(word);
            if (sorted(w).equals(want)) {
                lines.append(w).append(' ');
                count++;
            }
        }
        return (count + " " + lines).trim();
    }

    static void check(String s, String expected) throws Exception {
        guard(s);
        String got = run(s + "\n").trim().replaceAll("\\s+", " ");
        if (!got.equals(expected.trim().replaceAll("\\s+", " "))) {
            throw new AssertionError(s + ": expected " + expected + " but got " + got);
        }
        cases++;
    }

    static void checkRules(String s, int lines) throws Exception {
        guard(s);
        String[] out = run(s + "\n").trim().split("\\s+");
        if (Integer.parseInt(out[0]) != lines || out.length != lines + 1) {
            throw new AssertionError(s + ": expected " + lines + " strings, printed count " + out[0] + " and " + (out.length - 1));
        }
        String want = sorted(s);
        for (int i = 1; i < out.length; i++) {
            if (!sorted(out[i]).equals(want)) throw new AssertionError(s + ": wrong letters in " + out[i]);
            if (i > 1 && out[i - 1].compareTo(out[i]) >= 0) throw new AssertionError(s + ": order at " + out[i]);
        }
        cases++;
    }

    static void mustReject(String s) {
        try {
            guard(s);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted '" + s + "'");
    }

    public static void main(String[] args) throws Exception {
        for (String bad : new String[] {"", "abcdefghi", "aB", "a1", "a b"}) mustReject(bad);

        check("aabac", "20 aaabc aaacb aabac aabca aacab aacba abaac abaca abcaa acaab acaba acbaa "
                + "baaac baaca bacaa bcaaa caaab caaba cabaa cbaaa");
        check("aab", "3 aab aba baa");                         // dry runs
        check("aba", "3 aab aba baa");
        check("a", "1 a");                                     // edge cases
        check("z", "1 z");
        check("aaaaaaaa", "1 aaaaaaaa");
        check("cba", "6 abc acb bac bca cab cba");
        check("az", "2 az za");
        check("zzaa", "6 aazz azaz azza zaaz zaza zzaa");
        checkRules("abcdefgh", 40320);
        checkRules("hgfedcba", 40320);
        checkRules("aybabtu", 1260);
        checkRules("aabbccdd", 2520);
        checkRules("aaaabbbb", 70);
        checkRules("zzzzzzza", 8);
        checkRules("aabcdefg", 20160);

        Random random = new Random(1622);
        for (int round = 0; round < 300; round++) {
            int n = 1 + random.nextInt(6), kinds = 1 + random.nextInt(4);
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < n; i++) s.append((char) ('a' + random.nextInt(kinds) * 8));
            check(s.toString(), brute(s.toString()));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
