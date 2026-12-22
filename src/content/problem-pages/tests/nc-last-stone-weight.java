import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Last Stone Weight page (run by `npm run problems:verify`).
 * The reference plays the game on a list with Collections.max. At most 30 stones are allowed, so
 * even the rung that sorts before every round is fast and needs no smaller limit.
 */
class Tests {
    static int cases = 0;

    static void requireValid(int[] stones) {
        if (stones.length < 1 || stones.length > 30) throw new IllegalStateException("bad test case: " + stones.length + " stones");
        for (int w : stones) if (w < 1 || w > 1000) throw new IllegalStateException("bad test case: weight " + w);
    }

    static int play(int[] stones) {
        List<Integer> pile = new ArrayList<>();
        for (int w : stones) pile.add(w);
        while (pile.size() > 1) {
            Integer y = Collections.max(pile);
            pile.remove(y);
            Integer x = Collections.max(pile);
            pile.remove(x);
            if (y - x > 0) pile.add(0, y - x);
        }
        return pile.isEmpty() ? 0 : pile.get(0);
    }

    static void check(int... stones) {
        requireValid(stones);
        int[] given = stones.clone();
        int want = play(stones);
        int got = new Solution().lastStoneWeight(given);
        if (got != want) throw new AssertionError(Arrays.toString(stones) + ": expected " + want + " but got " + got);
        if (!Arrays.equals(given, stones)) throw new AssertionError("the input was changed: " + Arrays.toString(stones));
        cases++;
    }

    static void expect(int want, int... stones) {
        if (play(stones) != want) throw new IllegalStateException("bad expected value for " + Arrays.toString(stones));
        check(stones);
    }

    static void refuse(int... stones) {
        try {
            check(stones);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(stones));
    }

    public static void main(String[] args) {
        refuse();
        refuse(0, 1);
        refuse(1001);
        refuse(new int[31]);

        // Examples, dry runs and edge cases on the page
        expect(1, 2, 7, 4, 1, 8, 1);
        expect(1, 1);
        expect(2, 10, 4, 2, 10);
        expect(0, 5, 5);
        expect(3, 3, 3, 3);
        expect(0, 6, 3, 3);
        expect(997, 1000, 1, 1, 1);
        expect(0, 1, 1, 2);
        expect(1000, 1000);
        expect(0, 1000, 1000);
        expect(999, 1, 1000);

        // Extremes: 30 stones, all equal, consecutive, one heavy
        for (int w : new int[] {1, 500, 1000}) {
            for (int n = 1; n <= 30; n++) {
                int[] same = new int[n];
                Arrays.fill(same, w);
                expect(n % 2 == 0 ? 0 : w, same);
            }
        }
        int[] consecutive = new int[30];
        for (int i = 0; i < 30; i++) consecutive[i] = 971 + i;
        check(consecutive);
        int[] heavy = new int[30];
        Arrays.fill(heavy, 1);
        heavy[17] = 1000;
        expect(971, heavy);

        // Every pile of up to 5 stones with weights 1 to 5
        for (int n = 1; n <= 5; n++) {
            for (int code = 0; code < Math.pow(5, n); code++) {
                int[] stones = new int[n];
                for (int i = 0, c = code; i < n; i++, c /= 5) stones[i] = 1 + c % 5;
                check(stones);
            }
        }
        Random random = new Random(22);
        for (int t = 0; t < 20_000; t++) {
            int max = new int[] {3, 20, 1000}[t % 3];
            check(random.ints(1 + random.nextInt(30), 1, max + 1).toArray());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
