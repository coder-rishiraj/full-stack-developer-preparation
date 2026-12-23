import java.lang.reflect.Method;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Perfect Squares page (run by `npm run problems:verify`).
 * The reference marks all sums of exactly one, two, three, ... squares, set by set, until every number up
 * to 10^4 is marked. It uses no theorem.
 * Slow rung: the plain recursion (method "fewest") only gets n up to 30, where it makes 55,778 calls.
 * The version with the theorems (method "isSquare") is fast, so it is tested for every n up to 10^4.
 */
class Tests {
    static final int MAX = 10_000;
    static int[] fewestSquares = new int[MAX + 1];
    static int cases = 0;
    static int limit = MAX;

    static void buildReference() {
        boolean[] sums = new boolean[MAX + 1];
        sums[0] = true;
        int open = MAX;
        for (int squares = 1; open > 0; squares++) {
            boolean[] next = new boolean[MAX + 1];
            for (int x = 0; x <= MAX; x++) {
                if (!sums[x]) continue;
                for (int k = 1; x + k * k <= MAX; k++) next[x + k * k] = true;
            }
            for (int x = 1; x <= MAX; x++) {
                if (next[x] && fewestSquares[x] == 0) {
                    fewestSquares[x] = squares;
                    open--;
                }
            }
            sums = next;
        }
    }

    static void check(int n) {
        if (n < 1 || n > MAX) throw new IllegalStateException("bad n: " + n);
        if (n > limit) return;
        int want = fewestSquares[n], got = new Solution().numSquares(n);
        if (got != want) throw new AssertionError("n = " + n + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(int n, int expected) {
        if (fewestSquares[n] != expected) throw new IllegalStateException("bad expected value for " + n);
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
        boolean everyNumber = false;
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("fewest")) limit = 30;
            if (m.getName().equals("isSquare")) everyNumber = true;
        }
        buildReference();
        refuse(0);
        refuse(-4);
        refuse(10_001);

        // Examples, dry runs, edge cases and traces on the page
        expect(12, 3);
        expect(13, 2);
        expect(1, 1);
        expect(6, 3);
        expect(7, 4);
        expect(16, 1);
        expect(28, 4);
        expect(48, 3);
        expect(9_984, fewestSquares[9_984]);
        expect(9_992, 2);
        expect(9_999, 4);
        expect(10_000, 1);

        int all = everyNumber ? MAX : 600;
        for (int n = 1; n <= all; n++) check(n);
        Random random = new Random(279);
        for (int t = 0; t < 200; t++) check(1 + random.nextInt(MAX));
        System.out.println("PASS " + cases + " cases");
    }
}
