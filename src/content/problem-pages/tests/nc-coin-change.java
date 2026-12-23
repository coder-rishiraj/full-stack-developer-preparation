import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Coin Change page (run by `npm run problems:verify`).
 * The expected number is computed by growing the set of amounts that k coins can pay, for k = 0, 1, 2, ...
 * For small amounts this is checked against all numbers of copies of each coin.
 * Slow rungs: the plain recursion (method "fewest") only gets amounts up to 16. The search with the largest
 * coin first (method "largestFirst") gets amounts up to 60, and larger ones only where it is known to be
 * fast, because impossible amounts make it exponential.
 */
class Tests {
    static int cases = 0;
    static int limit = 10_000;
    static boolean pruned = false;

    /** After round k, reached[s] is true if exactly k coins can pay s. Stops when nothing new appears. */
    static int byRounds(int[] coins, int amount) {
        boolean[] ever = new boolean[amount + 1], reached = new boolean[amount + 1];
        reached[0] = ever[0] = true;
        for (int k = 0; ; k++) {
            if (reached[amount]) return k;
            boolean[] next = new boolean[amount + 1];
            boolean grown = false;
            for (int s = 0; s <= amount; s++) {
                if (!reached[s]) continue;
                for (int c : coins) {
                    if (c <= amount - s && !ever[s + c]) next[s + c] = ever[s + c] = grown = true;
                }
            }
            if (!grown) return -1;
            reached = next;
        }
    }

    static int enumerate(int[] coins, int i, int left) {
        if (left == 0) return 0;
        if (i == coins.length) return -1;
        int best = -1;
        for (int k = 0; (long) k * coins[i] <= left; k++) {
            int rest = enumerate(coins, i + 1, left - k * coins[i]);
            if (rest >= 0 && (best < 0 || rest + k < best)) best = rest + k;
        }
        return best;
    }

    static void check(int[] coins, int amount, boolean friendly) {
        if (amount < 0 || amount > 10_000) throw new IllegalStateException("bad amount: " + amount);
        if (coins.length < 1 || coins.length > 12) throw new IllegalStateException("bad length");
        for (int c : coins) if (c < 1) throw new IllegalStateException("bad coin: " + c);
        int want = byRounds(coins, amount);
        if (amount > limit) return;
        if (pruned && amount > 60 && !friendly) return;
        int[] copy = coins.clone();
        int got = new Solution().coinChange(copy, amount);
        if (got != want) {
            throw new AssertionError("coins " + Arrays.toString(coins) + ", amount " + amount + ": expected " + want + " but got " + got);
        }
        if (!Arrays.equals(copy, coins)) throw new AssertionError("the given list was changed");
        cases++;
    }

    static void expect(int want, int amount, int... coins) {
        if (byRounds(coins, amount) != want) throw new IllegalStateException("bad expected value for " + amount);
        check(coins, amount, true);
    }

    static void refuse(int amount, int... coins) {
        try {
            check(coins, amount, true);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + amount + " " + Arrays.toString(coins));
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("fewest")) limit = 16;
            if (m.getName().equals("largestFirst")) pruned = true;
        }
        refuse(-1, 1);
        refuse(10_001, 1);
        refuse(5);
        refuse(5, 0, 1);
        refuse(5, -2);
        refuse(5, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13);

        // Examples, dry runs and edge cases
        int max = Integer.MAX_VALUE;
        expect(3, 11, 1, 2, 5);
        expect(-1, 3, 2);
        expect(0, 0, 1);
        expect(0, 0, max);
        expect(2, 8, 1, 4, 5);
        expect(1, 5, 1, 4, 5);
        expect(2, 2, 1, max);
        expect(2, 2, max, 1);
        expect(-1, 5, max);
        expect(-1, 10_000, max, max - 1);
        expect(3, 3, 1);
        expect(20, 6249, 186, 419, 83, 408);
        expect(10_000, 10_000, 1);
        expect(2000, 10_000, 1, 2, 5);
        expect(2, 10_000, 5000, 9999, 1);
        expect(1, 10_000, 10_000);
        expect(2, 8, 4, 4, 5);                              // equal values are not forbidden
        int[] evens = {2, 4, 6, 8, 10, 12, 14, 16, 18, 20, 22, 24};
        check(evens, 51, true);
        check(evens, 9999, false);
        check(evens, 10_000, true);
        int[] similar = new int[12];
        for (int i = 0; i < 12; i++) similar[i] = 411 + i;
        check(similar, 9864, false);

        Random random = new Random(322);
        for (int t = 0; t < 500; t++) {
            int amount = random.nextInt(t % 2 == 0 ? 17 : 60);
            int[] coins = random.ints(1 + random.nextInt(4), 1, 14).toArray();
            if (t % 5 == 0) coins[0] = max - random.nextInt(3);
            if (enumerate(coins, 0, amount) != byRounds(coins, amount)) {
                throw new IllegalStateException("the two references disagree");
            }
            check(coins, amount, false);
        }
        for (int t = 0; t < 100; t++) {
            int[] coins = random.ints(1 + random.nextInt(12), 1, 2 + random.nextInt(3000)).toArray();
            check(coins, random.nextInt(10_001), false);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
