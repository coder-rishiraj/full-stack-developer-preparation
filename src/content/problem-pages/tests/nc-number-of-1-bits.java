import java.util.Random;

/**
 * Tests for every "class Solution" on the Number of 1 Bits page (run by `npm run problems:verify`).
 * The expected count comes from the binary text without its zeros, which no rung uses. Every rung
 * does at most a few dozen steps per call, so none is limited.
 */
class Tests {
    static int cases = 0;

    static int expected(int n) {
        if (n < 1) throw new IllegalStateException("bad n " + n);      // 1 <= n <= 2^31 - 1
        return Integer.toBinaryString(n).replace("0", "").length();
    }

    static void check(int n) {
        int want = expected(n);
        int got = new Solution().hammingWeight(n);
        if (got != want) throw new AssertionError("n = " + n + ": expected " + want + " but got " + got);
        cases++;
    }

    static void check(int n, int want) {
        if (expected(n) != want) throw new IllegalStateException("bad expected value for " + n);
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
        refuse(0);
        refuse(-1);
        refuse(Integer.MIN_VALUE);

        // Examples, dry runs, edge cases and traces on the page
        check(11, 3);
        check(128, 1);
        check(2_147_483_645, 30);
        check(1, 1);
        check(1 << 30, 1);
        check(Integer.MAX_VALUE, 31);

        for (int n = 1; n <= 70_000; n++) check(n);
        for (int k = 0; k <= 30; k++) {
            check(1 << k);
            check((1 << k) | 1);
            check(Integer.MAX_VALUE ^ (1 << k));
            if (k > 0) check((1 << k) - 1);
        }
        Random random = new Random(28);
        for (int t = 0; t < 100_000; t++) check(Math.max(1, random.nextInt() >>> (1 + random.nextInt(31))));
        System.out.println("PASS " + cases + " cases");
    }
}
