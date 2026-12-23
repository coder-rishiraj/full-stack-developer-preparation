import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Minimal Rotation page (run by `npm run problems:verify`).
 * All strings over a (up to 12 letters), ab (up to 11) and abc (up to 7) and random ones are compared with a
 * sorted list of all rotations. Large inputs are built around a known answer: a string whose smallest
 * rotation is known is turned by some number of letters.
 * Slow rungs: the program that builds all rotations (method "smallestBuilt") and the one that compares letter by
 * letter (method "smaller") get the large shapes with 3,000 letters instead of 1,000,000, the program with
 * fingerprints (method "part") with 200,000.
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
        if (s.length() < 1 || s.length() > 1_000_000) throw new IllegalStateException("bad length: " + s.length());
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) < 'a' || s.charAt(i) > 'z') throw new IllegalStateException("bad letter");
        }
    }

    static String plain(String s) {
        java.util.TreeSet<String> all = new java.util.TreeSet<>();
        String t = s;
        for (int i = 0; i < s.length(); i++) {
            all.add(t);
            t = t.substring(1) + t.charAt(0);
        }
        return all.first();
    }

    static void check(String s, String want) throws Exception {
        guard(s);
        if (s.length() <= 200 && !plain(s).equals(want)) throw new IllegalStateException("bad expected value for " + s);
        String got = run(s + "\n").trim();
        if (!got.equals(want)) {
            String name = s.length() <= 60 ? s : s.substring(0, 60) + "... (" + s.length() + " letters)";
            throw new AssertionError(name + ": expected " + want.substring(0, Math.min(60, want.length()))
                + " but got " + got.substring(0, Math.min(60, got.length())));
        }
        cases++;
    }

    static void check(String s) throws Exception {
        guard(s);
        check(s, plain(s));
    }

    static void refuse(String s) throws Exception {
        try {
            check(s, s);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void every(int letters, int most) throws Exception {
        for (int n = 1; n <= most; n++) {
            int total = 1;
            for (int i = 0; i < n; i++) total *= letters;
            for (int code = 0; code < total; code++) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0, c = code; i < n; i++, c /= letters) sb.append((char) ('a' + c % letters));
                check(sb.toString());
            }
        }
    }

    /** least is known to be its own smallest rotation; the program gets it turned by some letters. */
    static void turned(String least, int by) throws Exception {
        check(least.substring(by) + least.substring(0, by), least);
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

    public static void main(String[] args) throws Exception {
        boolean slow = false, hash = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("smallestBuilt") || m.getName().equals("smaller")) slow = true;
            if (m.getName().equals("part")) hash = true;
        }
        refuse("");
        refuse("abC");
        refuse("a b");
        refuse("a".repeat(1_000_001));
        refuse("ba");                                       // "ba" is not its own smallest rotation

        // Examples, dry runs and edge cases of the page
        check("acab", "abac");
        check("aabaaba", "aaabaab");
        check("cba", "acb");
        check("baa", "aab");
        check("aba", "aab");
        check("z", "z");
        check("ba", "ab");
        check("aaaaa", "aaaaa");
        check("baba", "abab");
        check("abcde", "abcde");
        check("edcba", "aedcb");
        check("aaab", "aaab");
        check("baaa", "aaab");
        // The stored official tests
        check("aaaaaaaaaa", "aaaaaaaaaa");
        check("ababababab", "ababababab");
        check("cwzfgxtvtukqrzntthwfqraapqivzyukpymwdhbgghmlmeaobenknfubxiltexrruucshdpnurseoafevisciazjywgiqoryyncj",
            "aapqivzyukpymwdhbgghmlmeaobenknfubxiltexrruucshdpnurseoafevisciazjywgiqoryyncjcwzfgxtvtukqrzntthwfqr");
        check("abca", "aabc");
        check("abaabbaa", "aaabaabb");
        check("bbaabbabaa", "aabbaabbab");
        check("aaca", "aaac");
        check("bccbacbbcbcbc", "acbbcbcbcbccb");
        check("a", "a");
        check("ababaa", "aaabab");
        check("ababdabaa", "aaababdab");
        check("aavavanvaavaaz", "aavaazaavavanv");

        every(1, 12);
        every(2, 11);
        every(3, 7);
        Random random = new Random(1110);
        for (int round = 0; round < 1500; round++) {
            String s = random(random, 1 + random.nextInt(60), 1 + random.nextInt(round % 5 == 0 ? 26 : 3));
            check(round % 3 == 0 ? s.repeat(1 + random.nextInt(3)) : s);
        }

        // Large shapes
        int n = slow ? 3_000 : hash ? 200_000 : 1_000_000;
        check("a".repeat(n), "a".repeat(n));
        turned("a".repeat(n - 1) + "b", 1);
        turned("a".repeat(n - 1) + "b", n / 2);
        turned("a".repeat(n - 1) + "b", n - 1);
        turned("ab".repeat(n / 2), 1);
        turned("ab".repeat(n / 2 - 1) + "bb", n / 3);
        turned("a".repeat(n / 2) + "b".repeat(n / 2), n / 2);
        turned("a".repeat(n / 2) + "b" + "a".repeat(n / 2 - 2) + "b", n / 2 + 1);
        // One run of 40 a in random letters, all other runs are shorter: the answer starts there
        StringBuilder sb = new StringBuilder("a".repeat(40)).append(random(random, n - 41, 26)).append('z');
        turned(sb.toString(), n / 5);
        // A Fibonacci word is p + "ab" or p + "ba", and its smallest rotation is "a" + p + "b" (checked for 987 letters)
        String f = fibonacci(987);
        if (!plain(f).equals("a" + f.substring(0, 985) + "b")) throw new IllegalStateException("Fibonacci word");
        f = fibonacci(slow ? 2_584 : hash ? 196_418 : 832_040);
        turned("a" + f.substring(0, f.length() - 2) + "b", f.length() / 3);
        System.out.println("PASS " + cases + " cases");
    }
}
