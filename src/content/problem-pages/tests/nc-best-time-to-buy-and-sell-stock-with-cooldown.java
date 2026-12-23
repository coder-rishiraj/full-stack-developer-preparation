import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the page about stocks with a cooldown (run by `npm run problems:verify`).
 * Short price lists are compared with every possible plan (each day: nothing, buy or sell). Long ones are
 * compared with an O(n^2) method that asks for each day on which day the share sold there was bought.
 * Slow rung: the plain recursion (method "plan") only gets lists with up to 20 days.
 */
class Tests {
    static int cases = 0;
    static int limit = 5_000;

    static int everyPlan(int[] prices) {
        int days = prices.length, plans = 1, best = 0;
        for (int i = 0; i < days; i++) plans *= 3;
        for (int plan = 0; plan < plans; plan++) {
            int money = 0, lastSale = -9;
            boolean holding = false, legal = true;
            for (int day = 0, rest = plan; day < days && legal; day++, rest /= 3) {
                if (rest % 3 == 1) {
                    legal = !holding && lastSale != day - 1;
                    holding = true;
                    money -= prices[day];
                } else if (rest % 3 == 2) {
                    legal = holding;
                    holding = false;
                    money += prices[day];
                    lastSale = day;
                }
            }
            if (legal) best = Math.max(best, money);
        }
        return best;
    }

    static int byBuyingDay(int[] prices) {
        int n = prices.length;
        int[] best = new int[n + 2];                        // best[i + 2]: days 0 to i, nothing held at the end
        for (int sell = 0; sell < n; sell++) {
            best[sell + 2] = best[sell + 1];
            for (int buy = 0; buy < sell; buy++) {
                best[sell + 2] = Math.max(best[sell + 2], prices[sell] - prices[buy] + best[buy]);
            }
        }
        return best[n + 1];
    }

    static void check(int... prices) {
        if (prices.length < 1 || prices.length > 5_000) throw new IllegalStateException("bad length " + prices.length);
        for (int p : prices) if (p < 0 || p > 1_000) throw new IllegalStateException("bad price " + p);
        if (prices.length > limit) return;
        int want = byBuyingDay(prices);
        if (prices.length <= 8 && everyPlan(prices) != want) throw new IllegalStateException("the references differ");
        int[] given = prices.clone();
        int got = new Solution().maxProfit(given);
        if (got != want) throw new AssertionError(Arrays.toString(prices) + ": expected " + want + " but got " + got);
        if (!Arrays.equals(given, prices)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void expect(int want, int... prices) {
        if (byBuyingDay(prices) != want) throw new IllegalStateException("bad expected value");
        check(prices);
    }

    static void refuse(int... prices) {
        try {
            check(prices);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("plan")) limit = 20;
        }
        refuse();
        refuse(3, -1);
        refuse(1_001);
        refuse(new int[5_001]);

        // Examples, dry runs, edge cases and traces on the page
        expect(3, 1, 2, 3, 0, 2);
        expect(0, 1);
        expect(6, 1, 4, 2, 7);
        expect(4, 1, 5);
        expect(0, 5, 1);
        expect(0, 5, 4, 3);
        expect(0, 4, 4, 4);
        expect(4, 1, 2, 3, 4, 5);
        expect(6, 0, 3, 3, 0, 3);
        expect(0, 0, 0);

        Random random = new Random(367);
        for (int t = 0; t < 1_500; t++) {
            int[] prices = new int[1 + random.nextInt(8)];
            int max = t % 3 == 0 ? 3 : t % 3 == 1 ? 10 : 1_001;
            for (int i = 0; i < prices.length; i++) prices[i] = random.nextInt(max);
            check(prices);
        }
        for (int t = 0; t < 60; t++) {
            int[] prices = new int[15 + random.nextInt(t % 2 == 0 ? 6 : 300)];
            for (int i = 0; i < prices.length; i++) prices[i] = random.nextInt(1_001);
            check(prices);
        }
        // The largest legal input, the largest possible profit, and long rises and falls
        int[] mixed = new int[5_000], best = new int[5_000], up = new int[5_000], down = new int[5_000];
        for (int i = 0; i < 5_000; i++) {
            mixed[i] = random.nextInt(1_001);
            best[i] = i % 3 == 1 ? 1_000 : 0;
            up[i] = i / 5;
            down[i] = 1_000 - i / 5;
        }
        check(mixed);
        expect(1_667_000, best);
        expect(999, up);
        expect(0, down);
        System.out.println("PASS " + cases + " cases");
    }
}
