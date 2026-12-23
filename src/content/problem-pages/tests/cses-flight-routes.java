import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Flight Routes page (run by `npm run problems:verify`).
 * Expected prices for small networks: a table with the number of routes of every exact price to every
 * city. For large networks they follow from the construction.
 * Slow rungs: the list of all routes (method "listRoutes") gets only networks where the table counts at
 * most 20,000 started routes. The rounds (method "emptyLists") skip more than 300 cities.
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

    static long started;     // routes from city 1 to anywhere that are not dearer than the k-th answer

    /** The k smallest prices, from count[p][v] = number of routes to v with price exactly p. */
    static String brute(int n, int[][] flights, int k) {
        int limit = 0;
        for (int[] e : flights) limit = Math.max(limit, e[2]);
        limit *= n * (k + 1);
        long[][] count = new long[limit + 1][n + 1];
        count[0][1] = 1;
        StringBuilder want = new StringBuilder();
        int found = 0;
        started = 0;
        for (int p = 0; p <= limit; p++) {
            for (int[] e : flights) {
                if (p >= e[2]) count[p][e[1]] = Math.min(1_000_000, count[p][e[1]] + count[p - e[2]][e[0]]);
            }
            for (int v = 1; v <= n; v++) started += count[p][v];
            for (long i = 0; i < count[p][n] && found < k; i++, found++) want.append(p).append(' ');
            if (found == k) return want.toString().trim();
        }
        throw new IllegalStateException("fewer than k routes");
    }

    static void check(int n, int[][] flights, int k, String want) throws Exception {
        validate(n, flights, 2);
        if (k < 1 || k > 10) throw new IllegalStateException("bad k: " + k);
        boolean small = n <= 12 && flights[0][2] <= 100;
        if (small && !brute(n, flights, k).equals(want)) throw new IllegalStateException("the test is wrong");
        if (has("listRoutes") && (!small || started > 20_000)) return;
        if (has("emptyLists") && n > 300) return;
        compare(text(n + " " + flights.length + " " + k, flights), want);
    }

    /** "first", and then "rest" until there are k prices. */
    static String prices(long first, long rest, int k) {
        return first + (" " + rest).repeat(k - 1);
    }

    public static void main(String[] args) throws Exception {
        refuse(() -> check(1, new int[][] {{1, 1, 1}}, 1, "0"));
        refuse(() -> check(2, new int[][] {{1, 2, 1}}, 2, "1 1"));
        refuse(() -> check(2, new int[][] {{1, 2, 1}}, 0, ""));
        refuse(() -> check(2, new int[][] {{1, 1, 1}}, 1, "1"));
        refuse(() -> check(2, new int[][] {{1, 2, 1}}, 1, "2"));

        // Examples, dry runs and edge cases on the page
        check(4, new int[][] {{1, 2, 1}, {1, 3, 3}, {2, 3, 2}, {2, 4, 6}, {3, 2, 8}, {3, 4, 1}}, 3, "4 4 7");
        check(4, new int[][] {{1, 2, 1}, {2, 3, 1}, {3, 2, 1}, {2, 4, 3}, {3, 4, 4}}, 3, "4 6 6");
        check(2, new int[][] {{1, 2, 5}}, 1, "5");
        check(2, new int[][] {{1, 2, 1}, {1, 2, 1}, {1, 2, 2}}, 3, "1 1 2");
        check(2, new int[][] {{1, 2, 3}, {2, 1, 4}}, 3, "3 10 17");
        check(2, new int[][] {{1, 2, 3}, {2, 2, 1}}, 4, "3 4 5 6");
        check(2, new int[][] {{1, 1, 2}, {1, 2, 5}}, 3, "5 7 9");
        check(4, new int[][] {{1, 3, 1}, {3, 1, 1}, {1, 4, 9}, {2, 4, 1}}, 2, "9 11");
        // A side loop of cheap flights that never leads to city n
        check(4, new int[][] {{1, 2, 1}, {2, 3, 1}, {3, 2, 1}, {3, 2, 1}, {1, 4, 30}}, 1, "30");

        Random random = new Random(1196);
        for (int t = 0; t < 1500; t++) {
            int n = 2 + random.nextInt(6), k = 1 + random.nextInt(10);
            int[][] flights = randomFlights(n, 1 + random.nextInt(2 * n), t % 3 == 0 ? 2 : 9, random);
            String want;
            try {
                want = brute(n, flights, k);
            } catch (IllegalStateException e) {
                continue;
            }
            check(n, flights, k, want);
        }
        // Each flight of a chain twice, for 1 and for 2: one route without a dearer flight, n - 1 with one
        for (int n : new int[] {300, 100_000}) {
            check(n, join(chain(n, 1), chain(n, 2)), 10, prices(n - 1, n, 10));
            check(n, join(chain(n, 1_000_000_000), chain(n, 1_000_000_000)), 10,
                    prices((n - 1) * 1_000_000_000L, (n - 1) * 1_000_000_000L, 10));
        }
        // Largest prices: the only choice is how often to fly back from n to 1
        StringBuilder want = new StringBuilder();
        for (int i = 0; i < 10; i++) want.append(99_999 * 1_000_000_000L + i * 100_000_000_000_000L).append(' ');
        check(100_000, join(chain(100_000, 1_000_000_000), f(100_000, 1, 1_000_000_000)), 10, want.toString().trim());
        System.out.println("PASS " + cases + " cases");
    }
}
