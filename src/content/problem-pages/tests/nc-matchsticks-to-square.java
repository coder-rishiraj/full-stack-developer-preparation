import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Matchsticks to Square page (run by `npm run problems:verify`).
 * Expected answers come from an independent check: list all sets of sticks with the side length as
 * their sum, then look for two sets without a common stick that make a half, twice.
 * The first rung (method "tryAll") tries all 4^n placements, so it gets at most 10 sticks when the
 * answer is false. The other rungs also get 15 sticks, including cases with millions of calls.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

    /** Four groups of equal sum exist exactly when two complementary halves both split into two sides. */
    static boolean expected(int[] sticks) {
        int n = sticks.length, all = (1 << n) - 1;
        long[] sum = new long[all + 1];
        for (int mask = 1; mask <= all; mask++) {
            int low = Integer.numberOfTrailingZeros(mask);
            sum[mask] = sum[mask & (mask - 1)] + sticks[low];
        }
        if (sum[all] % 4 != 0) return false;
        long side = sum[all] / 4;
        int[] sides = new int[all + 1];
        int count = 0;
        for (int mask = 1; mask <= all; mask++) if (sum[mask] == side) sides[count++] = mask;
        boolean[] half = new boolean[all + 1];
        for (int x = 0; x < count; x++) {
            for (int y = x + 1; y < count; y++) {
                if ((sides[x] & sides[y]) == 0) half[sides[x] | sides[y]] = true;
            }
        }
        for (int mask = 1; mask <= all; mask++) if (half[mask] && half[all ^ mask]) return true;
        return false;
    }

    static void check(int... sticks) {
        if (sticks.length < 1 || sticks.length > 15) throw new IllegalStateException("bad test case: " + sticks.length + " sticks");
        for (int stick : sticks) {
            if (stick < 1 || stick > 100_000_000) throw new IllegalStateException("bad test case: length " + stick);
        }
        boolean want = expected(sticks);
        if (slow && sticks.length > 10) return;
        int[] given = sticks.clone();
        boolean got = new Solution().makesquare(given);
        if (got != want) throw new AssertionError(Arrays.toString(sticks) + ": expected " + want + " but got " + got);
        if (!Arrays.equals(given, sticks)) throw new AssertionError("the input array was changed: " + Arrays.toString(sticks));
        cases++;
    }

    static void check(boolean onPage, int... sticks) {
        if (expected(sticks) != onPage) throw new IllegalStateException("the page is wrong about " + Arrays.toString(sticks));
        check(sticks);
    }

    static void refuse(int... sticks) {
        try {
            check(sticks);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(sticks));
    }

    static int[] same(int n, int length) {
        int[] sticks = new int[n];
        Arrays.fill(sticks, length);
        return sticks;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("tryAll")) slow = true;
        }
        refuse();
        refuse(same(16, 1));
        refuse(1, 1, 1, 0);
        refuse(100_000_001, 1, 1, 1);

        // Examples, dry runs, edge cases and traces on the page
        check(true, 1, 1, 2, 2, 2);
        check(false, 3, 3, 3, 3, 4);
        check(true, 2, 2, 7, 7, 2, 3, 3, 2);
        check(false, 4);
        check(false, 2, 1, 1);
        check(true, 5, 5, 5, 5);
        check(false, 1, 1, 1, 2);
        check(false, 9, 1, 1, 1);
        check(false, same(15, 4));
        check(false, same(15, 100_000_000));
        check(true, same(12, 100_000_000));
        check(true, 100_000_000, 100_000_000, 100_000_000, 100_000_000);
        // Hard false cases: millions of calls without sorting and without the equal-side rule
        check(false, 5, 6, 7, 12, 7, 6, 13, 6, 8, 6, 6, 5, 7, 7, 7);
        check(false, 37959790, 61606373, 44025453, 42650205, 41643913, 44473146, 85784041, 52911992,
                49185595, 60591695, 39350947, 48125181, 43285962, 83040270, 51530357);

        // Every small input, then random ones: free, and built from four equal sides
        for (int code = 0; code < 5 * 5 * 5 * 5 * 5; code++) {
            int[] sticks = new int[5];
            for (int i = 0, c = code; i < 5; i++, c /= 5) sticks[i] = 1 + c % 5;
            check(sticks);
        }
        Random random = new Random(19);
        int most = slow ? 9 : 15;
        for (int t = 0; t < (slow ? 1500 : 150); t++) {
            int[] sticks = new int[1 + random.nextInt(most)];
            int limit = t % 3 == 0 ? 6 : t % 3 == 1 ? 20 : 100_000_000;
            for (int i = 0; i < sticks.length; i++) sticks[i] = 1 + random.nextInt(limit);
            check(sticks);
        }
        for (int t = 0; t < 200; t++) {
            int side = 10 + random.nextInt(t % 2 == 0 ? 20 : 90_000_000);
            int n = 4 + random.nextInt(most - 3), used = 0;
            int[] sticks = new int[n];
            for (int s = 0; s < 4; s++) {
                int parts = s == 3 ? n - used : 1 + random.nextInt(Math.min(3, n - used - (3 - s)));
                int rest = side;
                for (int p = 1; p < parts; p++) {
                    int piece = Math.max(1, random.nextInt(Math.max(1, rest / (parts - p + 1)) + 1));
                    if (rest - piece < parts - p) piece = 1;
                    sticks[used++] = piece;
                    rest -= piece;
                }
                sticks[used++] = Math.max(1, rest);
            }
            for (int i = n - 1; i > 0; i--) {
                int j = random.nextInt(i + 1), x = sticks[i];
                sticks[i] = sticks[j];
                sticks[j] = x;
            }
            check(sticks);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
