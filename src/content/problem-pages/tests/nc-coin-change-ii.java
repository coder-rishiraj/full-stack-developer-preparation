import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Coin Change II page (run by `npm run problems:verify`).
 * The expected number is computed exactly with BigInteger, by trying every number of copies of each value.
 * For small amounts this is checked against a list of all combinations. A case is only accepted if its
 * answer fits into an int, as the statement promises.
 * Slow rung: the plain search (method "search") only gets cases whose answer is at most 20,000 and whose
 * amount is at most 100, because it finds the combinations one by one.
 */
class Tests {
    static final BigInteger MAX = BigInteger.valueOf(Integer.MAX_VALUE);
    static int cases = 0;
    static boolean slow = false;

    /** Exact counts: for each value, now[s] = old[s] + old[s - c] + old[s - 2c] + ... */
    static BigInteger exact(int amount, int[] coins) {
        BigInteger[] old = new BigInteger[amount + 1];
        Arrays.fill(old, BigInteger.ZERO);
        old[0] = BigInteger.ONE;
        for (int c : coins) {
            BigInteger[] now = new BigInteger[amount + 1];
            for (int start = 0; start < Math.min(c, amount + 1); start++) {
                BigInteger running = BigInteger.ZERO;       // the amounts start, start + c, start + 2c, ...
                for (int s = start; s <= amount; s += c) {
                    running = running.add(old[s]);
                    now[s] = running;
                }
            }
            old = now;
        }
        return old[amount];
    }

    static int enumerate(int[] coins, int i, int left) {
        if (i == coins.length) return left == 0 ? 1 : 0;
        int total = 0;
        for (int k = 0; k * coins[i] <= left; k++) total += enumerate(coins, i + 1, left - k * coins[i]);
        return total;
    }

    static boolean fits(int amount, int[] coins) {
        return exact(amount, coins).compareTo(MAX) <= 0;
    }

    static void check(int amount, int... coins) {
        if (amount < 0 || amount > 5000) throw new IllegalStateException("bad amount: " + amount);
        if (coins.length < 1 || coins.length > 300) throw new IllegalStateException("bad length");
        for (int c : coins) if (c < 1 || c > 5000) throw new IllegalStateException("bad coin: " + c);
        if (Arrays.stream(coins).distinct().count() != coins.length) throw new IllegalStateException("equal coins");
        BigInteger want = exact(amount, coins);
        if (want.compareTo(MAX) > 0) throw new IllegalStateException("the answer does not fit into an int");
        if (slow && (amount > 100 || want.intValueExact() > 20_000)) return;
        int[] copy = coins.clone();
        int got = new Solution().change(amount, copy);
        if (got != want.intValueExact()) {
            throw new AssertionError("amount " + amount + ", coins " + Arrays.toString(coins) + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(int want, int amount, int... coins) {
        if (!exact(amount, coins).equals(BigInteger.valueOf(want))) throw new IllegalStateException("bad expected value");
        check(amount, coins);
    }

    static void refuse(int amount, int... coins) {
        try {
            check(amount, coins);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + amount + " " + Arrays.toString(coins));
    }

    static int[] range(int from, int to) {
        int[] a = new int[to - from + 1];
        for (int i = 0; i < a.length; i++) a[i] = from + i;
        return a;
    }

    static int[] reversed(int[] a) {
        int[] b = new int[a.length];
        for (int i = 0; i < a.length; i++) b[i] = a[a.length - 1 - i];
        return b;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("search")) slow = true;
        refuse(-1, 1);
        refuse(5001, 1);
        refuse(5);
        refuse(5, 0);
        refuse(5, 5001);
        refuse(5, 2, 2);
        refuse(5, range(1, 301));
        refuse(5000, range(1, 300));                        // far too many combinations

        // Examples, dry runs and edge cases
        expect(4, 5, 1, 2, 5);
        expect(0, 3, 2);
        expect(1, 10, 10);
        expect(1, 0, 7);
        expect(1, 0, 1, 2, 5);
        expect(0, 4, 5, 9);
        expect(4, 5, 5, 1, 2);
        expect(293, 100, 1, 5, 10, 25, 50, 100);
        expect(2_103_596, 1000, 1, 5, 10, 25, 50, 100);
        expect(1, 5000, 1);
        expect(1, 5000, 5000);
        // The answer is 1, but other entries of a table have up to 52 digits
        int[] evens = new int[300];
        for (int i = 0; i < 299; i++) evens[i] = 2 * (i + 1);
        evens[299] = 4999;
        expect(1, 4999, evens);
        expect(1, 4999, reversed(evens));
        evens[299] = 4997;
        expect(1, 4999, evens);
        // The deepest recursion, from both ends of the list
        int[] deep = range(4700, 4999);
        deep[0] = 1;
        expect(300, 5000, deep);
        expect(300, 5000, reversed(deep));
        expect(1, 5000, range(4701, 5000));

        Random random = new Random(518);
        for (int t = 0; t < 400; t++) {
            int amount = random.nextInt(25);
            int[] coins = random.ints(1, 13).distinct().limit(1 + random.nextInt(5)).toArray();
            if (enumerate(coins, 0, amount) != exact(amount, coins).intValueExact()) {
                throw new IllegalStateException("the two references disagree");
            }
            check(amount, coins);
        }
        for (int t = 0; t < 60; t++) {
            int amount = random.nextInt(5001);
            int[] coins = random.ints(1, 5001).distinct().limit(1 + random.nextInt(60)).toArray();
            if (fits(amount, coins)) check(amount, coins);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
