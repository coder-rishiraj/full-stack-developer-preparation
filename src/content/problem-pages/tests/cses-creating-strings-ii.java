import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Creating Strings II page (run by `npm run problems:verify`).
 * Short strings are checked by building all orders and collecting them in a set. Every exact answer is also computed with
 * BigInteger, and long strings from the prime factors of the answer, without any division modulo a prime.
 * Slow rung: the program that builds all strings (method "build") only gets strings with at most 300,000 answers.
 * The others get every input, also n = 1,000,000.
 */
class Tests {
    static final long MOD = 1_000_000_007;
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

    static void compare(String input, long want) throws Exception {
        String got = run(input).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("expected " + want + " but got " + got + (input.length() < 300 ? " for\n" + input : ""));
        }
        cases++;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    /** n! / (product of the factorials of parts) modulo MOD, from prime factors (Legendre's formula, no division modulo MOD). */
    static long byPrimes(int n, int... parts) {
        boolean[] composite = new boolean[n + 1];
        long result = 1;
        for (int p = 2; p <= n; p++) {
            if (composite[p]) continue;
            for (long m = (long) p * p; m <= n; m += p) composite[(int) m] = true;
            long count = 0;
            for (long q = p; q <= n; q *= p) {
                count += n / q;
                for (int part : parts) count -= part / q;
            }
            for (long i = 0; i < count; i++) result = result * p % MOD;
        }
        return result;
    }

    static final BigInteger TOO_MANY = BigInteger.valueOf(300_000);

    static int[] counts(String s) {
        int[] count = new int[26];
        for (char c : s.toCharArray()) count[c - 'a']++;
        return count;
    }

    static BigInteger exact(String s) {
        BigInteger above = BigInteger.ONE, below = BigInteger.ONE;
        for (int i = 1; i <= s.length(); i++) above = above.multiply(BigInteger.valueOf(i));
        for (int c : counts(s)) for (int i = 1; i <= c; i++) below = below.multiply(BigInteger.valueOf(i));
        return above.divide(below);
    }

    static void collect(String prefix, String rest, Set<String> all) {
        if (rest.isEmpty()) all.add(prefix);
        for (int i = 0; i < rest.length(); i++) {
            collect(prefix + rest.charAt(i), rest.substring(0, i) + rest.substring(i + 1), all);
        }
    }

    static void check(String s) throws Exception {
        if (!s.matches("[a-z]{1,1000000}")) throw new IllegalStateException("bad string");
        boolean slow = has("build");
        long want;
        if (s.length() <= 400) {
            BigInteger value = exact(s);
            if (s.length() <= 7) {
                Set<String> all = new HashSet<>();
                collect("", s, all);
                if (all.size() != value.intValueExact()) throw new IllegalStateException("the reference is wrong");
            }
            if (slow && value.compareTo(TOO_MANY) > 0) return;
            want = value.mod(BigInteger.valueOf(MOD)).longValue();
            if (want != byPrimes(s.length(), counts(s))) throw new IllegalStateException("the reference is wrong");
        } else {
            if (slow) return;
            want = byPrimes(s.length(), counts(s));
        }
        compare(s + "\n", want);
    }

    static void one(String s, long want) throws Exception {
        if (exact(s).mod(BigInteger.valueOf(MOD)).longValue() != want) throw new IllegalStateException("bad expected value");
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

    static String random(Random r, int n, int letters) {
        char[] s = new char[n];
        for (int i = 0; i < n; i++) s[i] = (char) ('a' + 26 - letters + r.nextInt(letters));
        return new String(s);
    }

    static String repeat(char c, int n) {
        char[] s = new char[n];
        Arrays.fill(s, c);
        return new String(s);
    }

    public static void main(String[] args) throws Exception {
        refuse("");
        refuse("ab c");
        refuse("aBc");
        refuse(repeat('a', 1_000_001));

        one("aabac", 20);
        one("aab", 3);
        one("abc", 6);
        one("a", 1);
        one("z", 1);
        one("aaaa", 1);
        one("aabb", 6);
        one("zzzx", 4);
        one("abcdef", 720);
        one("abcdefghijklm", 227020758);
        one("aabbccddeeffg", 97297200);
        one("aabcdefghijklm", 589145299);
        one("abcdefghijklmnopqrstuvwxyz", 459042011);
        one("level", 30);
        Random r = new Random(1715);
        for (int n = 1; n <= 7; n++) for (int k = 1; k <= 4; k++) for (int i = 0; i < 3; i++) check(random(r, n, k));
        for (int i = 0; i < 60; i++) check(random(r, 8 + r.nextInt(390), 1 + r.nextInt(26)));
        for (int i = 0; i < 40; i++) check(random(r, 8 + r.nextInt(9), 2));

        int max = 1_000_000;
        check(repeat('q', max));
        check(repeat('a', max / 2) + repeat('z', max / 2));
        check(repeat('a', max - 1) + "b");
        check(random(r, max, 26));
        check(random(r, max - 1, 3));
        System.out.println("PASS " + cases + " cases");
    }
}
