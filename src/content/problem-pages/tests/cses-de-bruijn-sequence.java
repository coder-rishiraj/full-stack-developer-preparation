import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/**
 * Tests for every "public class Main" on the De Bruijn Sequence page (run by `npm run problems:verify`).
 * There are only 15 inputs, and all of them are tested (the 12 official CSES tests are n = 1 to 12). Any valid
 * string is accepted: its substrings are collected as text in a set. For n up to 4, a search over all shorter
 * strings confirms that the minimum length is right, so no random inputs are needed.
 * Slow rungs: trying all strings (a method "hasAll") stops at n = 4; the recursive search (a method "extend")
 * stops at n = 12, because it is 2^n calls deep.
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

    /** null if the text is a shortest string with all substrings of length n, otherwise what is wrong. */
    static String wrong(int n, String text) {
        if (n < 1 || n > 15) throw new IllegalStateException("bad n: " + n);
        int length = (1 << n) + n - 1;
        if (text.length() != length) return "length " + text.length() + " instead of " + length;
        Set<String> parts = new HashSet<>();
        for (char c : text.toCharArray()) if (c != '0' && c != '1') return "not a bit string";
        for (int i = 0; i + n <= text.length(); i++) parts.add(text.substring(i, i + n));
        return parts.size() == 1 << n ? null : "only " + parts.size() + " different substrings";
    }

    /** Is there any string of this length that contains all substrings of length n? */
    static boolean possible(int n, int length) {
        for (int bits = 0; bits < 1 << length; bits++) {
            int found = 0;
            for (int i = 0; i + n <= length; i++) found |= 1 << (bits >> i & (1 << n) - 1);
            if (found == (int) ((1L << (1 << n)) - 1)) return true;
        }
        return false;
    }

    static void check(int n) throws Exception {
        String got = run(n + "\n").trim(), problem = wrong(n, got);
        if (problem != null) throw new AssertionError("n = " + n + ": " + problem + (n < 6 ? " in " + got : ""));
        cases++;
    }

    static void refuse(int n) {
        try {
            wrong(n, "01");
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid n was accepted: " + n);
    }

    public static void main(String[] args) throws Exception {
        int limit = 15;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("hasAll")) limit = 4;
            if (m.getName().equals("extend")) limit = 12;
        }
        refuse(0);
        refuse(16);
        // The checker itself: right strings, and strings with one mistake
        String[] right = {"10", "01"}, bad = {"00", "010", ""};
        for (String s : right) if (wrong(1, s) != null) throw new AssertionError("refused " + s);
        for (String s : bad) if (wrong(1, s) == null) throw new AssertionError("accepted " + s);
        if (wrong(2, "00110") != null || wrong(2, "01100") != null) throw new AssertionError("refused a right string");
        if (wrong(2, "00100") == null || wrong(3, "0000111010") == null) throw new AssertionError("accepted a wrong string");
        for (int n = 1; n <= 4; n++) {
            int length = (1 << n) + n - 1;
            if (possible(n, length - 1) || !possible(n, length)) throw new IllegalStateException("bad minimum for " + n);
        }
        for (int n = 1; n <= limit; n++) check(n);
        System.out.println("PASS " + cases + " cases");
    }
}
