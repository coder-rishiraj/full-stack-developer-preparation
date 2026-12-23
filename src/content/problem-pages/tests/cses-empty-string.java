import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Empty String page (run by `npm run problems:verify`).
 * The expected values come from a different formula: a pairing in which pair p encloses size(p) pairs
 * (itself included) can be removed in m! / (product of all size(p)) orders. The reference adds up
 * 1 / product over all pairings, with inverses modulo 10^9 + 7, and multiplies by m! at the end.
 * For short strings it is itself compared with a search that plays all removals on marked positions.
 * Slow rungs: trying every removal (method "removeAny") only gets strings with at most 300,000 ways and
 * at most 40 characters; the store with whole strings as keys (method "byString") only gets strings with
 * at most 24 characters, or strings of one letter with at most 100.
 */
class Tests {
    static final long MOD = 1_000_000_007L;
    static int cases = 0;
    static boolean every = false, keys = false;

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

    static long reference(String s) {
        int n = s.length();
        if (n % 2 == 1) return 0;
        long[] inverse = new long[n / 2 + 2];
        inverse[1] = 1;
        for (int i = 2; i < inverse.length; i++) inverse[i] = (MOD - MOD / i) * inverse[(int) (MOD % i)] % MOD;
        long[][] sum = new long[n + 2][n + 2];
        for (int l = n; l >= 0; l--) {
            sum[l][l] = 1;
            for (int r = l + 2; r <= n; r += 2) {
                long total = 0;
                for (int k = l + 1; k < r; k += 2) {
                    if (s.charAt(l) == s.charAt(k)) {
                        total = (total + sum[l + 1][k] * sum[k + 1][r] % MOD * inverse[(k - l + 1) / 2]) % MOD;
                    }
                }
                sum[l][r] = total;
            }
        }
        long answer = sum[0][n];
        for (int i = 2; i <= n / 2; i++) answer = answer * i % MOD;
        return answer;
    }

    /** Plays all removals; "gone" marks the positions that were removed. The exact number. */
    static long play(char[] c, int gone) {
        if (gone == (1 << c.length) - 1) return 1;
        long ways = 0;
        int before = -1;
        for (int i = 0; i < c.length; i++) {
            if ((gone >> i & 1) == 1) continue;
            if (before >= 0 && c[before] == c[i]) ways += play(c, gone | 1 << before | 1 << i);
            before = i;
        }
        return ways;
    }

    static boolean oneLetter(String s) {
        return s.chars().allMatch(c -> c == s.charAt(0));
    }

    static void check(String s) throws Exception {
        if (!s.matches("[a-z]{1,500}")) throw new IllegalStateException("bad string of length " + s.length());
        long want = reference(s);
        if (s.length() <= 10 && play(s.toCharArray(), 0) % MOD != want) throw new IllegalStateException("references differ: " + s);
        if (every && (s.length() > 40 || want > 300_000 || oneLetter(s) && s.length() > 14)) return;
        if (keys && s.length() > (oneLetter(s) ? 100 : 24)) return;
        String got = run(s + "\n");
        if (!got.equals("" + want)) throw new AssertionError(s + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(String s, long want) throws Exception {
        if (reference(s) != want) throw new IllegalStateException("bad expected value for " + s);
        check(s);
    }

    static void refuse(String s) throws Exception {
        try {
            check(s);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s);
    }

    static String random(Random random, int n, int letters) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append((char) ('a' + random.nextInt(letters)));
        return b.toString();
    }

    /** A random string that can be emptied: equal pairs are inserted at random places. */
    static String solvable(Random random, int pairs, int letters) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < pairs; i++) {
            char c = (char) ('a' + random.nextInt(letters));
            b.insert(random.nextInt(b.length() + 1), "" + c + c);
        }
        return b.toString();
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("removeAny")) every = true;
            if (m.getName().equals("byString")) keys = true;
        }
        refuse("");
        refuse("aAbb");
        refuse("a b");
        refuse("a".repeat(501));

        // Examples, dry runs, edge cases, strings named on the page, and the short official tests
        expect("aabccb", 3);
        expect("aaaa", 3);
        expect("a", 0);
        expect("aa", 1);
        expect("ab", 0);
        expect("abab", 0);
        expect("abba", 1);
        expect("aabb", 2);
        expect("aaa", 0);
        expect("aabbcc", 6);
        expect("abbacc", 3);
        expect("a".repeat(20), 654_729_075);
        expect("a".repeat(500), 107_842_769);
        expect("a".repeat(499), 0);
        String[] official = {"xxssddkkxxqqssqqjjbb", "aaaaaaaabbbbaaaabbaa", "dyhzuifdqmrxsnfpgcee", "dnqwwiiwwiiwwqnd", "abc"};
        long[] answers = {4_566_240, 68_187_420, 0, 193, 0};
        for (int i = 0; i < official.length; i++) expect(official[i], answers[i]);

        for (int n = 1; n <= 8; n++) {
            for (int code = 0; code < 1 << n; code++) {
                StringBuilder b = new StringBuilder();
                for (int i = 0; i < n; i++) b.append((code >> i & 1) == 1 ? 'b' : 'a');
                check(b.toString());
            }
        }
        Random random = new Random(1080);
        for (int t = 0; t < 150; t++) check(random(random, 1 + random.nextInt(10), 1 + random.nextInt(4)));
        for (int t = 0; t < 150; t++) check(solvable(random, 1 + random.nextInt(6), 1 + random.nextInt(4)));
        for (int t = 0; t < 30; t++) check(solvable(random, 7 + random.nextInt(5), 2 + random.nextInt(4)));
        for (int t = 0; t < 10; t++) check(solvable(random, 13 + random.nextInt(60), 1 + random.nextInt(26)));
        check(solvable(random, 250, 1));
        check(solvable(random, 250, 2));
        check(solvable(random, 250, 26));
        check(random(random, 500, 2));
        check("a".repeat(250) + "b".repeat(250));
        check("ab".repeat(250));
        System.out.println("PASS " + cases + " cases");
    }
}
