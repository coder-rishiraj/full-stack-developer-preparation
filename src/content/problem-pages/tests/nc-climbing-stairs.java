import java.lang.reflect.Method;
import java.math.BigInteger;

/**
 * Tests for every "class Solution" on the Climbing Stairs page (run by `npm run problems:verify`).
 * All 45 legal inputs are tested. Up to n = 18 the expected number is counted by going through every
 * sequence of moves. Above that it is a Fibonacci number, computed exactly with BigInteger.
 * Slow rung: the plain recursion (method "waysUp") only gets n up to 32. For n = 45 it would make
 * about 3.7 * 10^9 calls.
 */
class Tests {
    static final BigInteger[] WAYS = new BigInteger[46];
    static int cases = 0;
    static int limit = 45;

    /** Tries every sequence of 1-steps and 2-steps with 1 to n moves. */
    static int brute(int n) {
        int found = 0;
        for (int moves = 1; moves <= n; moves++) {
            for (int twos = 0; twos < 1 << moves; twos++) {
                if (moves + Integer.bitCount(twos) == n) found++;
            }
        }
        return found;
    }

    static void check(int n) {
        if (n < 1 || n > 45) throw new IllegalStateException("bad n: " + n);
        if (n > limit) return;
        int got = new Solution().climbStairs(n), want = WAYS[n].intValueExact();
        if (got != want) throw new AssertionError("n = " + n + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(int n, int want) {
        if (WAYS[n].intValueExact() != want) throw new IllegalStateException("bad expected value for " + n);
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
            if (m.getName().equals("waysUp")) limit = 32;
        }
        WAYS[0] = WAYS[1] = BigInteger.ONE;
        for (int n = 2; n <= 45; n++) WAYS[n] = WAYS[n - 1].add(WAYS[n - 2]);
        for (int n = 1; n <= 18; n++) {
            if (brute(n) != WAYS[n].intValueExact()) throw new IllegalStateException("bad reference");
        }
        refuse(0);
        refuse(-1);
        refuse(46);

        expect(1, 1);
        expect(2, 2);
        expect(3, 3);
        expect(4, 5);
        expect(5, 8);
        expect(10, 89);
        expect(44, 1134903170);
        expect(45, 1836311903);
        for (int n = 1; n <= 45; n++) check(n);
        for (int n = 45; n >= 1; n--) check(n);             // no state may survive between calls
        System.out.println("PASS " + cases + " cases");
    }
}
