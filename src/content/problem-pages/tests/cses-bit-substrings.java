import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Bit Substrings page (run by `npm run problems:verify`).
 * Up to n = 2000, the expected answer comes from counting the ones of every substring. For longer strings the
 * output is checked without computing it: let c[j] be the number of prefixes with j ones. With x and 1/x modulo
 * 1,000,000,007, the product of the values of c at x and at 1/x must be the sum of the squares of c + the sum of
 * answer[k] * (x^k + 1/x^k), at three random places. The sum of all answers must be n * (n + 1) / 2, and answer[0]
 * is compared with the zeros between neighbouring ones.
 * Slow rungs: the method "extendAll" only gets n up to 10,000, "pairGroups" only strings with at most 10,000 ones.
 * All others also get n = 200,000.
 */
class Tests {
    static final long P = 1_000_000_007;
    static int cases = 0;
    static String slow = "";
    static final Random random = new Random(2115);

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
        long[] answer = new long[n + 1];
        for (int end = 1; end <= n; end++) {
            int ones = 0;
            for (int start = end - 1; start >= 0; start--) {
                if (s.charAt(start) == '1') ones++;
                answer[ones]++;
            }
        }
        return answer;
    }

    static void check(String s) throws Exception {
        int n = s.length(), ones = 0;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad length: " + n);
        long[] prefixes = new long[n + 1];
        prefixes[0] = 1;
        long onlyZeros = 0, run = 0;
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if (c != '0' && c != '1') throw new IllegalStateException("bad character: " + c);
            ones += c - '0';
            prefixes[ones]++;
            run = c == '0' ? run + 1 : 0;
            onlyZeros += run;                               // the substrings of zeros that end here
        }
        if (slow.equals("extendAll") && n > 10_000 || slow.equals("pairGroups") && ones > 10_000) return;

        long[] got = numbers(s + "\n", n + 1);
        long sum = 0;
        for (long v : got) sum += v;
        if (sum != (long) n * (n + 1) / 2) throw new AssertionError("the sum of the output is wrong");
        if (got[0] != onlyZeros) throw new AssertionError("wrong answer for k = 0: " + got[0]);
        if (n <= 2000 && !Arrays.equals(direct(s), got)) {
            throw new AssertionError("wrong answer" + (n < 100 ? " for " + s + ": " + Arrays.toString(got) : ""));
        }
        if (!fits(prefixes, got)) throw new AssertionError("wrong answer for n = " + n);
        cases++;
    }

    static void check(String s, long... expected) throws Exception {
        if (!Arrays.equals(direct(s), expected)) throw new IllegalStateException("bad expected values");
        check(s);
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("extendAll") || method.getName().equals("pairGroups")) slow = method.getName();
        }
        refuse("");
        refuse("12");
        refuse("0".repeat(200_001));

        // Examples, dry runs and edge cases of the page
        check("101", 1, 4, 1, 0);
        check("01001", 4, 9, 2, 0, 0, 0);
        check("0", 1, 0);
        check("1", 0, 1);
        check("0000", 10, 0, 0, 0, 0);
        check("1111", 0, 4, 3, 2, 1);
        check("0010", 4, 6, 0, 0, 0);

        // All strings up to length 9, then random ones
        for (int n = 1; n <= 9; n++) {
            for (int mask = 0; mask < 1 << n; mask++) {
                StringBuilder s = new StringBuilder();
                for (int i = 0; i < n; i++) s.append((mask >> i) & 1);
                check(s.toString());
            }
        }
        for (int round = 0; round < 200; round++) check(randomString(1 + random.nextInt(300), random.nextInt(101)));
        for (int n : new int[] {63, 64, 65, 127, 128, 129, 1000, 1023, 1024, 2000}) {
            check("1".repeat(n));
            check(randomString(n, 50));
        }
        check(randomString(10_000, 60));
        // The largest sizes. One 1 in the middle gives the largest answer, 100,000 * 100,001
        int max = 200_000;
        check("0".repeat(99_999) + "1" + "0".repeat(100_000));
        check("0".repeat(max));
        check(randomString(max, 1));
        check("1".repeat(max));
        check(randomString(max, 50));
        check(randomString(max, 95));
        check("0".repeat(60_000) + "1".repeat(70_000) + "0".repeat(70_000));
        check("1".repeat(131_071));
        check("1".repeat(65_536));
        System.out.println("PASS " + cases + " cases");
    }
}
