import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Investigation page (run by `npm run problems:verify`).
 * Expected answers for up to 300 cities: price and number of the cheapest routes with exactly 0, 1, 2, ...
 * flights. For large networks they follow from the construction.
 * Slow rung: the search over all routes (method "extend") gets at most 9 cities and 25 flights, or a chain
 * of at most 1,000 cities, because it calls itself once per city on the route.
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

    /** Exactly d flights, for d = 0, 1, ..., n - 1: cheapest price and number of routes. */
    static String brute(int n, int[][] flights) {
        long none = Long.MAX_VALUE / 4;
        long[] price = new long[n + 1], ways = new long[n + 1];
        Arrays.fill(price, none);
        price[1] = 0;
        ways[1] = 1;
        long best = none, count = 0;
        int fewest = 0, most = 0;
        for (int d = 0; d < n; d++) {
            if (price[n] < best) {
                best = price[n];
                count = 0;
                fewest = d;
            }
            if (price[n] == best && best < none) {
                count = (count + ways[n]) % 1_000_000_007;
                most = d;
            }
            long[] price2 = new long[n + 1], ways2 = new long[n + 1];
            Arrays.fill(price2, none);
            for (int[] e : flights) {
                if (price[e[0]] < none) price2[e[1]] = Math.min(price2[e[1]], price[e[0]] + e[2]);
            }
            for (int[] e : flights) {
                if (price[e[0]] < none && price[e[0]] + e[2] == price2[e[1]]) {
                    ways2[e[1]] = (ways2[e[1]] + ways[e[0]]) % 1_000_000_007;
                }
            }
            price = price2;
            ways = ways2;
        }
        return best + " " + count + " " + fewest + " " + most;
    }

    static void check(int n, int[][] flights, String want) throws Exception {
        validate(n, flights, 1);
        if (n <= 300 && !brute(n, flights).equals(want)) throw new IllegalStateException("the test is wrong");
        if (has("extend") && (n > 9 || flights.length > 25) && (n > 1000 || flights.length >= n)) return;
        compare(text(n + " " + flights.length, flights), want);
    }

    public static void main(String[] args) throws Exception {
        refuse(() -> check(0, new int[][] {{1, 1, 1}}, "0 1 0 0"));
        refuse(() -> check(3, new int[][] {{1, 2, 1}}, "1 1 1 1"));
        refuse(() -> check(2, new int[][] {{1, 2, 0}}, "0 1 1 1"));
        refuse(() -> check(2, new int[][] {{1, 2, 1}}, "1 2 1 1"));

        // Examples, dry runs and edge cases on the page
        check(4, new int[][] {{1, 4, 5}, {1, 2, 4}, {2, 4, 5}, {1, 3, 2}, {3, 4, 3}}, "5 2 1 2");
        check(5, new int[][] {{1, 2, 2}, {1, 3, 5}, {2, 3, 2}, {2, 4, 3}, {3, 4, 1}, {3, 5, 3}, {4, 5, 2}}, "7 3 3 4");
        check(1, new int[][] {{1, 1, 1}}, "0 1 0 0");
        check(2, new int[][] {{1, 2, 3}}, "3 1 1 1");
        check(2, new int[][] {{1, 2, 3}, {1, 2, 3}, {1, 2, 4}}, "3 2 1 1");
        check(3, new int[][] {{1, 2, 1}, {2, 1, 1}, {2, 2, 1}, {2, 3, 1}, {3, 2, 1}}, "2 1 2 2");
        check(4, new int[][] {{1, 4, 2}, {1, 3, 1}, {2, 4, 1}}, "2 1 1 1");
        check(3, new int[][] {{1, 2, 1_000_000_000}, {2, 3, 1_000_000_000}}, "2000000000 1 2 2");

        Random random = new Random(1202);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(8);
            int[][] flights = randomFlights(n, 1 + random.nextInt(3 * n), 1 + t % 5, random);
            if (reachable(n, flights)[n]) check(n, flights, brute(n, flights));
        }
        // Doubled flights: 2^(n-1) routes, more than the modulus
        for (int n : new int[] {30, 31, 32, 200}) check(n, join(chain(n, 7), chain(n, 7)), brute(n, join(chain(n, 7), chain(n, 7))));
        for (int n : new int[] {1000, 100_000}) {
            check(n, chain(n, 1_000_000_000), (n - 1) * 1_000_000_000L + " 1 " + (n - 1) + " " + (n - 1));
        }
        int n = 100_000;
        long power = 1;
        for (int i = 1; i < n; i++) power = power * 2 % 1_000_000_007;
        check(n, join(chain(n, 5), chain(n, 5)), (n - 1) * 5L + " " + power + " " + (n - 1) + " " + (n - 1));
        // i -> i+1 for 1 and i -> i+2 for 2: Fibonacci many routes, all for the price n - 1
        int[][] skip = join(chain(n, 1), new int[n - 2][]);
        for (int i = 1; i < n - 1; i++) skip[n - 2 + i] = f(i, i + 2, 2);
        long a = 1, b = 1;
        for (int i = 3; i <= n; i++) {
            long c = (a + b) % 1_000_000_007;
            a = b;
            b = c;
        }
        check(n, skip, (n - 1) + " " + b + " " + n / 2 + " " + (n - 1));
        System.out.println("PASS " + cases + " cases");
    }
}
