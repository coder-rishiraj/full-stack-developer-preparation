import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Shortest Subsequence page (run by
 * `npm run problems:verify`). Many answers are right, so each output is checked: only the letters A, C, G, T,
 * not a subsequence of the input, and no longer than necessary. The smallest length comes from
 * the set of all subsequences (short inputs) and from a table of next positions (all inputs).
 * The first rung (method "firstAbsent") tests up to 4 + 16 + ... + 4^length strings, so it only gets
 * inputs with n * 4^length <= 4,000,000. The others get n = 10^6.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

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

    static void validate(String s) {
        if (s.length() < 1 || s.length() > 1_000_000) throw new IllegalStateException("bad n: " + s.length());
        for (int i = 0; i < s.length(); i++) {
            if ("ACGT".indexOf(s.charAt(i)) < 0) throw new IllegalStateException("bad letter: " + s.charAt(i));
        }
    }

    /** The smallest length of a missing string, from the set of all subsequences. */
    static int bySet(String s) {
        Set<String> all = new HashSet<>();
        all.add("");
        for (char c : s.toCharArray()) for (String t : all.toArray(new String[0])) all.add(t + c);
        for (int length = 1, power = 4; ; length++, power *= 4) {
            int found = 0;
            for (String t : all) if (t.length() == length) found++;
            if (found < power) return length;
        }
    }

    /** The same from right to left: 1 + the best over the next A, C, G and T. */
    static int byTable(String s) {
        int n = s.length();
        int[] best = new int[n + 1];
        int[] next = {-1, -1, -1, -1};
        best[n] = 1;
        for (int i = n - 1; i >= 0; i--) {
            next["ACGT".indexOf(s.charAt(i))] = i + 1;
            best[i] = Integer.MAX_VALUE;
            for (int p : next) best[i] = Math.min(best[i], 1 + (p < 0 ? 0 : best[p]));
        }
        return best[0];
    }

    /** Null if the output is a right answer, otherwise what is wrong with it. */
    static String problem(String s, int length, String output) {
        String[] parts = output.trim().split("\\s+");
        if (parts.length != 1 || !parts[0].matches("[ACGT]+")) return "not one DNA string";
        String t = parts[0];
        if (t.length() != length) return "length " + t.length() + " instead of " + length;
        int matched = 0;
        for (int i = 0; i < s.length() && matched < t.length(); i++) if (s.charAt(i) == t.charAt(matched)) matched++;
        return matched == t.length() ? "it is a subsequence" : null;
    }

    static void check(String s) throws Exception {
        validate(s);
        int length = byTable(s);
        if (s.length() <= 9 && bySet(s) != length) throw new IllegalStateException("the judges disagree on " + s);
        if (slow && (length > 10 || (long) s.length() << 2 * length > 4_000_000)) return;
        String output = run(s + "\n"), wrong = problem(s, length, output);
        if (wrong != null) {
            String shown = s.length() > 100 ? s.substring(0, 100) + "..." : s;
            throw new AssertionError(shown + ": " + wrong + (output.length() < 100 ? " (" + output.trim() + ")" : ""));
        }
        cases++;
    }

    static void check(int length, String s) throws Exception {
        validate(s);
        if (byTable(s) != length) throw new IllegalStateException("bad expected length for " + s);
        check(s);
    }

    static void refuse(String s) throws Exception {
        try {
            check(1, s);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s);
    }

    static void wrong(String s, int length, String output) {
        if (problem(s, length, output) == null) throw new AssertionError("a wrong answer was accepted: " + output);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("firstAbsent")) slow = true;
        refuse("");
        refuse("ACGU");
        refuse("acgt");
        refuse("A".repeat(1_000_001));
        refuse("ACGT");                                  // a wrong expected length

        // The checker itself
        for (String right : new String[] {"AAA", "TTA", "TTT\n", "TGA", "TGC", "CAA"}) {
            String what = problem("ACGTACGT", 3, right);
            if (what != null) throw new AssertionError(right + " was refused: " + what);
        }
        wrong("ACGTACGT", 3, "ACG");                     // a subsequence
        wrong("ACGTACGT", 3, "AAAA");                    // too long
        wrong("ACGTACGT", 3, "TT");                      // a subsequence, and too short
        wrong("ACGTACGT", 3, "XXX");
        wrong("ACGTACGT", 3, "AAA AAA");
        wrong("ACGTACGT", 3, "");

        // Example, dry runs, official tests, edge cases and mistakes on the page
        check(3, "ACGTACGT");
        check(2, "GATTCAG");
        check(2, "AACCGGTT");
        check(3, "TGTAACCCGACGTATTACAA");
        check(1, "C");
        check(1, "ACG");
        check(1, "AAAA");
        check(2, "ACGT");
        check(2, "TTTTGCA");
        check(3, "ACGTTGCA");
        check(3, "ACGTTGCAC");

        // The largest inputs
        int n = 1_000_000;
        check(1, "A".repeat(n));
        check(n / 4 + 1, "ACGT".repeat(n / 4));
        check(n / 4 + 1, "ACGTTGCA".repeat(n / 8));
        check(2, "A".repeat(n - 3) + "CGT");
        check(2, "CGT" + "A".repeat(n - 3));
        Random random = new Random(1087);
        for (int few : new int[] {4, 40}) {
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < n; i++) s.append("ACGT".charAt(random.nextInt(few) % 4 == 0 && few > 4 ? 0 : random.nextInt(4)));
            check(s.toString());
        }

        // Every string of up to 6 letters, and random ones
        for (int len = 1; len <= 6; len++) {
            for (int code = 0; code < 1 << 2 * len; code++) {
                StringBuilder s = new StringBuilder();
                for (int i = 0; i < len; i++) s.append("ACGT".charAt(code >> 2 * i & 3));
                check(s.toString());
            }
        }
        for (int t = 0; t < 600; t++) {
            StringBuilder s = new StringBuilder();
            int len = 7 + random.nextInt(t % 2 == 0 ? 3 : 60);
            for (int i = 0; i < len; i++) s.append("ACGT".charAt(random.nextInt(4)));
            check(s.toString());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
