import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Counting Bits page (run by `npm run problems:verify`).
 * Small n are compared with a running sum of Long.bitCount. Large n are compared with a digit
 * DP in BigInteger: go through the binary digits of n and count, for every 1, the numbers that have a
 * 0 there and any digits behind it. The rung that visits every number (method "ones") only gets
 * n up to 2,000,000. Two large official CSES tests are included.
 */
class Tests {
    static final long MAX = 1_000_000_000_000_000L;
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

    static long reference(long n) {
        String digits = Long.toBinaryString(n);
        BigInteger total = BigInteger.ZERO;
        int onesBefore = 0;
        for (int i = 0; i < digits.length(); i++) {
            if (digits.charAt(i) == '0') continue;
            int behind = digits.length() - 1 - i;
            BigInteger numbers = BigInteger.ONE.shiftLeft(behind);
            // these numbers keep the ones before this place; behind it, half of all digits are ones
            total = total.add(numbers.multiply(BigInteger.valueOf(onesBefore)));
            total = total.add(numbers.multiply(BigInteger.valueOf(behind)).shiftRight(1));
            onesBefore++;
        }
        return total.add(BigInteger.valueOf(onesBefore)).longValueExact();
    }

    static void check(long n, long expected) throws Exception {
        if (n < 1 || n > MAX) throw new IllegalStateException("bad test case: n = " + n);
        if (reference(n) != expected) throw new IllegalStateException("bad expected value for n = " + n);
        if (slow && n > 2_000_000) return;
        String got = run(n + "\n").trim();
        if (!got.equals(Long.toString(expected))) {
            throw new AssertionError("n = " + n + ": expected " + expected + " but got " + got);
        }
        cases++;
    }

    static void refuse(long n, long expected) throws Exception {
        try {
            check(n, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: n = " + n);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("ones")) slow = true;
        }
        refuse(0, 0);
        refuse(MAX + 1, reference(MAX + 1));
        refuse(7, 9);

        // Examples, dry runs, edge cases and traces on the page
        check(7, 12);
        check(6, 9);
        check(1, 1);
        check(5, 7);
        check(8, 13);
        check(MAX, 24_784_747_400_675_348L);
        check((1L << 49) - 1, 13_792_273_858_822_144L);
        // Official CSES tests with large n
        check(303_021_765_044_187L, 7_250_167_017_244_884L);
        check(390_977_392_667_778L, 9_400_236_781_929_604L);

        long sum = 0;
        for (int n = 1; n <= 1_500; n++) {
            sum += Long.bitCount(n);
            check(n, sum);
        }
        for (int i = 11; i < 50; i++) {
            check((1L << i) - 1, reference((1L << i) - 1));
            check(1L << i, reference(1L << i));
            check((1L << i) + 1, reference((1L << i) + 1));
        }
        Random random = new Random(1146);
        for (int t = 0; t < 3_000; t++) {
            long n = 1 + (random.nextLong() >>> 1) % (slow ? 5_000 : 1L << (1 + random.nextInt(49)));
            check(n, reference(n));
        }
        if (slow) check(2_000_000, reference(2_000_000));
        System.out.println("PASS " + cases + " cases");
    }
}
