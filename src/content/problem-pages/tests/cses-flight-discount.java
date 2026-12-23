import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Flight Discount page (run by `npm run problems:verify`).
 * The expected price comes from a table over (number of flights, city, coupon used) for small networks
 * and from the construction for large ones.
 * Slow rung: one search per flight (method "cheapestWith") skips networks with more than 2,000 flights.
 */
class Tests {
    static int cases = 0;

    static String run(String input) throws Exception {
        InputStream oldIn = System.in;
        PrintStream oldOut = System.out;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.US_ASCII)));
            System.setOut(new PrintStream(buf, true, "US-ASCII"));
            Main.main(new String[0]);
        } finally {
            System.setIn(oldIn);
            System.setOut(oldOut);
        }
        return String.join(" ", buf.toString("US-ASCII").trim().split("\\s+"));
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static String cut(String s) {
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    static void compare(String input, String want) throws Exception {
        String got = run(input);
        if (!got.equals(want)) throw new AssertionError(cut(input) + "got " + cut(got) + ", expected " + cut(want));
        cases++;
    }

    static int[] f(int a, int b, int c) {
        return new int[] {a, b, c};
    }

    static String text(String first, int[][] flights) {
        StringBuilder sb = new StringBuilder(first).append('\n');
        for (int[] e : flights) sb.append(e[0]).append(' ').append(e[1]).append(' ').append(e[2]).append('\n');
        return sb.toString();
    }

    /** Which cities can be reached from city 1? */
    static boolean[] reachable(int n, int[][] flights) {
        int[] first = new int[n + 1], next = new int[flights.length + 1], stack = new int[n + 1];
        for (int i = 0; i < flights.length; i++) {
            next[i + 1] = first[flights[i][0]];
            first[flights[i][0]] = i + 1;
        }
        boolean[] seen = new boolean[n + 1];
        seen[1] = true;
        int size = 0;
        stack[size++] = 1;
        while (size > 0) {
            for (int i = first[stack[--size]]; i != 0; i = next[i]) {
                int v = flights[i - 1][1];
                if (!seen[v]) {
                    seen[v] = true;
                    stack[size++] = v;
                }
            }
        }
        return seen;
    }

    static void validate(int n, int[][] flights, int smallestN) {
        if (n < smallestN || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (flights.length < 1 || flights.length > 200_000) throw new IllegalStateException("bad m");
        for (int[] e : flights) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("no such city");
            if (e[2] < 1 || e[2] > 1_000_000_000) throw new IllegalStateException("bad price: " + e[2]);
        }
        if (!reachable(n, flights)[n]) throw new IllegalStateException("no route to the last city");
    }

    static int[][] randomFlights(int n, int m, int maxPrice, Random random) {
        int[][] flights = new int[m][];
        for (int i = 0; i < m; i++) {
            flights[i] = f(1 + random.nextInt(n), 1 + random.nextInt(n), 1 + random.nextInt(maxPrice));
        }
        return flights;
    }

    /** 1 -> 2 -> ... -> n, every flight for the same price. */
    static int[][] chain(int n, int price) {
        int[][] flights = new int[n - 1][];
        for (int i = 1; i < n; i++) flights[i - 1] = f(i, i + 1, price);
        return flights;
    }

    static int[][] join(int[][] a, int[]... b) {
        int[][] all = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, all, a.length, b.length);
        return all;
    }

    static void refuse(ThrowingCheck c) throws Exception {
        try {
            c.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    interface ThrowingCheck {
        void run() throws Exception;
    }

    /** Cheapest price with at most n flights: repeated rounds over all flights, once per coupon state. */
    static long brute(int n, int[][] flights) {
        long none = Long.MAX_VALUE / 4;
        long[][] now = new long[2][n + 1];
        for (long[] row : now) Arrays.fill(row, none);
        now[0][1] = 0;
        long best = none;
        for (int round = 0; round < 2 * n; round++) {
            long[][] later = {now[0].clone(), now[1].clone()};
            for (int[] e : flights) {
                later[0][e[1]] = Math.min(later[0][e[1]], now[0][e[0]] + e[2]);
                later[1][e[1]] = Math.min(later[1][e[1]], now[1][e[0]] + e[2]);
                later[1][e[1]] = Math.min(later[1][e[1]], now[0][e[0]] + e[2] / 2);
            }
            now = later;
            best = Math.min(best, Math.min(now[0][n], now[1][n]));
        }
        return best;
    }

    static void check(int n, int[][] flights, long want) throws Exception {
        validate(n, flights, 2);
        if (n <= 50 && brute(n, flights) != want) throw new IllegalStateException("the test is wrong");
        if (has("cheapestWith") && flights.length > 2000) return;
        compare(text(n + " " + flights.length, flights), "" + want);
    }

    public static void main(String[] args) throws Exception {
        refuse(() -> check(1, new int[][] {{1, 1, 1}}, 0));
        refuse(() -> check(3, new int[0][], 0));
        refuse(() -> check(3, new int[][] {{1, 2, 5}}, 2));
        refuse(() -> check(2, new int[][] {{1, 2, 0}}, 0));
        refuse(() -> check(2, new int[][] {{1, 3, 1}}, 0));
        refuse(() -> check(2, new int[][] {{1, 2, 5}}, 3));

        // Examples, dry runs and edge cases on the page
        check(3, new int[][] {{1, 2, 3}, {2, 3, 1}, {1, 3, 7}, {2, 1, 5}}, 2);
        check(4, new int[][] {{1, 2, 4}, {2, 4, 4}, {1, 3, 1}, {3, 4, 9}, {2, 3, 1}}, 5);
        check(2, new int[][] {{1, 2, 1}}, 0);
        check(2, new int[][] {{1, 2, 7}}, 3);
        check(2, new int[][] {{1, 2, 9}, {1, 2, 4}, {1, 1, 1}}, 2);
        check(3, new int[][] {{1, 2, 3}, {2, 3, 3}, {1, 3, 9}}, 4);
        check(4, new int[][] {{1, 4, 6}, {2, 4, 1}, {1, 3, 1}}, 3);
        check(3, new int[][] {{1, 2, 1_000_000_000}, {2, 3, 1_000_000_000}, {1, 2, 1_000_000_000}}, 1_500_000_000L);

        Random random = new Random(32);
        for (int t = 0; t < 3000; t++) {
            int n = 2 + random.nextInt(8);
            int[][] flights = randomFlights(n, 1 + random.nextInt(3 * n), t % 3 == 0 ? 3 : 30, random);
            if (reachable(n, flights)[n]) check(n, flights, brute(n, flights));
        }
        for (int n : new int[] {300, 100_000}) {
            check(n, chain(n, 1_000_000_000), (n - 1) * 1_000_000_000L - 500_000_000L);
            check(n, join(chain(n, 1_000_000_000), f(1, n, 1_000_000_000)), 500_000_000L);
        }
        // Largest input: a chain with each flight twice; the second one is one unit dearer
        int[][] twice = new int[199_998][];
        for (int i = 1; i < 100_000; i++) {
            twice[2 * i - 2] = f(i, i + 1, 100);
            twice[2 * i - 1] = f(i, i + 1, 101);
        }
        check(100_000, twice, 99_999 * 100L - 50);
        // Every city is improved many times before it is final: i -> j costs 3(j - i) - 1 for close j
        int n = 40_000, k = 0;
        int[][] close = new int[5 * n - 15][];
        for (int i = 1; i <= n; i++) for (int j = i + 5; j > i; j--) if (j <= n) close[k++] = f(i, j, 3 * (j - i) + 1);
        // 39,999 = 7,999 * 5 + 4: price 3 * 39,999 + 8,000 flights; the coupon saves half of a flight of 16
        check(n, close, 3 * 39_999L + 8000 - 8);
        System.out.println("PASS " + cases + " cases");
    }
}
