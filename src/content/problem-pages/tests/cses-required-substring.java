import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Required Substring page (run by `npm run problems:verify`).
 * Short strings are compared with an enumeration in which all letters that are not in the pattern are one
 * symbol with a weight. Longer ones are compared with a map from "the last m - 1 letters" to a count, or,
 * for long patterns, with the power series for strings that avoid the pattern. None of these is on the page.
 * Slow rungs: "build" (Approach 1) writes 26^n strings, so it only gets n up to 3, and three cases with n = 4.
 * Approach 2 (method "finish") compares the pattern with itself again and again, so it only gets inputs with
 * n * m^3 up to 10^8, which leaves out the patterns with 100 letters and n = 1000.
 */
class Tests {
    static final long MOD = 1_000_000_007L;
    static int cases = 0;
    static boolean buildsAll = false, slowSteps = false;
    static int four = 0;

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

    static long power(long base, int e) {
        long r = 1;
        for (int i = 0; i < e; i++) r = r * base % MOD;
        return r;
    }

    static String symbols(String pattern) {
        StringBuilder sb = new StringBuilder();
        for (char c : pattern.toCharArray()) if (sb.indexOf("" + c) < 0) sb.append(c);
        if (sb.length() < 26) sb.append('?');
        return sb.toString();
    }

    static long enumerate(int n, String pattern, String symbols, String text, long weight) {
        if (text.length() == n) return text.contains(pattern) ? weight : 0;
        long sum = 0;
        for (char c : symbols.toCharArray()) {
            long w = c == '?' ? 26 - (symbols.length() - 1) : 1;
            sum += enumerate(n, pattern, symbols, text + c, weight * w % MOD);
        }
        return sum % MOD;
    }

    static long byTails(int n, String pattern) {
        String symbols = symbols(pattern);
        int m = pattern.length();
        Map<String, Long> tails = new HashMap<>();          // strings without the pattern, by their last m - 1 letters
        tails.put("", 1L);
        for (int i = 0; i < n; i++) {
            Map<String, Long> after = new HashMap<>();
            for (Map.Entry<String, Long> e : tails.entrySet()) {
                for (char c : symbols.toCharArray()) {
                    long w = c == '?' ? 26 - (symbols.length() - 1) : 1;
                    String text = e.getKey() + c;
                    if (text.endsWith(pattern)) continue;
                    if (text.length() >= m) text = text.substring(text.length() - m + 1);
                    after.merge(text, e.getValue() * w % MOD, (a, b) -> (a + b) % MOD);
                }
            }
            tails = after;
        }
        long avoid = 0;
        for (long v : tails.values()) avoid += v;
        return ((power(26, n) - avoid) % MOD + MOD) % MOD;
    }

    /** avoid(z) = c(z) / (z^m + (1 - 26z) c(z)), where c marks the shifts at which the pattern fits itself. */
    static long bySeries(int n, String pattern) {
        int m = pattern.length();
        long[] c = new long[n + m + 2], d = new long[n + m + 2], avoid = new long[n + 1];
        for (int k = 0; k < m; k++) if (pattern.startsWith(pattern.substring(k))) c[k] = 1;
        for (int k = 0; k <= m; k++) d[k] = c[k] - (k > 0 ? 26 * c[k - 1] : 0);
        d[m] += 1;
        for (int i = 0; i <= n; i++) {
            long v = c[i];
            for (int k = 1; k <= Math.min(i, m); k++) v = (v - d[k] * avoid[i - k]) % MOD;
            avoid[i] = (v % MOD + MOD) % MOD;
        }
        return ((power(26, n) - avoid[n]) % MOD + MOD) % MOD;
    }

    static void check(int n, String pattern) throws Exception {
        int m = pattern.length();
        if (n < 1 || n > 1000 || m < 1 || m > 100) throw new IllegalStateException("bad size");
        for (char c : pattern.toCharArray()) if (c < 'A' || c > 'Z') throw new IllegalStateException("bad letter");
        long want = bySeries(n, pattern);
        int kinds = symbols(pattern).length();
        if (Math.pow(kinds, n) <= 5000 && enumerate(n, pattern, symbols(pattern), "", 1) != want) {
            throw new IllegalStateException("the references differ: " + n + " " + pattern);
        }
        if (Math.pow(kinds, m - 1) * n * kinds <= 20_000 && byTails(n, pattern) != want) {
            throw new IllegalStateException("the references differ: " + n + " " + pattern);
        }
        if (buildsAll && (n > 4 || n == 4 && four++ >= 3)) return;
        if (slowSteps && (double) n * m * m * m > 1e8) return;
        String got = run(n + "\n" + pattern + "\n").trim();
        if (!got.equals("" + want)) {
            throw new AssertionError(n + " " + pattern + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(int n, String pattern, long want) throws Exception {
        if (bySeries(n, pattern) != want) throw new IllegalStateException("bad expected value for " + pattern);
        check(n, pattern);
    }

    static void refuse(int n, String pattern) throws Exception {
        try {
            check(n, pattern);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + pattern);
    }

    static String text(Random random, int length, int letters) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) sb.append((char) ('A' + random.nextInt(letters)));
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("build")) buildsAll = true;
            if (m.getName().equals("finish")) slowSteps = true;
        }
        refuse(0, "A");
        refuse(1001, "A");
        refuse(5, "");
        refuse(5, "ab");
        refuse(5, "A".repeat(101));

        expect(6, "ABCDB", 52);                             // the CSES example
        expect(3, "AA", 51);                                // Example 2
        expect(5, "ABA", 2027);                             // the dry runs
        // Edge cases
        expect(1, "A", 1);
        expect(3, "ABC", 1);
        expect(2, "ABC", 0);
        expect(1, "A".repeat(100), 0);
        expect(100, "Z".repeat(100), 1);
        expect(2, "Z", 51);
        expect(4, "AAB", 52);
        expect(4, "ABAB", 1);
        expect(4, "AAA", 51);
        // Official CSES tests
        expect(6, "AA", 2_212_651);
        expect(20, "ABABACABABBAB", 254_480_960);
        expect(100, "YWANYWAZYWANYWA", 134_837_038);
        expect(1000, "OMAKARAAA", 408_042_378);

        Random random = new Random(407);
        for (int t = 0; t < 400; t++) {
            check(1 + random.nextInt(9), text(random, 1 + random.nextInt(5), 1 + random.nextInt(3)));
        }
        for (int t = 0; t < 60; t++) {
            check(1 + random.nextInt(1000), text(random, 1 + random.nextInt(6), 1 + random.nextInt(3)));
        }
        for (int t = 0; t < 60; t++) {
            check(1 + random.nextInt(300), text(random, 1 + random.nextInt(60), 1 + random.nextInt(26)));
        }
        // The largest inputs, with patterns that overlap themselves in many ways
        check(1000, "A".repeat(100));
        check(1000, "AB".repeat(50));
        check(1000, "A".repeat(99) + "B");
        check(1000, "A".repeat(49) + "B" + "A".repeat(50));
        check(1000, text(random, 100, 26));
        check(1000, "ABCDEFGHIJKLMNOPQRSTUVWXYZ".repeat(4).substring(0, 100));
        System.out.println("PASS " + cases + " cases");
    }
}
