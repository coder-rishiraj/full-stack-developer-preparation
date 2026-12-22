import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Counting Bits page (run by `npm run problems:verify`).
 * The expected counts come from the length of the binary text without its zeros, a method that no
 * rung on the page uses. All rungs are fast enough for the largest n, 10^5, so none is limited.
 */
class Tests {
    static int cases = 0;

    static int[] expected(int n) {
        if (n < 0 || n > 100_000) throw new IllegalStateException("bad n " + n);
        int[] want = new int[n + 1];
        for (int i = 0; i <= n; i++) want[i] = Integer.toBinaryString(i).replace("0", "").length();
        return want;
    }

    static void check(int n) {
        int[] want = expected(n);
        int[] got = new Solution().countBits(n);
        if (!Arrays.equals(want, got)) {
            throw new AssertionError("n = " + n + ": expected " + (n <= 40 ? Arrays.toString(want) : "the bit counts")
                    + " but got " + (n <= 40 ? Arrays.toString(got) : "something else"));
        }
        cases++;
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
        refuse(-1);
        refuse(100_001);
        if (!Arrays.equals(expected(2), new int[] {0, 1, 1})) throw new IllegalStateException("bad reference");
        if (!Arrays.equals(expected(5), new int[] {0, 1, 1, 2, 1, 2})) throw new IllegalStateException("bad reference");

        // Every small n: examples, dry runs, 0, 1, powers of two and the numbers next to them
        for (int n = 0; n <= 300; n++) check(n);
        Random random = new Random(28);
        for (int t = 0; t < 40; t++) check(random.nextInt(100_001));
        check(65_535);
        check(65_536);
        check(99_999);
        check(100_000);
        System.out.println("PASS " + cases + " cases");
    }
}
