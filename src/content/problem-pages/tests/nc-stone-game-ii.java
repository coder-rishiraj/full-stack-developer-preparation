import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Stone Game II page (run by `npm run problems:verify`).
 * Rows of up to 12 piles are compared with a brute force that plays every game and keeps both scores.
 * Longer rows are compared with a table of score DIFFERENCES that uses every M from 1 to n, so it does not
 * depend on the limit for M that the page proves.
 * Slow rung: following every game (method "alice") only gets rows of up to 16 piles.
 */
class Tests {
    static int cases = 0;
    static int limit = 100;

    /** Plays all games. Returns {stones of the player to move, stones of the other one}. */
    static int[] play(int[] piles, int i, int m) {
        int[] best = {0, 0};
        int taken = 0;
        for (int x = 1; x <= 2 * m && i + x <= piles.length; x++) {
            taken += piles[i + x - 1];
            int[] after = play(piles, i + x, Math.max(m, x));
            if (taken + after[1] > best[0]) best = new int[] {taken + after[1], after[0]};
        }
        return best;
    }

    static int reference(int[] piles) {
        int n = piles.length, total = 0;
        int[][] lead = new int[n + 1][n + 1];
        for (int i = n - 1; i >= 0; i--) {
            total += piles[i];
            for (int m = 1; m <= n; m++) {
                int best = Integer.MIN_VALUE, taken = 0;
                for (int x = 1; x <= 2 * m && i + x <= n; x++) {
                    taken += piles[i + x - 1];
                    best = Math.max(best, taken - lead[i + x][Math.max(m, x)]);
                }
                lead[i][m] = best;
            }
        }
        return (total + lead[0][1]) / 2;
    }

    static void check(int... piles) {
        int n = piles.length;
        if (n < 1 || n > 100) throw new IllegalStateException("bad number of piles: " + n);
        for (int p : piles) if (p < 1 || p > 10000) throw new IllegalStateException("bad pile: " + p);
        if (n > limit) return;
        int want = reference(piles);
        if (n <= 12 && play(piles, 0, 1)[0] != want) throw new IllegalStateException("the references differ");
        int[] given = piles.clone();
        int got = new Solution().stoneGameII(given);
        if (got != want) throw new AssertionError(Arrays.toString(piles) + ": expected " + want + " but got " + got);
        if (!Arrays.equals(piles, given)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void expect(int want, int... piles) {
        if (reference(piles) != want) throw new IllegalStateException("bad expected value: " + Arrays.toString(piles));
        check(piles);
    }

    static void refuse(int... piles) {
        try {
            check(piles);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(piles));
    }

    static int[] random(Random random, int n, int max) {
        int[] piles = new int[n];
        for (int i = 0; i < n; i++) piles[i] = 1 + random.nextInt(max);
        return piles;
    }

    static int[] same(int n, int value) {
        int[] piles = new int[n];
        Arrays.fill(piles, value);
        return piles;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("alice")) limit = 16;
        refuse();
        refuse(0);
        refuse(3, 10001);
        refuse(same(101, 1));

        // Examples, dry runs, edge cases and rows named on the page
        expect(10, 2, 7, 9, 4, 4);
        expect(104, 1, 2, 3, 4, 5, 100);
        expect(1, 1);
        expect(11, 3, 8);
        expect(6, 5, 1, 9);
        expect(5, 1, 2, 2, 2, 2, 1, 1);
        expect(10, 1, 3, 2, 1, 3, 1, 3, 3);
        expect(2, 1, 1, 1);
        expect(10000, 10000);

        Random random = new Random(1140);
        for (int t = 0; t < 600; t++) check(random(random, 1 + random.nextInt(12), t % 2 == 0 ? 4 : 60));
        for (int t = 0; t < 30; t++) check(random(random, 13 + random.nextInt(4), 100));
        for (int t = 0; t < 60; t++) check(random(random, 17 + random.nextInt(84), t % 2 == 0 ? 5 : 10000));
        // The largest rows
        expect(500000, same(100, 10000));
        expect(50, same(100, 1));
        check(same(99, 10000));
        for (int t = 0; t < 5; t++) check(random(random, 100, 10000));
        int[] rising = new int[100], falling = new int[100], end = same(100, 1);
        for (int i = 0; i < 100; i++) {
            rising[i] = 100 * (i + 1);
            falling[i] = 100 * (100 - i);
        }
        end[99] = 10000;
        check(rising);
        check(falling);
        check(end);
        System.out.println("PASS " + cases + " cases");
    }
}
