import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Gas Station page (run by `npm run problems:verify`).
 * Small inputs are compared with a brute force that finds all valid starts by driving from each one.
 * Large answers come from running sums with prefix and suffix minimums. An input with more than one
 * valid start is rejected, since the statement promises at most one. The quadratic rung (method
 * "completesCircle") gets at most 6,000 stations (about 1.8 * 10^7 drives); the others get 10^5.
 */
class Tests {
    static int cases = 0;
    static int maxSize = 100_000;

    /** All valid starts by simulation: {how many, the first one or -1}. */
    static int[] brute(int[] gas, int[] cost) {
        int n = gas.length, count = 0, first = -1;
        for (int s = 0; s < n; s++) {
            int tank = 0;
            boolean ok = true;
            for (int k = s; k < s + n; k++) {
                tank += gas[k % n];
                tank -= cost[k % n];
                ok &= tank >= 0;
            }
            if (ok && count++ == 0) first = s;
        }
        return new int[] {count, first};
    }

    /** The same from running sums: start s is valid if no later sum, and no earlier sum plus the total, is below sum[s]. */
    static int[] bySums(int[] gas, int[] cost) {
        int n = gas.length, count = 0, first = -1;
        long[] sum = new long[n + 1], laterMin = new long[n + 1];
        for (int i = 0; i < n; i++) sum[i + 1] = sum[i] + gas[i] - cost[i];
        laterMin[n] = sum[n];
        for (int i = n - 1; i >= 0; i--) laterMin[i] = Math.min(sum[i], laterMin[i + 1]);
        long earlierMin = Long.MAX_VALUE;
        for (int s = 0; s < n; s++) {
            if (s > 0) earlierMin = Math.min(earlierMin, sum[s]);
            boolean ok = laterMin[s + 1] >= sum[s] && (s == 0 || earlierMin + sum[n] >= sum[s]);
            if (ok && count++ == 0) first = s;
        }
        return new int[] {count, first};
    }

    static void validate(int[] gas, int[] cost) {
        if (gas.length < 1 || gas.length > 100_000 || cost.length != gas.length) throw new IllegalStateException("bad length");
        for (int i = 0; i < gas.length; i++) {
            if (gas[i] < 0 || gas[i] > 10_000 || cost[i] < 0 || cost[i] > 10_000) throw new IllegalStateException("bad value");
        }
    }

    static int check(int[] gas, int[] cost) {
        validate(gas, cost);
        int[] want = bySums(gas, cost);
        if (gas.length <= 60 && !Arrays.equals(want, brute(gas, cost))) throw new IllegalStateException("the brute forces disagree");
        if (want[0] > 1) throw new IllegalStateException("more than one valid start");
        if (gas.length > maxSize) return want[1];
        int[] gasBefore = gas.clone(), costBefore = cost.clone();
        int got = new Solution().canCompleteCircuit(gas, cost);
        if (got != want[1]) {
            String shown = gas.length > 40 ? "n = " + gas.length : Arrays.toString(gas) + ", " + Arrays.toString(cost);
            throw new AssertionError(shown + ": expected " + want[1] + " but got " + got);
        }
        if (!Arrays.equals(gas, gasBefore) || !Arrays.equals(cost, costBefore)) throw new AssertionError("the input was changed");
        cases++;
        return want[1];
    }

    static void check(int expected, int[] gas, int[] cost) {
        if (check(gas, cost) != expected) throw new IllegalStateException("bad expected value " + expected);
    }

    static void refuse(int[] gas, int[] cost) {
        try {
            check(gas, cost);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(gas) + ", " + Arrays.toString(cost));
    }

