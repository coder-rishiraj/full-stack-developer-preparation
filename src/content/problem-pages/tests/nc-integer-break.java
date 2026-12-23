import java.lang.reflect.Method;

/**
 * Tests for every "class Solution" on the Integer Break page (run by `npm run problems:verify`).
 * There are only 57 legal inputs, so all of them are tested. The reference goes through every way to write
 * n as a sum with parts in falling order (715,220 ways for n = 58) and takes the largest product.
 * Slow rung: the plain recursion (method "split") makes 2^(n - 1) calls and only gets n up to 22.
 */
class Tests {
    static int cases = 0;
    static int limit = 58;

    /** Largest product over all ways to write rest with parts up to max; the parts so far have this product. */
    static long enumerate(int rest, int max, long product) {
        if (rest == 0) return product;
        long best = 0;
        for (int part = Math.min(rest, max); part >= 1; part--) {
            best = Math.max(best, enumerate(rest - part, part, product * part));
        }
        return best;
    }

    static void check(int n) {
        if (n < 2 || n > 58) throw new IllegalStateException("bad n: " + n);
        if (n > limit) return;
        long want = enumerate(n, n - 1, 1);                 // parts below n: at least two of them
        int got = new Solution().integerBreak(n);
        if (got != want) throw new AssertionError("n = " + n + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(int n, long expected) {
        if (enumerate(n, n - 1, 1) != expected) throw new IllegalStateException("bad expected value for " + n);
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
            if (m.getName().equals("split")) limit = 22;
        }
        refuse(1);
        refuse(0);
        refuse(59);

        // Examples, dry runs, edge cases and traces on the page
        expect(10, 36);
        expect(2, 1);
        expect(3, 2);
        expect(4, 4);
        expect(5, 6);
        expect(6, 9);
        expect(7, 12);
        expect(8, 18);
        expect(9, 27);
        expect(57, 1_162_261_467);
        expect(58, 1_549_681_956);
        for (int n = 2; n <= 58; n++) check(n);
        System.out.println("PASS " + cases + " cases");
    }
}
