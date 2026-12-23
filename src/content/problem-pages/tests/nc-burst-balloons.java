import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Burst Balloons page (run by `npm run problems:verify`).
 * The expected values come from an independent reference: a table that is filled column by column, with the
 * borders handled by a helper. For up to 7 balloons the reference is itself compared with every order of
 * bursting, played on a real array.
 * Slow rungs: trying every order (method "burstAny") only gets up to 8 balloons, and the table over sets of
 * balloons (method "bySet") only up to 14.
 */
class Tests {
    static int cases = 0;
    static int limit = 300;

    static int at(int[] a, int i) {
        return i < 0 || i >= a.length ? 1 : a[i];
    }

    /** own[l][r] = best coins for bursting a[l..r-1] while a[l-1] and a[r] stay. Columns from left to right. */
    static int reference(int[] a) {
        int n = a.length;
        int[][] own = new int[n + 1][n + 1];
        for (int r = 1; r <= n; r++) {
            for (int l = r - 1; l >= 0; l--) {
                int most = 0;
                for (int last = l; last < r; last++) {
                    most = Math.max(most, own[l][last] + own[last + 1][r] + at(a, l - 1) * a[last] * at(a, r));
                }
                own[l][r] = most;
            }
        }
        return own[0][n];
    }

    static int everyOrder(int[] a) {
        int most = 0;
        for (int i = 0; i < a.length; i++) {
            int[] rest = new int[a.length - 1];
            System.arraycopy(a, 0, rest, 0, i);
            System.arraycopy(a, i + 1, rest, i, rest.length - i);
            most = Math.max(most, at(a, i - 1) * a[i] * at(a, i + 1) + everyOrder(rest));
        }
        return most;
    }

    static void check(int... nums) {
        if (nums.length < 1 || nums.length > 300) throw new IllegalStateException("bad length " + nums.length);
        for (int x : nums) if (x < 0 || x > 100) throw new IllegalStateException("bad number " + x);
        if (nums.length > limit) return;
        int want = reference(nums);
        if (nums.length <= 7 && everyOrder(nums) != want) throw new IllegalStateException("the references differ");
        int got = new Solution().maxCoins(nums.clone());
        if (got != want) {
            throw new AssertionError(Arrays.toString(nums) + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(int want, int... nums) {
        if (reference(nums) != want) throw new IllegalStateException("bad expected value for " + Arrays.toString(nums));
        check(nums);
    }

    static void refuse(int... nums) {
        try {
            check(nums);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(nums));
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("burstAny")) limit = 8;
            if (m.getName().equals("bySet")) limit = 14;
        }
        refuse();
        refuse(new int[301]);
        refuse(3, -1);
        refuse(101);

        // Examples, dry runs, edge cases and inputs named on the page
        expect(167, 3, 1, 5, 8);
        expect(10, 1, 5);
        expect(35, 3, 1, 5);
        expect(7, 7);
        expect(0, 0);
        expect(0, 0, 0, 0);
        expect(20, 4, 0, 4);
        expect(4, 1, 1, 1, 1);
        int[] full = new int[300];
        Arrays.fill(full, 100);
        expect(298_010_100, full);
        check(new int[300]);
        int[] saw = new int[300];
        for (int i = 0; i < 300; i++) saw[i] = i % 2 == 0 ? 100 : 0;
        check(saw);
        for (int i = 0; i < 300; i++) saw[i] = i % 101;
        check(saw);

        for (int code = 0; code < 256; code++) check(code & 3, code >> 2 & 3, code >> 4 & 3, code >> 6);
        Random random = new Random(312);
        for (int t = 0; t < 200; t++) check(random.ints(1 + random.nextInt(7), 0, t % 2 == 0 ? 101 : 4).toArray());
        for (int t = 0; t < 6; t++) check(random.ints(8, 0, 101).toArray());
        for (int t = 0; t < 10; t++) check(random.ints(9 + random.nextInt(6), 0, 101).toArray());
        for (int t = 0; t < 10; t++) check(random.ints(15 + random.nextInt(60), 0, 101).toArray());
        for (int t = 0; t < 3; t++) check(random.ints(300, 0, 101).toArray());
        System.out.println("PASS " + cases + " cases");
    }
}
