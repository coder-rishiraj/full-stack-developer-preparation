import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Stone Game III page (run by `npm run problems:verify`).
 * Rows of up to 11 stones are compared with a brute force that plays every game and keeps both scores.
 * Longer rows are compared with a table that stores the best SCORE of the player to move (all stones left
 * minus the other player's score), so it never uses a difference.
 * Slow rungs: the plain recursion (method "lead") only gets rows of up to 20 stones. The recursion with stored
 * results (method "remember") gets rows of up to 5000 stones, because its depth is n.
 */
class Tests {
    static int cases = 0;
    static int limit = 50000;

    /** Plays all games. Returns {score of the player to move, score of the other one}. */
    static int[] play(int[] value, int i) {
        if (i == value.length) return new int[] {0, 0};
        int[] best = null;
        int taken = 0;
        for (int k = i; k < value.length && k < i + 3; k++) {
            taken += value[k];
            int[] after = play(value, k + 1);
            if (best == null || taken + after[1] > best[0]) best = new int[] {taken + after[1], after[0]};
        }
        return best;
    }

    static String word(long first, long second) {
        return first > second ? "Alice" : first < second ? "Bob" : "Tie";
    }

    static String reference(int[] value) {
        int n = value.length;
        long[] score = new long[n + 1];
        long left = 0;
        for (int i = n - 1; i >= 0; i--) {
            left += value[i];
            long other = score[i + 1];
            for (int k = i + 2; k <= Math.min(n, i + 3); k++) other = Math.min(other, score[k]);
            score[i] = left - other;
        }
        return word(score[0], left - score[0]);
    }

    static void check(int... value) {
        int n = value.length;
        if (n < 1 || n > 50000) throw new IllegalStateException("bad number of stones: " + n);
        for (int v : value) if (v < -1000 || v > 1000) throw new IllegalStateException("bad value: " + v);
        if (n > limit) return;
        String want = reference(value);
        if (n <= 11) {
            int[] scores = play(value, 0);
            if (!word(scores[0], scores[1]).equals(want)) throw new IllegalStateException("the references differ");
        }
        int[] given = value.clone();
        String got = new Solution().stoneGameIII(given);
        if (!want.equals(got)) {
            String shown = n <= 20 ? Arrays.toString(value) : n + " stones";
            throw new AssertionError(shown + ": expected " + want + " but got " + got);
        }
        if (!Arrays.equals(value, given)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void expect(String want, int... value) {
        if (!reference(value).equals(want)) throw new IllegalStateException("bad expected value: " + want);
        check(value);
    }

    static void refuse(int... value) {
        try {
            check(value);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(value));
    }

    static int[] random(Random random, int n, int max) {
        int[] value = new int[n];
        for (int i = 0; i < n; i++) value[i] = random.nextInt(2 * max + 1) - max;
        return value;
    }

    static int[] same(int n, int v) {
        int[] value = new int[n];
        Arrays.fill(value, v);
        return value;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("lead")) limit = 20;
            if (m.getName().equals("remember")) limit = 5000;
        }
        refuse();
        refuse(1001);
        refuse(5, -1001);
        refuse(same(50001, 1));

        // Examples, dry runs, edge cases and rows named on the page
        expect("Bob", 1, 2, 3, 7);
        expect("Alice", 1, 2, 3, -9);
        expect("Tie", 1, 2, 3, 6);
        expect("Alice", 5);
        expect("Bob", -5);
        expect("Tie", 0);
        expect("Tie", -1, -2, -3);
        expect("Alice", 4, -1, -6, 3);
        expect("Alice", 1, 1, 1, 1, 3);
        expect("Alice", -2, 8);
        expect("Bob", -2, 1);
        expect("Alice", -1, 1, -1);
        expect("Tie", same(24, 0));

        Random random = new Random(1406);
        for (int t = 0; t < 800; t++) check(random(random, 1 + random.nextInt(11), 1 + random.nextInt(8)));
        for (int t = 0; t < 100; t++) check(random(random, 12 + random.nextInt(9), t % 2 == 0 ? 1 : 1000));
        for (int t = 0; t < 100; t++) check(random(random, 21 + random.nextInt(300), t % 2 == 0 ? 1 : 1000));
        check(random(random, 5000, 1000));
        // The largest rows
        expect("Alice", same(50000, 1000));
        expect("Tie", same(50000, -1000));
        expect("Tie", same(50000, 0));
        for (int n = 49990; n <= 50000; n++) check(random(random, n, 1000));
        int[] cliff = same(50000, 1);
        cliff[49999] = -1000;
        check(cliff);
        System.out.println("PASS " + cases + " cases");
    }
}
