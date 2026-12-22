import java.lang.reflect.Method;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Minimum Array End page (run by `npm run problems:verify`).
 * The independent reference works on strings: it writes x in binary and fills its zeros with the
 * digits of n - 1. That reference is itself checked against a search from the definition (build
 * the array greedily, test the AND) for all n and x up to 40.
 * The rung that tests every number (method "contains") needs "answer - x" steps, so it only gets
 * cases whose answer is below 5,000,000 (random ones: below 200,000).
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;
    static final Solution SOLUTION = new Solution();

    /** Fills the zeros of x, read from the right, with the binary digits of n - 1. */
    static long reference(int n, int x) {
        String digits = new StringBuilder(Integer.toBinaryString(n - 1)).reverse().toString();
        String places = new StringBuilder(Integer.toBinaryString(x)).reverse() + "0".repeat(digits.length());
        StringBuilder number = new StringBuilder();
        int used = 0;
        for (char c : places.toCharArray()) {
            boolean one = c == '1' || (used < digits.length() && digits.charAt(used++) == '1');
            number.append(one ? '1' : '0');
        }
        return Long.parseLong(number.reverse().toString(), 2);
    }

    /** From the definition: is there an array of n numbers up to "last" whose AND is x? */
    static boolean possible(int n, int x, long last) {
        int numbers = 0;
        long and = -1;
        for (long m = 1; m <= last; m++) {
            if ((m & x) == x) {                  // using every candidate can only make the AND smaller
                numbers++;
                and &= m;
            }
        }
        return numbers >= n && and == x;
    }

    static void check(int n, int x, long expected) {
        if (n < 1 || n > 100_000_000 || x < 1 || x > 100_000_000) {
            throw new IllegalStateException("bad test case: n = " + n + ", x = " + x);
        }
        if (reference(n, x) != expected) throw new IllegalStateException("bad expected value for " + n + ", " + x);
        if (slow && expected > 5_000_000 && expected != x) return;
        long got = SOLUTION.minEnd(n, x);
        if (got != expected) {
            throw new AssertionError("n = " + n + ", x = " + x + ": expected " + expected + " but got " + got);
        }
        cases++;
    }

    static void refuse(int n, int x, long expected) {
        try {
            check(n, x, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + ", " + x + ", " + expected);
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("contains")) slow = true;
        }
        refuse(0, 4, 4);
        refuse(3, 0, 2);
        refuse(100_000_001, 1, 200_000_001);
        refuse(3, 4, 7);

        // Examples, dry runs, edge cases, traces and the inputs of section 11
        check(3, 4, 6);
        check(2, 7, 15);
        check(6, 5, 23);
        check(1, 5, 5);
        check(1, 1, 1);
        check(4, 8, 11);
        check(1, 100_000_000, 100_000_000);
        check(100, 67_108_863, 6_710_886_399L);
        check(200, 67_108_863, 13_421_772_799L);
        check(100_000_000, 1, 199_999_999);
        check(100_000_000, 100_000_000, 409_632_367_103L);
        check(100_000_000, 67_108_863, 6_710_886_399_999_999L);

        // Small inputs against the definition: "answer" is possible, "answer - 1" is not
        for (int n = 1; n <= 40; n++) {
            for (int x = 1; x <= 40; x++) {
                long answer = reference(n, x);
                if (!possible(n, x, answer) || possible(n, x, answer - 1)) {
                    throw new IllegalStateException("the reference is wrong for " + n + ", " + x);
                }
                check(n, x, answer);
            }
        }
        Random random = new Random(3133);
        for (int t = 0; t < 3_000; t++) {
            int n = 1 + random.nextInt(1 << (1 + random.nextInt(slow ? 8 : 16)));
            int x = 1 + random.nextInt(slow ? 1 << (1 + random.nextInt(10)) : 100_000_000);
            long answer = reference(n, x);
            if (!slow || answer < 200_000) check(n, x, answer);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
