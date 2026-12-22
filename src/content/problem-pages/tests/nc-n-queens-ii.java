/**
 * Tests for every "class Solution" on the N-Queens II page (run by `npm run problems:verify`).
 * The limits allow only nine inputs, so every one is tested. The expected number comes from a
 * separate brute force (all orders of the columns, made by swapping, checked at the end) and is
 * compared with the known sequence too. The slowest approach checks 9! = 362,880 boards.
 */
class Tests {
    static int cases = 0;
    static final int[] KNOWN = {0, 1, 0, 0, 2, 10, 4, 40, 92, 352};

    static int orders(int[] p, int fixed) {
        if (fixed == p.length) {
            for (int i = 0; i < p.length; i++) {
                for (int j = i + 1; j < p.length; j++) {
                    if (p[i] + i == p[j] + j || p[i] - i == p[j] - j) return 0;
                }
            }
            return 1;
        }
        int total = 0;
        for (int i = fixed; i < p.length; i++) {
            int t = p[fixed];
            p[fixed] = p[i];
            p[i] = t;
            total += orders(p, fixed + 1);
            p[i] = p[fixed];
            p[fixed] = t;
        }
        return total;
    }

    static int expected(int n) {
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = i;
        int count = orders(p, 0);
        if (count != KNOWN[n]) throw new AssertionError("brute force for n = " + n + ": " + count);
        return count;
    }

    static void check(Solution solution, int n) {
        if (n < 1 || n > 9) throw new IllegalStateException("bad test case: n = " + n);
        int got = solution.totalNQueens(n);
        if (got != expected(n)) throw new AssertionError("n = " + n + ": expected " + KNOWN[n] + " but got " + got);
        cases++;
    }

    public static void main(String[] args) {
        for (int bad : new int[] {0, 10, -1}) {
            boolean refused = false;
            try {
                check(new Solution(), bad);
            } catch (IllegalStateException e) {
                refused = true;
            }
            if (!refused) throw new AssertionError("n = " + bad + " was not refused");
        }
        // Every legal input: the examples 4 and 1, the edge cases 1, 2, 3, 9, the dry runs 4 and 5
        for (int n = 1; n <= 9; n++) check(new Solution(), n);
        // The same object used several times: nothing may be left over from an earlier call
        Solution again = new Solution();
        for (int n : new int[] {9, 4, 1, 8, 2, 5, 5, 3, 7, 6, 4}) check(again, n);
        System.out.println("PASS " + cases + " cases");
    }
}
