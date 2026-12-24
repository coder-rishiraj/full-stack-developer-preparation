import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Bracket Sequences II page (run by `npm run problems:verify`).
 * For n up to 9, every possible prefix is checked by writing all endings and removing "()" again and again. Up to n = 2000
 * the answers are compared with a table over balances that starts with the prefix. For larger n, both binomial coefficients
 * come from their prime factors, without any division modulo a prime.
 * Slow rungs: the program that writes all endings (method "write") only gets inputs with at most 18 places left, and the
 * program with the table (method "table") at most 2000. The others get every input up to n = 1,000,000.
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

    static int count(int n, String prefix) {
        int left = n - prefix.length(), good = 0;
        for (int code = 0; code < 1 << left; code++) {
            StringBuilder s = new StringBuilder(prefix);
            for (int i = 0; i < left; i++) s.append((code >> i & 1) == 1 ? '(' : ')');
            for (int at = s.indexOf("()"); at >= 0; at = s.indexOf("()")) s.delete(at, at + 2);
            if (s.length() == 0) good++;
        }
        return good;
    }

    /** Forward table: beginnings of the whole sequence that agree with the prefix, by balance. */
    static long byTable(int n, String prefix) {
        long[] ways = new long[n + 3];                      // shifted by one place, so ways[0] stays 0
        ways[1] = 1;
        for (int i = 0; i < n; i++) {
            long[] next = new long[n + 3];
            for (int b = 1; b <= n + 1; b++) {
                if (i >= prefix.length() || prefix.charAt(i) == '(') next[b] += ways[b - 1];
                if (i >= prefix.length() || prefix.charAt(i) == ')') next[b] += ways[b + 1];
                next[b] %= MOD;
            }
            ways = next;
        }
        return ways[1];
    }

    static long byFormula(int n, String prefix) {
        int open = 0, left = n - prefix.length();
        for (char c : prefix.toCharArray()) {
            open += c == '(' ? 1 : -1;
            if (open < 0) return 0;
        }
        int ups = (left - open) / 2;
        if (open > left || (left - open) % 2 != 0) return 0;
        return (byPrimes(left, ups, left - ups) - (ups == 0 ? 0 : byPrimes(left, ups - 1, left - ups + 1)) + MOD) % MOD;
    }

    static void check(int n, String prefix) throws Exception {
        if (n < 1 || n > 1_000_000 || prefix.length() < 1 || prefix.length() > n || !prefix.matches("[()]*")) {
            throw new IllegalStateException("bad case");
        }
        long want = byFormula(n, prefix);
        if (n <= 2000 && byTable(n, prefix) != want) throw new IllegalStateException("the reference is wrong");
        if (n <= 9 && count(n, prefix) != want) throw new IllegalStateException("the reference is wrong");
        int left = n - prefix.length();
        if (has("write") && left > 18 || has("table") && left > 2000) return;
        compare(n + "\n" + prefix + "\n", want);
    }

    static void one(int n, String prefix, long want) throws Exception {
        if (byFormula(n, prefix) != want) throw new IllegalStateException("bad expected value");
        check(n, prefix);
    }

    static void refuse(int n, String prefix) throws Exception {
        try {
            check(n, prefix);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static String repeat(char c, int n) {
        char[] s = new char[n];
        Arrays.fill(s, c);
        return new String(s);
    }

    /** A random beginning of the given length that never drops below 0. */
    static String beginning(Random r, int length, int percentOpen) {
        StringBuilder s = new StringBuilder();
        for (int i = 0, open = 0; i < length; i++) {
            boolean up = open == 0 || r.nextInt(100) < percentOpen;
            s.append(up ? '(' : ')');
            open += up ? 1 : -1;
        }
        return s.toString();
    }

    public static void main(String[] args) throws Exception {
        refuse(6, "");
        refuse(2, "(((");
        refuse(6, "(a");
        refuse(1_000_001, "(");
        refuse(0, "(");

        one(6, "(()", 2);
        one(8, "(((", 4);
        one(8, "())(", 0);
        one(8, "(((((", 0);
        one(9, "(()", 0);
        one(8, "(()())()", 1);
        one(4, "(()(", 0);
        one(1, "(", 0);
        one(1, ")", 0);
        one(2, "()", 1);
        one(6, "(((", 1);
        one(4, ")(", 0);
        one(10, "((((", 5);
        one(6, "(", 5);
        one(100, "(()(((", 357390580);
        for (int n = 1; n <= 9; n++) {
            for (int k = 1; k <= n; k++) {
                for (int code = 0; code < 1 << k; code++) {
                    StringBuilder s = new StringBuilder();
                    for (int i = 0; i < k; i++) s.append((code >> i & 1) == 1 ? '(' : ')');
                    check(n, s.toString());
                }
            }
        }
        Random r = new Random(2187);
        for (int i = 0; i < 60; i++) {
            int n = 10 + r.nextInt(300);
            check(n, beginning(r, Math.max(1, n - r.nextInt(n)), 30 + r.nextInt(40)));
        }
        check(2000, "(");
        check(2000, "((((((((((");

        int max = 1_000_000;
        check(max, "(");
        check(max - 1, "(");
        check(max, repeat('(', max / 2));
        check(max, repeat('(', max / 2 + 1));
        check(max, repeat('(', max / 2 - 1) + ")");
        check(max, repeat('(', 1000));
        check(max, ")" + repeat('(', 10));
        check(max, repeat('(', max / 2) + repeat(')', max / 2));
        check(max, repeat('(', max / 2) + repeat(')', max / 2 - 1) + "(");
        for (int i = 0; i < 6; i++) {
            String s = beginning(r, 1 + r.nextInt(max / 2), 50);
            check(max, s);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
