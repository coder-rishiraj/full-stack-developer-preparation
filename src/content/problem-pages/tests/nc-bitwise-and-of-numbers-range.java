import java.util.Random;

/**
 * Tests for every "class Solution" on the Bitwise AND of Numbers Range page (run by
 * `npm run problems:verify`). The reference looks at every bit on its own: bit b survives if the
 * numbers left and right lie in the same block of 2^b numbers and that block has the bit set. The
 * reference is checked against a plain loop for all ranges up to 200.
 * The rung that loops over the range gets one full worst case, 2^30 to 2^31 - 1, about a billion
 * steps. All other cases are chosen so that this loop needs at most 200,000 steps, except for a
 * few long ranges with the result 0, where it stops early.
 */
class Tests {
    static int cases = 0;

    static int reference(int left, int right) {
        int result = 0;
        for (int bit = 0; bit < 31; bit++) {
            long size = 1L << bit;
            long block = left / size;
            if (block == right / size && block % 2 == 1) result += (int) size;
        }
        return result;
    }

    static int byLoop(int left, int right) {
        int result = left;
        for (int i = left; i <= right; i++) result &= i;
        return result;
    }

    static void check(int left, int right, int expected) {
        if (left < 0 || right < left) throw new IllegalStateException("bad test case: " + left + ", " + right);
        if (reference(left, right) != expected) {
            throw new IllegalStateException("bad expected value for " + left + ", " + right);
        }
        int got = new Solution().rangeBitwiseAnd(left, right);
        if (got != expected) {
            throw new AssertionError(left + " to " + right + ": expected " + expected + " but got " + got);
        }
        cases++;
    }

    static void refuse(int left, int right, int expected) {
        try {
            check(left, right, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + left + ", " + right);
    }

    public static void main(String[] args) {
        refuse(7, 5, 4);
        refuse(-1, 5, 0);
        refuse(5, 7, 5);

        // Examples, dry runs, edge cases, traces and the inputs of section 11
        int max = Integer.MAX_VALUE;
        check(5, 7, 4);
        check(0, 0, 0);
        check(1, max, 0);
        check(26, 30, 24);
        check(12, 12, 12);
        check(0, 5, 0);
        check(7, 8, 0);
        check(9, 14, 8);
        check(max, max, max);
        check(max - 1, max, max - 1);
        check(max - 2, max, max - 3);
        check(0, max, 0);
        check(1 << 30, 1 << 30, 1 << 30);
        check((1 << 30) - 1, 1 << 30, 0);
        check(1 << 30, max, 1 << 30);

        for (int left = 0; left <= 200; left++) {
            for (int right = left; right <= 200; right++) {
                if (byLoop(left, right) != reference(left, right)) {
                    throw new IllegalStateException("the reference is wrong for " + left + ", " + right);
                }
                check(left, right, reference(left, right));
            }
        }
        Random random = new Random(201);
        for (int t = 0; t < 5_000; t++) {
            int left = random.nextInt() >>> (1 + random.nextInt(31));
            int length = random.nextInt(1 << random.nextInt(17));
            int right = (int) Math.min(max, (long) left + length);
            check(left, right, reference(left, right));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
