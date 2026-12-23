import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Min Cost Climbing Stairs page (run by `npm run problems:verify`).
 * Short staircases are compared with every possible set of used stairs. Long ones are compared with a
 * relaxation that is repeated until nothing changes, which does not depend on an order.
 * Slow rung: the plain recursion (method "climb") only gets staircases with up to 24 stairs.
 */
class Tests {
    static int cases = 0;
    static int limit = 1_000;

    /** Tries every set of stairs. A set is possible if no jump in it is longer than two. */
    static int brute(int[] cost) {
        int n = cost.length, best = Integer.MAX_VALUE;
        for (int set = 0; set < 1 << n; set++) {
            int at = -1, sum = 0;                           // the ground: stairs 0 and 1 are one jump away
            boolean possible = true;
            for (int i = 0; i <= n; i++) {
                if (i < n && (set >> i & 1) == 0) continue;
                if (i - at > 2) possible = false;
                at = i;
                if (i < n) sum += cost[i];
            }
            if (possible) best = Math.min(best, sum);
        }
        return best;
    }

    /** Cheapest route over positions 0..n, improved in passes from the top down until it is stable. */
    static int relax(int[] cost) {
        int n = cost.length;
        int[] pay = new int[n + 1];
        Arrays.fill(pay, 1_000_000_000);
        pay[0] = pay[1] = 0;
        for (boolean changed = true; changed; ) {
            changed = false;
            for (int from = n - 1; from >= 0; from--) {
                for (int to = from + 1; to <= Math.min(n, from + 2); to++) {
                    if (pay[from] + cost[from] < pay[to]) {
                        pay[to] = pay[from] + cost[from];
                        changed = true;
                    }
                }
            }
        }
        return pay[n];
    }

    static void check(int... cost) {
        if (cost.length < 2 || cost.length > 1_000) throw new IllegalStateException("bad length " + cost.length);
        for (int c : cost) if (c < 0 || c > 999) throw new IllegalStateException("bad cost " + c);
        if (cost.length > limit) return;
        int want = relax(cost);
        if (cost.length <= 14 && brute(cost) != want) throw new IllegalStateException("the two references differ");
        int[] given = cost.clone();
        int got = new Solution().minCostClimbingStairs(given);
        if (got != want) throw new AssertionError(text(cost) + ": expected " + want + " but got " + got);
        if (!Arrays.equals(given, cost)) throw new AssertionError("the input was changed");
        cases++;
    }

    static String text(int[] cost) {
        return cost.length <= 30 ? Arrays.toString(cost) : cost.length + " stairs";
    }

    static void expect(int want, int... cost) {
        if (relax(cost) != want) throw new IllegalStateException("bad expected value for " + text(cost));
        check(cost);
    }

    static void refuse(int... cost) {
        try {
            check(cost);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("climb")) limit = 24;
        }
        refuse();
        refuse(7);
        refuse(1, -1);
        refuse(1, 1000);
        refuse(new int[1001]);

        // Examples, dry runs, edge cases and traces on the page
        expect(15, 10, 15, 20);
        expect(6, 1, 100, 1, 1, 1, 100, 1, 1, 100, 1);
        expect(20, 10, 15, 20, 5);
        expect(1, 1, 2);
        expect(0, 5, 0);
        expect(0, 0, 0, 0, 0);
        expect(2, 1, 1, 5, 1);
        expect(1, 1, 1, 1);
        expect(3, 3, 3, 1, 0, 9);

        Random random = new Random(349);
        for (int t = 0; t < 3_000; t++) {
            int[] cost = new int[2 + random.nextInt(12)];
            int max = t % 3 == 0 ? 3 : t % 3 == 1 ? 20 : 1000;
            for (int i = 0; i < cost.length; i++) cost[i] = random.nextInt(max);
            check(cost);
        }
        for (int t = 0; t < 40; t++) {
            int[] cost = new int[900 + random.nextInt(101)];
            for (int i = 0; i < cost.length; i++) cost[i] = random.nextInt(1000);
            check(cost);
        }
        int[] most = new int[1_000], odd = new int[999], free = new int[1_000], rising = new int[1_000];
        Arrays.fill(most, 999);
        Arrays.fill(odd, 999);
        for (int i = 0; i < 1_000; i++) rising[i] = i % 1000;
        expect(499_500, most);
        expect(499 * 999, odd);
        expect(0, free);
        check(rising);
        System.out.println("PASS " + cases + " cases");
    }
}
