import java.lang.reflect.Method;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Sum of Two Integers page (run by `npm run problems:verify`).
 * The expected value is Java's own a + b. Approaches 2 and 3 get all 4,004,001 pairs that the
 * statement allows. The counting rung (method "increment") needs |b| rounds, so it gets the named
 * cases, all pairs from -40 to 40, the corners and 2,000 random pairs.
 * The page also says that approaches 2 and 3 agree with + for every int, overflow included. That is
 * outside the constraints, so "beyond" checks it separately and skips the counting rung.
 */
class Tests {
    static int cases = 0;
    static final Solution SOLUTION = new Solution();

    static void check(int a, int b) {
        if (a < -1000 || a > 1000 || b < -1000 || b > 1000) {
            throw new IllegalStateException("bad test case: a = " + a + ", b = " + b);
        }
        compare(a, b);
    }

    static void check(int a, int b, int expected) {
        if (a + b != expected) throw new IllegalStateException("bad expected value for " + a + ", " + b);
        check(a, b);
    }

    static void compare(int a, int b) {
        int got = SOLUTION.getSum(a, b);
        if (got != a + b) throw new AssertionError(a + " and " + b + ": expected " + (a + b) + " but got " + got);
        cases++;
    }

    static void refuse(int a, int b) {
        try {
            check(a, b);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + a + ", " + b);
    }

    public static void main(String[] args) {
        boolean slow = false;
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("increment")) slow = true;
        }
        refuse(1001, 0);
        refuse(0, -1001);

        // Examples, dry runs, edge cases, traces and the inputs of section 11
        check(1, 2, 3);
        check(2, 3, 5);
        check(5, -3, 2);
        check(-3, 5, 2);
        check(3, -2, 1);
        check(13, 11, 24);
        check(7, 0, 7);
        check(0, 7, 7);
        check(0, 0, 0);
        check(-5, 5, 0);
        check(5, -5, 0);
        check(-1, 1, 0);
        check(1, -2, -1);
        check(-2, -3, -5);
        check(2, -3, -1);
        check(3, 1, 4);
        check(1000, 1000, 2000);
        check(-1000, -1000, -2000);
        check(1000, -1000, 0);
        check(-1000, 1000, 0);

        int limit = slow ? 40 : 1000;
        for (int a = -limit; a <= limit; a++) {
            for (int b = -limit; b <= limit; b++) check(a, b);
        }
        Random random = new Random(371);
        if (slow) {
            for (int t = 0; t < 2_000; t++) check(random.nextInt(2001) - 1000, random.nextInt(2001) - 1000);
        } else {
            int[] corners = {0, 1, -1, Integer.MAX_VALUE, Integer.MIN_VALUE};
            for (int a : corners) for (int b : corners) compare(a, b);
            for (int t = 0; t < 200_000; t++) compare(random.nextInt(), random.nextInt());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
