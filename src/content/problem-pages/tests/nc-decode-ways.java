import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Decode Ways page (run by `npm run problems:verify`).
 * Short strings are compared with a brute force that tries every set of cuts. Long strings are compared
 * with an exact BigInteger reference that works from the back.
 * Slow rung: the plain recursion (method "waysFrom") only gets strings whose number of calls, computed
 * beforehand, is at most 200,000.
 */
class Tests {
    static final BigInteger MAX = BigInteger.valueOf(Integer.MAX_VALUE);
    static int cases = 0;
    static boolean slow = false;

    /** Bit i of the mask means: cut after digit i. Each piece must be one of the texts "1" to "26". */
    static int brute(String s) {
        int found = 0, n = s.length();
        for (int mask = 0; mask < 1 << (n - 1); mask++) {
            boolean ok = true;
            int from = 0;
            for (int i = 0; i < n && ok; i++) {
                if (i == n - 1 || (mask >> i & 1) == 1) {
                    ok = isCode(s.substring(from, i + 1));
                    from = i + 1;
                }
            }
            if (ok) found++;
        }
        return found;
    }

    static boolean isCode(String piece) {
        for (int code = 1; code <= 26; code++) if (piece.equals("" + code)) return true;
        return false;
    }

    /** Exact counts from the back, without a limit on the size. */
    static BigInteger exact(String s) {
        int n = s.length();
        BigInteger[] rest = new BigInteger[n + 1];
        rest[n] = BigInteger.ONE;
        for (int i = n - 1; i >= 0; i--) {
            rest[i] = BigInteger.ZERO;
            for (int len = 1; len <= 2 && i + len <= n; len++) {
                if (isCode(s.substring(i, i + len))) rest[i] = rest[i].add(rest[i + len]);
            }
        }
        return rest[0];
    }

    /** The number of calls the plain recursion makes. */
    static double calls(String s) {
        int n = s.length();
        double[] c = new double[n + 2];
        c[n] = 1;
        for (int i = n - 1; i >= 0; i--) {
            c[i] = 1;
            if (s.charAt(i) == '0') continue;
            c[i] += c[i + 1];
            if (i + 1 < n && isCode(s.substring(i, i + 2))) c[i] += c[i + 2];
        }
        return c[0];
    }

    static void check(String s) {
        if (s.length() < 1 || s.length() > 100) throw new IllegalStateException("bad length");
        for (char c : s.toCharArray()) if (c < '0' || c > '9') throw new IllegalStateException("not a digit: " + c);
        BigInteger want = exact(s);
        if (want.compareTo(MAX) > 0) throw new IllegalStateException("the answer does not fit in an int");
        if (slow && calls(s) > 200_000) return;
        int got = new Solution().numDecodings(s);
        if (got != want.intValueExact()) throw new AssertionError(s + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(String s, int want) {
        if (!exact(s).equals(BigInteger.valueOf(want))) throw new IllegalStateException("bad expected value for " + s);
        check(s);
    }

    static void refuse(Runnable test) {
        try {
            test.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("waysFrom")) slow = true;
        }
        refuse(() -> check(""));
        refuse(() -> check("1a"));
        refuse(() -> check("1".repeat(101)));
        refuse(() -> check("1".repeat(46)));                // 2,971,215,073 ways: more than an int
        refuse(() -> expect("10", 2));

        // The reference itself, against all sets of cuts, for every string with up to 6 digits
        for (int n = 1, size = 10; n <= 6; n++, size *= 10) {
            for (int v = 0; v < size; v++) {
                String s = ("" + (size + v)).substring(1);
                if (n <= 5 || v % 7 == 0) {
                    if (exact(s).intValueExact() != brute(s)) throw new IllegalStateException("bad reference for " + s);
                }
                check(s);
            }
        }
        // Examples, dry run, edge cases
        expect("12", 2);
        expect("226", 3);
        expect("11106", 2);
        expect("1", 1);
        expect("0", 0);
        expect("10", 1);
        expect("20", 1);
        expect("26", 2);
        expect("27", 1);
        expect("30", 0);
        expect("100", 0);
        expect("06", 0);
        expect("2101", 1);
        expect("1111", 5);
        expect("1".repeat(10), 89);
        expect("1".repeat(20), 10946);
        expect("1".repeat(28) + "00", 0);

        // Limits: the largest count for ones that fits, and strings with 100 digits
        expect("1".repeat(45), 1836311903);
        expect("1".repeat(98) + "00", 0);                   // counts on the way overflow
        expect("2".repeat(97) + "300", 0);
        expect("10".repeat(50), 1);
        expect("9".repeat(100), 1);
        expect("0".repeat(100), 0);
        expect("0" + "1".repeat(99), 0);
        expect("1".repeat(45) + "0".repeat(1) + "9".repeat(54), 1134903170);

        Random random = new Random(37);
        for (int t = 0; t < 4000; t++) {
            int n = 1 + random.nextInt(100), zeros = random.nextInt(4), top = 3 + random.nextInt(8);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) {
                int d = random.nextInt(top);
                if (d == 0 && random.nextInt(4) >= zeros) d = 9;
                if (d == 0 && i > 0 && random.nextInt(8) > 0) sb.setCharAt(i - 1, random.nextBoolean() ? '1' : '2');
                sb.append(d);
            }
            if (exact(sb.toString()).compareTo(MAX) <= 0) check(sb.toString());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