    static int[] a(int... values) {
        return values;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("completesCircle")) maxSize = 6_000;
        }
        refuse(a(), a());
        refuse(a(1, 2), a(1));
        refuse(a(1, 1), a(1, 1));                // two valid starts
        refuse(a(-1), a(0));
        refuse(a(10_001), a(0));
        refuse(a(0), a(10_001));

        // Examples, dry runs, edge cases and mistakes on the page
        check(3, a(1, 2, 3, 4, 5), a(3, 4, 5, 1, 2));
        check(-1, a(2, 3, 4), a(3, 4, 3));
        check(3, a(4, 1, 2, 6, 2), a(2, 2, 5, 2, 3));
        check(0, a(5), a(4));
        check(-1, a(2), a(3));
        check(0, a(0), a(0));
        check(0, a(2), a(2));
        check(0, a(5, 0, 1), a(1, 2, 2));
        check(2, a(1, 1, 5), a(2, 2, 1));
        check(-1, a(5, 0, 0), a(1, 2, 3));
        check(2, a(4, 1, 5), a(0, 6, 3));
        check(2, a(6, 1, 4), a(6, 2, 3));
        check(1, a(0, 2, 5), a(3, 0, 4));
        check(0, a(6, 0, 0), a(2, 2, 2));
        check(0, a(10_000), a(0));
        check(-1, a(0), a(10_000));

        // The largest sizes each rung can finish
        for (int n : new int[] {6_000, 100_000}) {
            int[] gas = new int[n], cost = new int[n];
            Arrays.fill(gas, 1);
            Arrays.fill(cost, 1);
            cost[n - 1] = 2;                     // every start fails at the last station
            check(-1, gas, cost);
            gas = new int[n];
            cost = new int[n];
            cost[n - 2] = 1;
            gas[n - 1] = 1;                      // almost two laps for the skipping version
            check(n - 1, gas, cost);
            Arrays.fill(gas, 0, n / 2, 10_000);  // sums up to 10^9 / 2 and back to 0
            Arrays.fill(gas, n / 2, n, 0);
            Arrays.fill(cost, 0, n / 2, 0);
            Arrays.fill(cost, n / 2, n, 10_000);
            check(0, gas, cost);
            check(n / 2, cost, gas);
            Arrays.fill(gas, 0);
            Arrays.fill(cost, 10_000);           // the total is -10^9 for the largest n
            check(-1, gas, cost);
            Random random = new Random(n);
            int found = 0;
            for (int t = 0; t < 40; t++) {
                int sum = 0;
                for (int i = 0; i < n; i++) {
                    gas[i] = random.nextInt(10_001);
                    cost[i] = random.nextInt(10_001);
                    sum += gas[i] - cost[i];
                }
                for (int i = random.nextInt(n); sum != t % 2 - 1; i = (i + 1) % n) {   // total 0 or -1
                    int change = Math.max(-gas[i], Math.min(10_000 - gas[i], t % 2 - 1 - sum));
                    gas[i] += change;
                    sum += change;
                }
                if (bySums(gas, cost)[0] <= 1 && check(gas, cost) >= 0) found++;
            }
            if (found < 5) throw new IllegalStateException("too few large inputs with an answer");
        }

        // Every net row with up to 5 stations and net values -2..2
        for (int n = 1; n <= 5; n++) {
            for (int code = 0, end = (int) Math.pow(5, n); code < end; code++) {
                int[] gas = new int[n], cost = new int[n];
                for (int i = 0, rest = code; i < n; i++, rest /= 5) {
                    int net = rest % 5 - 2;
                    gas[i] = Math.max(net, 0);
                    cost[i] = Math.max(-net, 0);
                }
                if (brute(gas, cost)[0] <= 1) check(gas, cost);
            }
        }
        Random random = new Random(251);
        for (int t = 0; t < 20_000; t++) {
            int n = 1 + random.nextInt(12), limit = 1 + random.nextInt(12);
            int[] gas = new int[n], cost = new int[n];
            for (int i = 0; i < n; i++) {
                gas[i] = random.nextInt(limit + 1);
                cost[i] = random.nextInt(limit + 1);
            }
            if (brute(gas, cost)[0] <= 1) check(gas, cost);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
