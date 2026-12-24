import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Christmas Party page (run by `npm run problems:verify`).
 * Up to n = 9, all orders of the gifts are built and checked. Up to n = 1000 the answers are compared with the exact
 * values of D(n) = n * D(n - 1) + (-1)^n in BigInteger. Beyond that, the same rule is used modulo 10^9 + 7. No program on
 * the page uses this rule.
 * Slow rungs: the program that tries all orders (method "assign") only gets n up to 9, and the program over sets of gifts
 * (method "overSets") only n up to 18. The others get every n up to 1,000,000.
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

    static int largest = 1_000_000;
    static final long[] want = new long[1_000_001];

    /** Builds all orders of n gifts by swapping and counts those without a gift at its own place. */
    static int count(int[] gift, int at) {
        if (at == gift.length) {
            for (int i = 0; i < gift.length; i++) if (gift[i] == i) return 0;
            return 1;
        }
        int good = 0;
        for (int j = at; j < gift.length; j++) {
            swap(gift, at, j);
            good += count(gift, at + 1);
            swap(gift, at, j);
        }
        return good;
    }

    static void swap(int[] a, int i, int j) {
        int t = a[i];
        a[i] = a[j];
        a[j] = t;
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > 1_000_000) throw new IllegalStateException("bad n");
        if (n <= largest) compare(n + "\n", want[n]);
    }

    static void one(int n, long expected) throws Exception {
        if (want[n] != expected) throw new IllegalStateException("bad expected value");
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
        if (has("assign")) largest = 9;
        if (has("overSets")) largest = 18;
        want[0] = 1;
        for (int i = 1; i < want.length; i++) want[i] = (want[i - 1] * i + (i % 2 == 0 ? 1 : MOD - 1)) % MOD;
        BigInteger exact = BigInteger.ONE;
        for (int i = 1; i <= 1000; i++) {
            exact = exact.multiply(BigInteger.valueOf(i)).add(BigInteger.valueOf(i % 2 == 0 ? 1 : -1));
            if (exact.mod(BigInteger.valueOf(MOD)).longValue() != want[i]) throw new IllegalStateException("the reference is wrong");
            if (i <= 9) {
                int[] gift = new int[i];
                for (int j = 0; j < i; j++) gift[j] = j;
                if (count(gift, 0) != want[i]) throw new IllegalStateException("the reference is wrong");
            }
        }
        refuse(0);
        refuse(-1);
        refuse(1_000_001);

        one(1, 0);
        one(2, 1);
        one(3, 2);
        one(4, 9);
        one(5, 44);
        one(6, 265);
        one(12, 176214841);
        one(13, 290792918);
        for (int n = 1; n <= 150; n++) check(n);
        Random r = new Random(1717);
        for (int i = 0; i < 30; i++) check(1 + r.nextInt(1_000_000));
        check(999_999);
        check(1_000_000);
        System.out.println("PASS " + cases + " cases");
    }
}
