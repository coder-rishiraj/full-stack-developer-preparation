import java.util.Random;

/**
 * Tests for every "class Solution" on the Reverse Bits page (run by `npm run problems:verify`).
 * The expected value is built bit by bit: bit i of n sets bit 31 - i. Every rung does at most a few
 * dozen steps per call, so none is limited. Each case also checks that reversing twice gives n
 * back, which is legal because the reverse of an allowed input is an allowed input again.
 */
class Tests {
    static int cases = 0;

    static int expected(int n) {
        // 0 <= n <= 2^31 - 2 and n is even
        if (n < 0 || n % 2 != 0) throw new IllegalStateException("bad n " + n);
        int want = 0;
        for (int i = 0; i < 32; i++) if ((n & (1 << i)) != 0) want |= 1 << (31 - i);
        if (want < 0 || want % 2 != 0) throw new IllegalStateException("the answer left the allowed range");
        return want;
    }

    static void check(int n) {
        int want = expected(n);
        Solution solution = new Solution();
        int got = solution.reverseBits(n);
        if (got != want) throw new AssertionError("n = " + n + ": expected " + want + " but got " + got);
        if (solution.reverseBits(got) != n) throw new AssertionError("n = " + n + ": reversing twice does not give n");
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
        refuse(1);
        refuse(-2);
        refuse(Integer.MAX_VALUE);
        refuse(Integer.MIN_VALUE);

        // Examples, dry runs, edge cases and traces on the page
        check(43_261_596, 964_176_192);
        check(2_147_483_644, 1_073_741_822);
        check(12, 805_306_368);
        check(0, 0);
        check(2, 1 << 30);
        check(1 << 30, 2);
        check(2_147_483_646, 2_147_483_646);

        for (int n = 0; n <= 20_000; n += 2) check(n);
        for (int k = 1; k <= 30; k++) check(1 << k, 1 << (31 - k));
        Random random = new Random(28);
        for (int t = 0; t < 50_000; t++) check((random.nextInt() >>> (1 + random.nextInt(31))) & ~1);
        System.out.println("PASS " + cases + " cases");
    }
}
