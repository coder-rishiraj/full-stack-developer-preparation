import java.lang.reflect.Method;
import java.math.BigInteger;

/**
 * Tests for every "class Solution" on the Unique Paths page (run by `npm run problems:verify`).
 * All 1,773 legal pairs (m, n) are tested: both sides up to 100, answer at most 2 * 10^9. The expected
 * numbers come from an exact table with BigInteger, which is checked against real paths for small grids.
 * Slow rung: the plain recursion (method "count") only gets pairs with at most 20,000 paths, because it
 * makes 2W - 1 calls for W paths.
 */
class Tests {
    static final BigInteger[][] WAYS = new BigInteger[101][101];
    static final BigInteger MOST = BigInteger.valueOf(2_000_000_000L);
    static int cases = 0;
    static int limit = Integer.MAX_VALUE;

    /** Tries every word of down and right moves. */
    static int brute(int m, int n) {
        int moves = m + n - 2, found = 0;
        for (int word = 0; word < 1 << moves; word++) {
            int r = 0, c = 0;
            for (int i = 0; i < moves; i++) {
                if ((word >> i & 1) == 1) r++;
                else c++;
            }
            if (r == m - 1 && c == n - 1) found++;
        }
        return found;
    }

    static void check(int m, int n) {
        if (m < 1 || m > 100 || n < 1 || n > 100) throw new IllegalStateException("bad size " + m + " x " + n);
        if (WAYS[m][n].compareTo(MOST) > 0) throw new IllegalStateException("answer too large: " + m + " x " + n);
        int want = WAYS[m][n].intValueExact();
        if (want > limit) return;
        int got = new Solution().uniquePaths(m, n);
        if (got != want) throw new AssertionError(m + " x " + n + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(int m, int n, int want) {
        if (WAYS[m][n].intValueExact() != want) throw new IllegalStateException("bad expected value");
        check(m, n);
    }

    static void refuse(int m, int n) {
        try {
            check(m, n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + m + " x " + n);
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("count")) limit = 20_000;
        }
        for (int m = 1; m <= 100; m++) {
            for (int n = 1; n <= 100; n++) {
                WAYS[m][n] = m == 1 || n == 1 ? BigInteger.ONE : WAYS[m - 1][n].add(WAYS[m][n - 1]);
            }
        }
        for (int m = 1; m <= 7; m++) {
            for (int n = 1; n <= 7; n++) {
                if (brute(m, n) != WAYS[m][n].intValueExact()) throw new IllegalStateException("bad reference");
            }
        }
        refuse(0, 5);
        refuse(5, 0);
        refuse(101, 1);
        refuse(18, 18);
        refuse(100, 100);

        expect(3, 7, 28);
        expect(7, 3, 28);
        expect(3, 2, 3);
        expect(3, 3, 6);
        expect(3, 4, 10);
        expect(1, 1, 1);
        expect(1, 100, 1);
        expect(100, 1, 1);
        expect(100, 2, 100);
        expect(2, 100, 100);
        expect(16, 16, 155117520);
        expect(17, 17, 601080390);
        expect(8, 69, 1984829850);
        expect(69, 8, 1984829850);
        int legal = 0;
        for (int m = 1; m <= 100; m++) {
            for (int n = 1; n <= 100; n++) {
                if (WAYS[m][n].compareTo(MOST) > 0) continue;
                legal++;
                check(m, n);
            }
        }
        if (legal != 1773) throw new IllegalStateException("legal pairs: " + legal);
        System.out.println("PASS " + cases + " cases");
    }
}
