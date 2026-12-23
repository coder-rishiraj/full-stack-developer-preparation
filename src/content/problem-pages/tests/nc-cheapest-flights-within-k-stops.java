import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Cheapest Flights Within K Stops page (run by `npm run problems:verify`).
 * Expected prices come from a full table "cheapest price from i to j with exactly f flights".
 * Slow rung: the program that tries all routes (method "tryRoutes") gets at most 9 cities or at most 3 flights.
 */
class Tests {
    static final int NONE = 1_000_000_000;
    static int cases = 0;
    static boolean slow;

    static void validate(int n, int[][] flights, int src, int dst, int k) {
        if (n < 2 || n > 100) throw new IllegalStateException("bad n: " + n);
        if (flights.length > n * (n - 1) / 2) throw new IllegalStateException("too many flights");
        if (src < 0 || src >= n || dst < 0 || dst >= n || src == dst) throw new IllegalStateException("bad src or dst");
        if (k < 0 || k >= n) throw new IllegalStateException("bad k: " + k);
        boolean[][] used = new boolean[n][n];
        for (int[] f : flights) {
            if (f.length != 3 || f[0] < 0 || f[0] >= n || f[1] < 0 || f[1] >= n || f[0] == f[1]) throw new IllegalStateException("bad flight");
            if (f[2] < 1 || f[2] > 10_000) throw new IllegalStateException("bad price: " + f[2]);
            if (used[f[0]][f[1]]) throw new IllegalStateException("two flights between the same cities");
            used[f[0]][f[1]] = true;
        }
    }

    /** price[i] = cheapest way from i to dst with exactly f flights, for f = 0, 1, …, k + 1. */
    static int reference(int n, int[][] flights, int src, int dst, int k) {
        int[][] direct = new int[n][n];
        for (int[] row : direct) Arrays.fill(row, NONE);
        for (int[] f : flights) direct[f[0]][f[1]] = f[2];
        int[] price = new int[n];
        Arrays.fill(price, NONE);
        price[dst] = 0;
        int best = NONE;
        for (int f = 1; f <= k + 1; f++) {
            int[] longer = new int[n];
            for (int i = 0; i < n; i++) {
                longer[i] = NONE;
                for (int j = 0; j < n; j++) longer[i] = Math.min(longer[i], direct[i][j] + price[j]);
            }
            price = longer;
            best = Math.min(best, price[src]);
        }
        return best == NONE ? -1 : best;
    }

    static void check(int n, int[][] flights, int src, int dst, int k, int expected) {
        validate(n, flights, src, dst, k);
        if (reference(n, flights, src, dst, k) != expected) throw new IllegalStateException("wrong expected value " + expected);
        if (slow && n > 9 && k > 2) return;
        int[][] copy = new int[flights.length][];
        for (int i = 0; i < copy.length; i++) copy[i] = flights[i].clone();
        int got = new Solution().findCheapestPrice(n, copy, src, dst, k);
        if (got != expected) {
            String input = n > 9 ? n + " cities" : Arrays.deepToString(flights);
            throw new AssertionError(input + ", " + src + " to " + dst + ", k = " + k + ": expected " + expected + " but got " + got);
        }
        if (!Arrays.deepEquals(copy, flights)) throw new AssertionError("the flights were changed");
        cases++;
    }

    static void refuse(int n, int[][] flights, int src, int dst, int k, int expected) {
        try {
            check(n, flights, src, dst, k, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("tryRoutes")) slow = true;
        }
        refuse(1, new int[][] {}, 0, 0, 0, 0);
        refuse(3, new int[][] {{0, 1, 5}}, 1, 1, 0, 0);
        refuse(3, new int[][] {{0, 1, 5}}, 0, 1, 3, 5);
        refuse(3, new int[][] {{0, 1, 0}}, 0, 1, 1, 0);
        refuse(3, new int[][] {{0, 1, 5}, {0, 1, 6}}, 0, 1, 1, 5);
        refuse(3, new int[][] {{0, 1, 5}}, 0, 1, 1, 6);

        int[][] one = {{0, 1, 100}, {1, 2, 100}, {2, 0, 100}, {1, 3, 600}, {2, 3, 200}};
        int[][] two = {{0, 1, 100}, {1, 2, 100}, {0, 2, 500}};
        int[][] four = {{0, 1, 100}, {1, 2, 100}, {2, 3, 100}, {0, 2, 500}, {3, 4, 100}, {2, 4, 300}};
        check(4, one, 0, 3, 1, 700);
        check(4, one, 0, 3, 2, 400);
        check(3, two, 0, 2, 1, 200);
        check(3, two, 0, 2, 0, 500);
        check(5, four, 0, 4, 0, -1);
        check(5, four, 0, 4, 1, 800);
        check(5, four, 0, 4, 2, 500);
        check(5, four, 0, 4, 3, 400);
        check(5, four, 0, 4, 4, 400);
        check(2, new int[][] {}, 0, 1, 0, -1);
        check(2, new int[][] {{1, 0, 5}}, 0, 1, 1, -1);
        check(3, new int[][] {{0, 1, 1}, {1, 0, 1}, {1, 2, 1}}, 0, 2, 2, 2);

        Random random = new Random(787);
        for (int t = 0; t < 20_000; t++) {
            int n = 2 + random.nextInt(6), max = n * (n - 1) / 2, top = t % 2 == 0 ? 10 : 10_000;
            boolean[][] used = new boolean[n][n];
            int[][] flights = new int[random.nextInt(max + 1)][];
            for (int i = 0; i < flights.length; i++) {
                int a = random.nextInt(n), b = random.nextInt(n);
                while (a == b || used[a][b]) {
                    a = random.nextInt(n);
                    b = random.nextInt(n);
                }
                used[a][b] = true;
                flights[i] = new int[] {a, b, 1 + random.nextInt(top)};
            }
            int src = random.nextInt(n), dst = (src + 1 + random.nextInt(n - 1)) % n, k = random.nextInt(n);
            check(n, flights, src, dst, k, reference(n, flights, src, dst, k));
        }

        // 100 cities with all 4,950 flights to larger numbers. Longer flights cost more than their parts.
        int n = 100, m = 0;
        int[][] all = new int[n * (n - 1) / 2][], chain = new int[n - 1][];
        for (int i = n - 2; i >= 0; i--) {
            for (int j = i + 1; j < n; j++) all[m++] = new int[] {i, j, (j - i) * (j - i)};
            chain[i] = new int[] {i, i + 1, 10_000};
        }
        for (int k = 0; k < n; k++) check(n, all, 0, n - 1, k, reference(n, all, 0, n - 1, k));
        check(n, chain, 0, n - 1, 98, 990_000);                 // the largest price of all
        check(n, chain, 0, n - 1, 97, -1);
        System.out.println("PASS " + cases + " cases");
    }
}
