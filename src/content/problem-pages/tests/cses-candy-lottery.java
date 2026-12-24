import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;

/**
 * Tests for every "public class Main" on the Candy Lottery page (run by `npm run problems:verify`).
 * The reference adds up x * P(maximum = x) in whole numbers and rounds the exact fraction with BigDecimal.
 * For up to 5000 outcomes it is itself compared with a list of all outcomes.
 * Slow rung: the program with a method "tryAll" visits k^n outcomes, so it only gets inputs with at most 100,000.
 */
class Tests {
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

    static void compare(String input, String want) throws Exception {
        String got = run(input).trim();
        if (!got.equals(want)) throw new AssertionError("expected " + want + " but got " + got + " for " + input);
        cases++;
    }

    /** The exact answer: the sum of x * P(maximum = x). */
    static String exact(int n, int k) {
        BigInteger total = BigInteger.ZERO;
        BigInteger before = BigInteger.ZERO;
        for (int x = 1; x <= k; x++) {
            BigInteger upTo = BigInteger.valueOf(x).pow(n);
            total = total.add(upTo.subtract(before).multiply(BigInteger.valueOf(x)));
            before = upTo;
        }
        // Cutting off after 210 digits is safe: a tie has only 7 digits after the point, so it stays exact
        BigDecimal answer = new BigDecimal(total).divide(new BigDecimal(before), 210, RoundingMode.DOWN);
        return answer.setScale(6, RoundingMode.HALF_EVEN).toPlainString();
    }

    static long plain(int left, int max, int k) {
        if (left == 0) return max;
        long total = 0;
        for (int candies = 1; candies <= k; candies++) total += plain(left - 1, Math.max(max, candies), k);
        return total;
    }

    static void check(int n, int k) throws Exception {
        if (n < 1 || n > 100 || k < 1 || k > 100) throw new IllegalStateException("bad: " + n + " " + k);
        double outcomes = Math.pow(k, n);
        if (slow && outcomes > 100_000) return;
        String want = exact(n, k);
        if (outcomes <= 5_000) {
            BigDecimal listed = new BigDecimal(plain(n, 0, k)).divide(BigDecimal.valueOf(k).pow(n), 210, RoundingMode.DOWN);
            if (!listed.setScale(6, RoundingMode.HALF_EVEN).toPlainString().equals(want)) {
                throw new IllegalStateException("the reference is wrong");
            }
        }
        compare(n + " " + k + "\n", want);
    }

    static void check(int n, int k, String expected) throws Exception {
        if (!exact(n, k).equals(expected)) throw new IllegalStateException("bad expected value " + expected);
        check(n, k);
    }

    static void refuse(int n, int k) throws Exception {
        try {
            check(n, k);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("tryAll")) slow = true;
        refuse(0, 1);
        refuse(1, 0);
        refuse(101, 1);
        refuse(1, 101);

        // Examples, dry runs and edge cases of the page
        check(2, 3, "2.444444");
        check(1, 2, "1.500000");
        check(1, 1, "1.000000");
        check(1, 100, "50.500000");
        check(100, 1, "1.000000");
        check(100, 100, "99.427886");
        // The six inputs that end in exactly half a millionth
        check(2, 64, "43.164062");
        check(3, 32, "24.492188");
        check(4, 4, "3.617188");
        check(4, 20, "16.483338");
        check(7, 2, "1.992188");
        check(7, 10, "9.191958");
        check(33, 62);                                      // the closest one that is no tie
        // Every small input, then a grid over the whole range
        for (int n = 1; n <= 12; n++) for (int k = 1; k <= 100; k++) check(n, k);
        for (int n = 13; n <= 100; n += 3) for (int k = 1; k <= 100; k += 1 + n % 5) check(n, k);
        System.out.println("PASS " + cases + " cases");
    }
}
