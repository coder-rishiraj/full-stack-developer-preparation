import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Bracket Sequences I page (run by `npm run problems:verify`).
 * Up to n = 14, all 2^n strings are written and checked by removing "()" again and again. Larger even n are compared with
 * (2k)! / (k! (k + 1)!) computed from prime factors, without any division modulo a prime.
 * Slow rungs: the program that writes all beginnings (method "write") only gets n up to 20, the program with the table over
 * lengths (method "table") n up to 3000, and the program that splits at the first pair (method "split") n up to 8000.
 * The recommended program gets every n up to 1,000,000.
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

    static int largest = 1_000_000;

    static int count(int n) {
        int good = 0;
        for (int code = 0; code < 1 << n; code++) {
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < n; i++) s.append((code >> i & 1) == 1 ? '(' : ')');
            for (int at = s.indexOf("()"); at >= 0; at = s.indexOf("()")) s.delete(at, at + 2);
            if (s.length() == 0) good++;
        }
        return good;
    }

    static long reference(int n) {
        return n % 2 == 1 ? 0 : byPrimes(n, n / 2, n / 2 + 1);
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > 1_000_000) throw new IllegalStateException("bad n");
        if (n > largest) return;
        long want = reference(n);
        if (n <= 14 && count(n) != want) throw new IllegalStateException("the reference is wrong");
        compare(n + "\n", want);
    }

    static void one(int n, long expected) throws Exception {
        if (reference(n) != expected) throw new IllegalStateException("bad expected value");
        check(n);
    }

    static void refuse(int n) throws Exception {
        try {
            check(n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        if (has("write")) largest = 20;
        if (has("table")) largest = 3000;
        if (has("split")) largest = 8000;
        refuse(0);
        refuse(-2);
        refuse(1_000_001);

        one(6, 5);
        one(1, 0);
        one(2, 1);
        one(3, 0);
        one(4, 2);
        one(8, 14);
        one(10, 42);
        one(36, 477638700);
        one(38, 767263183);
        for (int n = 1; n <= 80; n++) check(n);
        check(999);
        check(1000);
        check(3000);
        check(8000);
        Random r = new Random(2064);
        for (int i = 0; i < 12; i++) check(2 * (1 + r.nextInt(500_000)));
        for (int i = 0; i < 5; i++) check(1 + r.nextInt(1_000_000));
        check(999_998);
        check(999_999);
        check(1_000_000);
        System.out.println("PASS " + cases + " cases");
    }
}
