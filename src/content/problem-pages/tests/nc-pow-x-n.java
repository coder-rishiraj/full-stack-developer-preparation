import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Pow(x, n) page (run by `npm run problems:verify`).
 * Small exponents are compared with exact decimal arithmetic (BigDecimal, one multiplication at a
 * time), large ones with Math.pow. A result may be off by 1e-5 or by a relative 1e-6: a double
 * cannot do better than about |n| * 1e-16 here. The rung that multiplies once per step (method
 * "multiply") gets exponents up to 10^6 only.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

    static boolean allowed(double x, int n) {
        if (!(x > -100 && x < 100) || (x == 0 && n <= 0)) return false;
        double value = Math.pow(x, n);
        return value >= -1e4 && value <= 1e4;
    }

    static double exact(double x, int n) {
        MathContext digits = new MathContext(60);
        BigDecimal product = BigDecimal.ONE, factor = new BigDecimal(x);
        for (int i = 0; i < Math.abs(n); i++) product = product.multiply(factor, digits);
        return (n < 0 ? BigDecimal.ONE.divide(product, digits) : product).doubleValue();
    }

    static void check(double x, int n) {
        if (!allowed(x, n)) throw new IllegalStateException("bad test case: x = " + x + ", n = " + n);
        if (slow && Math.abs((long) n) > 1_000_000) return;
        double want = Math.abs((long) n) <= 300 ? exact(x, n) : Math.pow(x, n);
        double got = new Solution().myPow(x, n);
        if (!(Math.abs(got - want) <= Math.max(1e-5, 1e-6 * Math.abs(want)))) {
            throw new AssertionError("x = " + x + ", n = " + n + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void check(double x, int n, double expected) {
        if (Math.abs(Math.pow(x, n) - expected) > 1e-5) throw new IllegalStateException("bad expected value for " + x + "^" + n);
        check(x, n);
    }

    static void refuse(double x, int n) {
        try {
            check(x, n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + x + "^" + n);
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("multiply")) slow = true;
        }
        refuse(0, 0);
        refuse(0, -1);
        refuse(100, 1);
        refuse(10, 5);

        // Examples, dry runs, edge cases and traces on the page
        check(2, 10, 1024);
        check(2.1, 3, 9.261);
        check(2, -2, 0.25);
        check(2, 13, 8192);
        check(3, 5, 243);
        check(3, 4, 81);
        check(7, 0, 1);
        check(7, 1, 7);
        check(-2, 3, -8);
        check(-2, 4, 16);
        check(-2, -3, -0.125);
        check(0, 5, 0);
        check(0, Integer.MAX_VALUE, 0);
        check(2, Integer.MIN_VALUE, 0);
        check(1, Integer.MIN_VALUE, 1);
        check(-1, Integer.MIN_VALUE, 1);
        check(-1, Integer.MAX_VALUE, -1);
        check(0.5, Integer.MAX_VALUE, 0);
        check(1.000000004, Integer.MAX_VALUE);
        check(0.999999996, Integer.MIN_VALUE);
        check(99.99, 2);
        check(-99.99, 2);
        check(0.0001, -1);

        // Every small exponent for a few bases, then random valid inputs
        for (double x : new double[] {0.5, 0.9, 1, 1.03, 2, 3, 10, -0.7, -1, -1.5, -99}) {
            for (int n = -300; n <= 300; n++) if (allowed(x, n)) check(x, n);
        }
        Random random = new Random(18);
        for (int t = 0; t < 20_000; t++) {
            int n = random.nextInt() >> random.nextInt(32);
            double x = t % 2 == 0 ? random.nextDouble() * 199 - 99.5 : (1 + random.nextGaussian() * 9 / Math.max(1.0, Math.abs((double) n))) * (random.nextBoolean() ? 1 : -1);
            if (Math.abs((long) n) <= (slow ? 5_000 : Long.MAX_VALUE) && allowed(x, n)) check(x, n);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
