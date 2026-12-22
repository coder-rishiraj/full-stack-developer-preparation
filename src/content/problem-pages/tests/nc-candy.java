import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Candy page (run by `npm run problems:verify`).
 * Lines of up to 5 children are compared with a brute force over all distributions. Longer ones are
 * compared with the longest falling runs next to each child, counted directly. The first rung
 * (method "raiseOnce") needs about n walks for falling ratings, n^2 steps, so it gets at
 * most 5,000 children. The others get 5 * 10^4. The ratings must be unchanged.
 */
class Tests {
    static int cases = 0;
    static int maxSize = 50_000;

    static void validate(int[] ratings) {
        if (ratings.length < 1 || ratings.length > 50_000) throw new IllegalStateException("bad n: " + ratings.length);
        for (int r : ratings) if (r < 0 || r > 50_000) throw new IllegalStateException("bad rating: " + r);
    }

    /** The smallest total over all distributions with 1..n candies for each of the n children. */
    static int brute(int[] ratings, int[] candies, int i, int sum) {
        int n = ratings.length;
        if (i == n) return sum;
        int best = Integer.MAX_VALUE;
        for (int c = 1; c <= n; c++) {
            if (i > 0 && ratings[i] > ratings[i - 1] && c <= candies[i - 1]) continue;
            if (i > 0 && ratings[i] < ratings[i - 1] && c >= candies[i - 1]) continue;
            candies[i] = c;
            best = Math.min(best, brute(ratings, candies, i + 1, sum + c));
        }
        return best;
    }

    static long byRuns(int[] r) {
        long total = 0;
        for (int i = 0; i < r.length; i++) {
            int left = i, right = i;
            while (left > 0 && r[left - 1] < r[left]) left--;
            while (right + 1 < r.length && r[right + 1] < r[right]) right++;
            total += 1 + Math.max(i - left, right - i);
        }
        return total;
    }

    static void check(int[] ratings, long want) {
        validate(ratings);
        if (ratings.length <= 5 && brute(ratings, new int[5], 0, 0) != want) {
            throw new IllegalStateException("bad expected value " + want + " for " + Arrays.toString(ratings));
        }
        if (ratings.length > maxSize) return;
        int[] copy = ratings.clone();
        int got = new Solution().candy(copy);
        String shown = Arrays.toString(ratings);
        if (shown.length() > 200) shown = shown.substring(0, 200) + "...";
        if (got != want) throw new AssertionError(shown + ": expected " + want + " but got " + got);
        if (!Arrays.equals(copy, ratings)) throw new AssertionError("the ratings were changed: " + shown);
        cases++;
    }

    static void check(long want, int... ratings) {
        validate(ratings);
        if (byRuns(ratings) != want) throw new IllegalStateException("bad expected value " + want);
        check(ratings, want);
    }

    static void refuse(long want, int... ratings) {
        try {
            check(want, ratings);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(ratings));
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("raiseOnce")) maxSize = 5_000;
        refuse(0);
        refuse(1, -1);
        refuse(1, 50_001);
        refuse(4, 1, 0, 2);                              // a wrong expected value

        // Examples, dry runs, edge cases and mistakes on the page
        check(5, 1, 0, 2);
        check(4, 1, 2, 2);
        check(14, 1, 3, 4, 3, 2, 1, 1);
        check(1, 7);
        check(4, 5, 5, 5, 5);
        check(10, 1, 2, 3, 4);
        check(10, 4, 3, 2, 1);
        check(7, 1, 2, 3, 1);
        check(7, 3, 2, 1, 1);
        check(7, 1, 3, 2, 1);
        check(4, 1, 3, 1);
        check(9, 1, 2, 3, 2, 1);
        check(12, 1, 2, 3, 3, 2, 1);
        check(6, 0, 50_000, 0, 50_000);
        check(13, 1, 3, 4, 3, 2, 1);
        check(9, 0, 50_000, 0, 50_000, 0, 50_000);
        check(3, 2, 1);

        // The largest sizes: falling, rising, level, one mountain, steps, random
        for (int n : new int[] {5_000, 50_000}) {
            int[] down = new int[n], up = new int[n], hill = new int[n];
            for (int i = 0; i < n; i++) {
                down[i] = n - i;
                up[i] = i;
                hill[i] = Math.min(i, 2 * (n - i));
            }
            check((long) n * (n + 1) / 2, down);
            check((long) n * (n + 1) / 2, up);
            check(byRuns(hill), hill);
            check(n, new int[n]);
            Random random = new Random(n);
            for (int range : new int[] {2, 3, 50, 50_001}) {
                int[] r = new int[n];
                for (int i = 0; i < n; i++) r[i] = random.nextInt(range);
                check(byRuns(r), r);
            }
        }

        // Every line of up to 5 children with ratings 0..3 (compared with the brute force)
        for (int n = 1; n <= 5; n++) {
            for (int code = 0; code < 1 << 2 * n; code++) {
                int[] r = new int[n];
                for (int i = 0; i < n; i++) r[i] = code >> 2 * i & 3;
                check(byRuns(r), r);
            }
        }
        // Random slopes of random length
        Random random = new Random(135);
        for (int t = 0; t < 4_000; t++) {
            int n = 1 + random.nextInt(30);
            int[] r = new int[n];
            r[0] = 100;
            int step = 1;
            for (int i = 1; i < n; i++) {
                if (random.nextInt(4) == 0) step = random.nextInt(3) - 1;
                r[i] = r[i - 1] + step;
            }
            check(byRuns(r), r);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
