import java.lang.reflect.Method;
import java.math.BigInteger;

/**
 * Tests for every "class Solution" on the N-th Tribonacci Number page (run by `npm run problems:verify`).
 * There are only 38 legal inputs, so all of them are tested, against exact BigInteger values. These values
 * are checked themselves by counting: T(n + 1) is the number of ways to write n as an ordered sum of
 * 1, 2 and 3 (counted here one by one for small n).
 * Slow rung: the plain recursion (method "ask") only gets n up to 28. For n = 37 it would make about
 * 4 * 10^9 calls.
 */
class Tests {
    static final BigInteger[] T = new BigInteger[38];
    static int cases = 0;
    static int limit = 37;

    /** Counts ordered sums by looking at every way to cut a row of n units, with no piece longer than 3. */
    static int orderedSums(int n) {
        int found = 0;
        for (int cuts = 0; cuts < 1 << (n - 1); cuts++) {
            int piece = 1, longest = 1;
            for (int i = 0; i < n - 1; i++) {
                piece = (cuts >> i & 1) == 1 ? 1 : piece + 1;
                longest = Math.max(longest, piece);
            }
            if (longest <= 3) found++;
        }
        return found;
    }

    static void check(int n) {
        if (n < 0 || n > 37) throw new IllegalStateException("bad n: " + n);
        if (n > limit) return;
        int got = new Solution().tribonacci(n), want = T[n].intValueExact();
        if (got != want) throw new AssertionError("n = " + n + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(int n, int want) {
        if (T[n].intValueExact() != want) throw new IllegalStateException("bad expected value for " + n);
        check(n);
    }

    static void refuse(int n) {
        try {
            check(n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n);
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("ask")) limit = 28;
        }
        T[0] = BigInteger.ZERO;
        T[1] = T[2] = BigInteger.ONE;
        for (int i = 3; i <= 37; i++) T[i] = T[i - 1].add(T[i - 2]).add(T[i - 3]);
        for (int n = 1; n <= 16; n++) {
            if (orderedSums(n) != T[n + 1].intValueExact()) throw new IllegalStateException("bad reference");
        }
        refuse(-1);
        refuse(38);

        expect(0, 0);
        expect(1, 1);
        expect(2, 1);
        expect(3, 2);
        expect(4, 4);
        expect(5, 7);
        expect(25, 1389537);
        expect(37, 2082876103);
        for (int n = 0; n <= 37; n++) check(n);
        for (int n = 37; n >= 0; n--) check(n);             // no state may survive between calls
        System.out.println("PASS " + cases + " cases");
    }
}
