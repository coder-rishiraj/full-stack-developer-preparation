import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Dice Probability page (run by `npm run problems:verify`).
 * The reference counts the outcomes with an inclusion-exclusion formula in whole numbers and rounds the exact
 * fraction with BigDecimal. For up to 5 throws, the formula itself is compared with a list of all outcomes.
 * Slow rung: the program with a method "tryAll" visits 6^n outcomes, so it only gets inputs with n up to 7.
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

    static BigInteger choose(int n, int k) {
        BigInteger c = BigInteger.ONE;
        for (int i = 1; i <= k; i++) c = c.multiply(BigInteger.valueOf(n - k + i)).divide(BigInteger.valueOf(i));
        return c;
    }

    /** Outcomes of n throws with a sum of at most s, by inclusion-exclusion over the throws above 6. */
    static BigInteger atMost(int n, int s) {
        BigInteger total = BigInteger.ZERO;
        for (int i = 0; i <= n && s - 6 * i >= n; i++) {
            BigInteger part = choose(n, i).multiply(choose(s - 6 * i, n));
            total = i % 2 == 0 ? total.add(part) : total.subtract(part);
        }
        return total;
    }

    static long plain(int n, int sum, int a, int b) {
        if (n == 0) return a <= sum && sum <= b ? 1 : 0;
        long good = 0;
        for (int face = 1; face <= 6; face++) good += plain(n - 1, sum + face, a, b);
        return good;
    }

    static void check(int n, int a, int b) throws Exception {
        if (n < 1 || n > 100 || a < 1 || a > b || b > 6 * n) throw new IllegalStateException("bad: " + n + " " + a + " " + b);
        if (slow && n > 7) return;
        BigInteger good = atMost(n, b).subtract(atMost(n, a - 1));
        if (n <= 5 && good.longValueExact() != plain(n, 0, a, b)) throw new IllegalStateException("the reference is wrong");
        BigDecimal answer = new BigDecimal(good).divide(new BigDecimal(BigInteger.valueOf(6).pow(n)), 100, RoundingMode.DOWN);
        compare(n + " " + a + " " + b + "\n", answer.setScale(6, RoundingMode.HALF_EVEN).toPlainString());
    }

    static void check(int n, int a, int b, String expected) throws Exception {
        if (!slow || n <= 7) compare(n + " " + a + " " + b + "\n", expected);
        check(n, a, b);
    }

    static void refuse(int n, int a, int b) throws Exception {
        try {
            check(n, a, b);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("tryAll")) slow = true;
        refuse(0, 1, 1);
        refuse(101, 1, 1);
        refuse(2, 0, 3);
        refuse(2, 5, 4);
        refuse(2, 5, 13);

        // Examples, dry runs and edge cases of the page
        check(2, 9, 10, "0.194444");
        check(1, 2, 2, "0.166667");
        check(2, 1, 4, "0.166667");
        check(2, 1, 1, "0.000000");
        check(3, 3, 3, "0.004630");
        check(3, 1, 18, "1.000000");
        check(8, 2, 48, "1.000000");
        check(24, 24, 72, "0.085048");
        check(25, 25, 75, "0.080310");
        check(91, 244, 359, "0.994163");                    // the input closest to a rounding border
        check(100, 340, 360, "0.460818");
        check(100, 1, 600, "1.000000");
        check(100, 1, 99, "0.000000");
        check(100, 600, 600, "0.000000");
        // Every input with at most 4 throws, then random ones for every n
        for (int n = 1; n <= 4; n++) for (int a = 1; a <= 6 * n; a++) for (int b = a; b <= 6 * n; b++) check(n, a, b);
        Random random = new Random(1725);
        for (int n = 1; n <= 100; n++) {
            for (int i = 0; i < 6; i++) {
                int x = 1 + random.nextInt(6 * n), y = 1 + random.nextInt(6 * n);
                check(n, Math.min(x, y), Math.max(x, y));
            }
            int middle = 7 * n / 2;
            check(n, Math.max(1, middle - random.nextInt(20)), Math.min(6 * n, middle + random.nextInt(20)));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
