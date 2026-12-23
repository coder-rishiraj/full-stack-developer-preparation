import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Stone Game page (run by `npm run problems:verify`).
 * All legal rows have the answer true, so legal rows alone cannot show a mistake in a table. A solution with a
 * method "lead" is a general one and is also tested on rows that break the two promises (an odd number of piles
 * or an even total), where it must say whether the first player gets more stones. A solution without "lead"
 * uses the promises and only gets legal rows.
 * The expected values come from a brute force that really plays (up to 9 piles) and from a table that stores
 * the stones of the player to move, not a difference.
 * Slow rung: "lead" with 3 parameters is the plain recursion and only gets rows of up to 16 piles.
 */
class Tests {
    static int cases = 0;
    static int limit = 500;
    static boolean general = false;

    /** Plays all games. Returns {stones of the player to move, stones of the other one}. */
    static int[] play(List<Integer> row) {
        if (row.isEmpty()) return new int[] {0, 0};
        int[] best = null;
        for (int end = 0; end < 2; end++) {
            List<Integer> rest = new ArrayList<>(row);
            int taken = rest.remove(end == 0 ? 0 : rest.size() - 1);
            int[] after = play(rest);
            if (best == null || taken + after[1] > best[0]) best = new int[] {taken + after[1], after[0]};
        }
        return best;
    }

    /** Lead of the first player, from a table of scores filled by length. */
    static int reference(int[] piles) {
        int n = piles.length;
        int[] total = new int[n + 1];
        for (int i = 0; i < n; i++) total[i + 1] = total[i] + piles[i];
        int[][] score = new int[n + 1][n + 1];              // score[length][l]
        for (int length = 1; length <= n; length++) {
            for (int l = 0; l + length <= n; l++) {
                int piece = total[l + length] - total[l];
                score[length][l] = piece - Math.min(score[length - 1][l], score[length - 1][l + 1]);
            }
        }
        return 2 * score[n][0] - total[n];
    }

    static void legal(int[] piles) {
        int n = piles.length, sum = 0;
        if (n < 2 || n > 500 || n % 2 != 0) throw new IllegalStateException("bad number of piles: " + n);
        for (int p : piles) {
            if (p < 1 || p > 500) throw new IllegalStateException("bad pile: " + p);
            sum += p;
        }
        if (sum % 2 == 0) throw new IllegalStateException("the total is even");
    }

    static void compare(int[] piles) {
        if (piles.length > limit) return;
        int lead = reference(piles);
        if (piles.length <= 9) {
            List<Integer> row = new ArrayList<>();
            for (int p : piles) row.add(p);
            int[] scores = play(row);
            if (scores[0] - scores[1] != lead) throw new IllegalStateException("the references differ");
        }
        int[] given = piles.clone();
        boolean got = new Solution().stoneGame(given);
        if (got != lead > 0) {
            String shown = piles.length <= 20 ? Arrays.toString(piles) : piles.length + " piles";
            throw new AssertionError(shown + ": the lead is " + lead + " but the answer was " + got);
        }
        if (!Arrays.equals(piles, given)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void check(int... piles) {
        legal(piles);
        if (reference(piles) <= 0) throw new IllegalStateException("a legal row that Alice does not win?");
        compare(piles);
    }

    /** A row outside the promises, only for general solutions. */
    static void outside(int lead, int... piles) {
        if (reference(piles) != lead) throw new IllegalStateException("bad expected lead: " + Arrays.toString(piles));
        if (general) compare(piles);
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

    static int[] makeOdd(int[] piles) {
        int sum = 0;
        for (int p : piles) sum += p;
        if (sum % 2 == 0) piles[0] += piles[0] < 500 ? 1 : -1;
        return piles;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (!m.getName().equals("lead")) continue;
            general = true;
            if (m.getParameterCount() == 3) limit = 16;
        }
        refuse(1, 8, 2);
        refuse(2, 2);
        refuse(5);
        refuse(0, 1);
        refuse(501, 2);
        refuse(makeOdd(random(new Random(1), 501, 500)));

        // Examples, dry runs, edge cases and rows named on the page
        check(5, 3, 4, 5);
        check(3, 7, 2, 3);
        check(1, 2);
        check(2, 1);
        check(1, 1, 1, 2);
        check(2, 3, 1, 1);
        check(4, 2, 1, 2);
        outside(-5, 1, 8, 2);
        outside(0, 2, 2);
        outside(0, 1, 1, 1, 1);
        outside(7, 7);
        outside(4, 3, 4, 5);

        Random random = new Random(877);
        for (int t = 0; t < 500; t++) check(makeOdd(random(random, 2 * (1 + random.nextInt(4)), 1 + random.nextInt(12))));
        for (int t = 0; t < 40; t++) check(makeOdd(random(random, 2 * (1 + random.nextInt(100)), 500)));
        for (int t = 0; t < 500; t++) {
            int[] piles = random(random, 1 + random.nextInt(9), 1 + random.nextInt(12));
            outside(reference(piles), piles);
        }
        for (int t = 0; t < 40; t++) {
            int[] piles = random(random, 1 + random.nextInt(200), 500);
            outside(reference(piles), piles);
        }
        int[] equal = new int[500];
        Arrays.fill(equal, 500);
        equal[250] = 499;
        check(equal);
        for (int t = 0; t < 3; t++) check(makeOdd(random(random, 500, 500)));
        System.out.println("PASS " + cases + " cases");
    }
}
