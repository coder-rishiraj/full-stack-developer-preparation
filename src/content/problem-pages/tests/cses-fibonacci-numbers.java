import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Fibonacci Numbers page (run by `npm run problems:verify`).
 * Up to n = 2000 the expected values are exact BigInteger sums. Larger ones come from powers of the golden
 * ratio g: with g * g = g + 1, every power is x + y * g for whole x and y, and y is the Fibonacci number.
 * Slow rungs: the plain recursion (method "twoCalls") only gets n up to 25, and the loop over all numbers
 * (method "walk") only gets n up to 20 million. The others get every input, also n = 10^18.
 */
class Tests {
    static final long MOD = 1_000_000_007, MAX = 1_000_000_000_000_000_000L;
    static int cases = 0;
    static long largest = Long.MAX_VALUE;
    static final long[] exact = new long[2001];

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

    static void compare(String input, long[] want) throws Exception {
        String printed = run(input).trim();
        String[] got = printed.isEmpty() ? new String[0] : printed.split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("answer " + (i + 1) + ": expected " + want[i] + " but got " + got[i]
                        + (input.length() < 300 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    static long reference(long n) {
        long x = 1, y = 0, px = 0, py = 1;                  // x + y * g, and the factor px + py * g
        for (long e = n; e > 0; e /= 2) {
            if (e % 2 == 1) {
                long both = y * py % MOD;
                long nx = (x * px + both) % MOD;
                y = (x * py % MOD + y * px % MOD + both) % MOD;
                x = nx;
            }
            long both = py * py % MOD;
            py = (2 * px * py + both) % MOD;
            px = (px * px + both) % MOD;
        }
        if (n <= 2000 && y != exact[(int) n]) throw new IllegalStateException("the reference is wrong for " + n);
        return y;
    }

    static void check(long n) throws Exception {
        if (n < 0 || n > MAX) throw new IllegalStateException("bad n: " + n);
        if (n <= largest) compare(n + "\n", new long[] {reference(n)});
    }

    static void check(long n, long expected) throws Exception {
        if (reference(n) != expected) throw new IllegalStateException("bad expected value for " + n);
        check(n);
    }

    static void refuse(long n) throws Exception {
        try {
            check(n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        if (has("twoCalls")) largest = 25;
        if (has("walk")) largest = 20_000_000;
        BigInteger f = BigInteger.ZERO, g = BigInteger.ONE;
        for (int i = 0; i <= 2000; i++) {
            exact[i] = f.mod(BigInteger.valueOf(MOD)).longValue();
            BigInteger sum = f.add(g);
            f = g;
            g = sum;
        }
        refuse(-1);
        refuse(MAX + 1);

        check(10, 55);
        check(0, 0);
        check(1, 1);
        check(2, 1);
        check(4, 3);
        check(5, 5);
        check(13, 233);
        check(44, 701408733);
        check(45, 134903163);
        check(46, 836311896);
        check(50, 586268941);
        check(123, 705147960);
        check(20_000_000);
        for (int n = 0; n <= 300; n++) check(n);
        check(2 * (MOD + 1), 0);                            // the remainders start again here
        check(2 * (MOD + 1) + 1, 1);
        check(MOD + 1, 0);
        check(54774730983471038L, 795317107);
        check(854441722044072015L, 952625812);
        check(MAX);
        check(MAX - 1);
        check((1L << 59) - 1);
        check(1L << 59);
        check((1L << 53) + 1);                              // the first whole number that a double cannot hold
        check(864691128455135231L);                         // 59 of its 60 bits are 1
        Random random = new Random(1722);
        for (int i = 0; i < 200; i++) check((random.nextLong() >>> 1) % (MAX + 1));
        for (int i = 0; i < 20; i++) check(random.nextInt(5000));
        System.out.println("PASS " + cases + " cases");
    }
}
