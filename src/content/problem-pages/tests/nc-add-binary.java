import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Add Binary page (run by `npm run problems:verify`).
 * Short inputs are checked with int arithmetic, long ones with BigInteger. The rung that converts
 * to long (method "toLong") cannot read more than 63 digits: it gets strings up to that length, and
 * the tests also assert that it fails with a NumberFormatException on 64 digits, as the page says.
 */
class Tests {
    static int cases = 0;
    static int limit = 10_000;

    static void valid(String s) {
        if (s.isEmpty() || s.length() > 10_000 || !s.matches("[01]+")) throw new IllegalStateException("bad input");
        if (s.length() > 1 && s.charAt(0) == '0') throw new IllegalStateException("leading zero");
    }

    static void check(String a, String b) {
        valid(a);
        valid(b);
        String want = a.length() <= 30 && b.length() <= 30
                ? Integer.toBinaryString(Integer.parseInt(a, 2) + Integer.parseInt(b, 2))
                : new BigInteger(a, 2).add(new BigInteger(b, 2)).toString(2);
        if (Math.max(a.length(), b.length()) > limit) {
            try {
                new Solution().addBinary(a, b);
            } catch (NumberFormatException e) {
                cases++;
                return;
            }
            throw new AssertionError("the page says that this rung cannot read more than " + limit + " digits");
        }
        String got = new Solution().addBinary(a, b);
        if (!got.equals(want)) {
            throw new AssertionError(a.length() + b.length() <= 80
                    ? a + " + " + b + ": expected " + want + " but got " + got
                    : "lengths " + a.length() + " and " + b.length() + ": wrong sum");
        }
        cases++;
    }

    static void check(String a, String b, String want) {
        if (!new BigInteger(a, 2).add(new BigInteger(b, 2)).toString(2).equals(want)) throw new IllegalStateException("bad expected value");
        check(a, b);
    }

    static void refuse(String a, String b) {
        try {
            check(a, b);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + a + ", " + b);
    }

    static String random(Random random, int length) {
        if (length == 1) return random.nextBoolean() ? "1" : "0";
        StringBuilder sb = new StringBuilder("1");
        int ones = 1 + random.nextInt(9);                      // some inputs are mostly ones: long carries
        while (sb.length() < length) sb.append(random.nextInt(10) < ones ? '1' : '0');
        return sb.toString();
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("toLong")) limit = 63;
        refuse("", "1");
        refuse("01", "1");
        refuse("1", "00");
        refuse("12", "1");

        // Examples, dry runs, edge cases and traces on the page
        check("11", "1", "100");
        check("1010", "1011", "10101");
        check("0", "0", "0");
        check("1", "0", "1");
        check("0", "1", "1");
        check("1", "1", "10");
        check("1111", "1", "10000");
        check("1", "111", "1000");
        check("100", "10", "110");
        check("110", "1", "111");

        for (int a = 0; a < 130; a++) for (int b = 0; b < 130; b++) check(Integer.toBinaryString(a), Integer.toBinaryString(b));
        Random random = new Random(28);
        for (int t = 0; t < 3_000; t++) check(random(random, 1 + random.nextInt(63)), random(random, 1 + random.nextInt(63)));
        for (int t = 0; t < 200; t++) check(random(random, 64 + random.nextInt(500)), random(random, 1 + random.nextInt(600)));

        for (int length : new int[] {31, 32, 62, 63, 64, 10_000}) {
            String ones = "1".repeat(length);
            check(ones, ones);
            check(ones, "1");
            check("0", ones);
            check("1" + "0".repeat(length - 1), "1" + "0".repeat(length - 1));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
