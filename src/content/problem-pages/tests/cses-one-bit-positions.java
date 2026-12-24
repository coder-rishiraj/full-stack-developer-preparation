import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the One Bit Positions page (run by `npm run problems:verify`).
 * Up to n = 3000, the expected answer comes from comparing all pairs of characters. For longer strings the output
 * is checked without computing it: with x and 1/x modulo 1,000,000,007, the value of the string at x times its
 * value at 1/x must be (number of ones) + the sum of answer[k] * (x^k + 1/x^k), at three random places. The sum of
 * the answers must be the number of pairs of ones.
 * Slow rungs: the method "comparePairs" only gets strings with at most 10,000 ones, "overlap" only n up to 70,000.
 * All others also get n = 200,000.
 */
class Tests {
    static final long P = 1_000_000_007;
    static int cases = 0;
    static String slow = "";
    static final Random random = new Random(2112);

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

    /** The value of the polynomial with these coefficients, by Horner's rule. */
    static long value(long[] coefficients, long x) {
        long v = 0;
        for (int i = coefficients.length - 1; i >= 0; i--) v = (v * x + coefficients[i]) % P;
        return v;
    }

    static long inverse(long x) {
        long result = 1;
        for (long e = P - 2; e > 0; e /= 2) {
            if (e % 2 == 1) result = result * x % P;
            x = x * x % P;
        }
        return result;
    }

    /** Whether sums[k] = sum of list[j] * list[j + k] for all k from 1 on, tested at three random places. */
    static boolean fits(long[] list, long[] sums) {
        long[] positive = sums.clone();
        positive[0] = 0;
        long squares = 0;
        for (long v : list) squares = (squares + v % P * (v % P)) % P;
        for (int round = 0; round < 3; round++) {
            long x = 2 + random.nextInt(1_000_000_000), y = inverse(x);
            long product = value(list, x) * value(list, y) % P;
            if ((value(positive, x) + value(positive, y) + squares) % P != product) return false;
        }
        return true;
    }

    static long[] numbers(String input, int count) throws Exception {
        String[] parts = run(input).trim().split("\\s+");
        if (parts.length != count) throw new AssertionError("expected " + count + " numbers, got " + parts.length);
        long[] got = new long[count];
        for (int i = 0; i < count; i++) {
            got[i] = Long.parseLong(parts[i]);
            if (got[i] < 0) throw new AssertionError("a negative number: " + got[i]);
        }
        return got;
    }

    static String randomString(int n, int onesOfHundred) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < n; i++) s.append(random.nextInt(100) < onesOfHundred ? '1' : '0');
        return s.toString();
    }

    static void refuse(String s) throws Exception {
        try {
            check(s);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static long[] direct(String s) {
        int n = s.length();
        long[] ways = new long[n];
        for (int k = 1; k < n; k++) {
            for (int j = 0; j + k < n; j++) if (s.charAt(j) == '1' && s.charAt(j + k) == '1') ways[k]++;
        }
        return ways;
    }

    static void check(String s) throws Exception {
        int n = s.length(), ones = 0;
        if (n < 2 || n > 200_000) throw new IllegalStateException("bad length: " + n);
        long[] list = new long[n];
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if (c != '0' && c != '1') throw new IllegalStateException("bad character: " + c);
            list[i] = c - '0';
            ones += c - '0';
        }
        if (slow.equals("comparePairs") && ones > 10_000 || slow.equals("overlap") && n > 70_000) return;

        long[] printed = numbers(s + "\n", n - 1), got = new long[n];
        long sum = 0;
        for (int k = 1; k < n; k++) {
            got[k] = printed[k - 1];
            if (got[k] > n - k) throw new AssertionError("impossible number " + got[k] + " for distance " + k);
            sum += got[k];
        }
        if (sum != (long) ones * (ones - 1) / 2) throw new AssertionError("the sum of the output is wrong");
        if (n <= 3000 && !Arrays.equals(direct(s), got)) {
            throw new AssertionError("wrong answer" + (n < 100 ? " for " + s + ": " + Arrays.toString(got) : ""));
        }
        if (!fits(list, got)) throw new AssertionError("wrong answer for n = " + n);
        cases++;
    }

    static void check(String s, long... expected) throws Exception {
        if (!Arrays.equals(Arrays.copyOfRange(direct(s), 1, s.length()), expected)) throw new IllegalStateException("bad expected values");
        check(s);
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("comparePairs") || method.getName().equals("overlap")) slow = method.getName();
        }
        refuse("1");
        refuse("102");
        refuse("1".repeat(200_001));

        // Examples, dry runs and edge cases of the page
        check("1001011010", 1, 2, 3, 0, 2, 1, 0, 1, 0);
        check("1110", 2, 1, 0);
        check("11", 1);
        check("10", 0);
        check("00000", 0, 0, 0, 0);
        check("00100", 0, 0, 0, 0);
        check("11111", 4, 3, 2, 1);
        check("10001", 0, 0, 0, 1);

        // All strings up to length 9, then random ones, also around the word length 64
        for (int n = 2; n <= 9; n++) {
            for (int mask = 0; mask < 1 << n; mask++) {
                StringBuilder s = new StringBuilder();
                for (int i = 0; i < n; i++) s.append((mask >> i) & 1);
                check(s.toString());
            }
        }
        for (int round = 0; round < 200; round++) check(randomString(2 + random.nextInt(300), 10 + random.nextInt(90)));
        for (int n : new int[] {63, 64, 65, 127, 128, 129, 192, 193, 1000, 1024, 1025, 3000}) {
            check("1".repeat(n));
            check(randomString(n, 50));
        }
        check(randomString(10_000, 60));
        check(randomString(65_536, 10));
        check("1" + "0".repeat(65_535) + "1");
        // The largest sizes, also around powers of two
        int max = 200_000;
        check("1".repeat(max));
        check(randomString(max, 50));
        check(randomString(max, 1));
        check("0".repeat(max));
        check("1" + "0".repeat(max - 2) + "1");
        check(randomString(131_072, 90));
        check(randomString(131_073, 90));
        System.out.println("PASS " + cases + " cases");
    }
}
