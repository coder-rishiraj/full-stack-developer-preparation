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
 * Tests for every "public class Main" on the CSES Distinct Subsequences page (run by `npm run problems:verify`).
 * Short strings are compared with a set of all strings from all 2^n choices. Long ones are compared with a
 * count by length and last letter, or by last letter only, computed with other formulas than on the page.
 * Slow rungs: "keepOrDrop" (Approach 1) only gets up to 16 letters, because it makes 2^(n+1) - 1 calls.
 * "walk" (Approach 2) only gets strings with at most 300,000 results, because it makes one call for each.
 */
class Tests {
    static final long MOD = 1_000_000_007L;
    static int cases = 0;
    static int maxLength = 500_000;
    static double maxStrings = Double.POSITIVE_INFINITY;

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

    static long allChoices(String s) {
        Set<String> strings = new HashSet<>();
        for (int mask = 1; mask < 1 << s.length(); mask++) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < s.length(); i++) if ((mask >> i & 1) == 1) sb.append(s.charAt(i));
            strings.add(sb.toString());
        }
        return strings.size();
    }

    /** ends[c] = different strings that end with c. A new c gives 1 (c alone) + all strings so far. */
    static long byLastLetter(String s) {
        long[] ends = new long[26];
        for (int i = 0; i < s.length(); i++) {
            long sum = 1;
            for (long e : ends) sum += e;
            ends[s.charAt(i) - 'a'] = sum % MOD;
        }
        long sum = 0;
        for (long e : ends) sum += e;
        return sum % MOD;
    }

    /** The same without a modulus, only to see how large the number is. */
    static double size(String s) {
        double[] ends = new double[26];
        for (int i = 0; i < s.length(); i++) {
            double sum = 1;
            for (double e : ends) sum += e;
            ends[s.charAt(i) - 'a'] = sum;
        }
        double sum = 0;
        for (double e : ends) sum += e;
        return sum;
    }

    static void check(String s) throws Exception {
        if (s.length() < 1 || s.length() > 500_000) throw new IllegalStateException("bad length");
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) < 'a' || s.charAt(i) > 'z') throw new IllegalStateException("bad letter");
        }
        long want = byLastLetter(s);
        if (s.length() <= 12 && allChoices(s) != want) throw new IllegalStateException("the reference is wrong: " + s);
        if (s.length() > maxLength || size(s) > maxStrings) return;
        String got = run(s + "\n").trim();
        if (!got.equals("" + want)) {
            String shown = s.length() > 60 ? s.length() + " letters" : s;
            throw new AssertionError(shown + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(String s, long want) throws Exception {
        if (byLastLetter(s) != want) throw new IllegalStateException("bad expected value for " + s);
        check(s);
    }

    static void refuse(String s) throws Exception {
        try {
            check(s);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static String text(Random random, int length, int letters) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) sb.append((char) ('a' + random.nextInt(letters)));
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("keepOrDrop")) maxLength = 16;
            if (m.getName().equals("walk")) maxStrings = 300_000;
        }
        refuse("");
        refuse("aB");
        refuse("a b");
        refuse("a".repeat(500_001));

        expect("aybabtu", 103);                             // the CSES example
        expect("aba", 6);                                   // Example 2 and the dry runs
        // Edge cases
        expect("h", 1);
        expect("aaaa", 4);
        expect("abcd", 15);
        expect("aa", 2);
        expect("abab", 11);
        expect("ylazqloicx", 991);
        expect("aabababbababaababaababbabaabbaabababababaabb", 1_000_000_006);  // official: the number is 0 mod p
        expect("abcdefghijklmnopqrstuvwxyz", (1 << 26) - 1);
        expect("abcdefghijklmnopqrstuvwxyzabcd", byLastLetter("abcdefghijklmnopqrstuvwxyzabcd"));

        Random random = new Random(408);
        for (int t = 0; t < 1500; t++) check(text(random, 1 + random.nextInt(12), 1 + random.nextInt(4)));
        for (int t = 0; t < 40; t++) check(text(random, 13 + random.nextInt(4), 1 + random.nextInt(26)));
        for (int t = 0; t < 200; t++) check(text(random, 1 + random.nextInt(3000), 1 + random.nextInt(26)));
        // The largest inputs
        expect("a".repeat(500_000), 500_000);
        check(text(random, 500_000, 26));
        check(text(random, 500_000, 2));
        check("abcdefghijklmnopqrstuvwxyz".repeat(19_231).substring(0, 500_000));
        System.out.println("PASS " + cases + " cases");
    }
}
