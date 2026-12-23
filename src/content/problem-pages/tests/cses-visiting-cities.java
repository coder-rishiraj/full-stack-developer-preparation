import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Visiting Cities page (run by `npm run problems:verify`).
 * Expected cities for small networks: what all cheapest routes, listed one by one, have in common. For
 * large networks they follow from the construction.
 * Slow rung: one search per closed city (method "cheapestWithout") skips more than 1,000 cities.
 * The counting rung works modulo two random primes. It can be wrong in theory, with a tiny chance. The
 * network "trap" fools every program that counts modulo 10^9 + 7, modulo 998,244,353, or modulo both.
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

    static long best;
    static int[] seenOn;      // on how many of the cheapest routes is each city?
    static int routes;

    static void walk(int u, int n, long paid, int[][] flights, int[] on) {
        on[u]++;
        if (u == n) {
            if (paid < best) {
                best = paid;
                routes = 0;
                Arrays.fill(seenOn, 0);
            }
            if (paid == best) {
                routes++;
                for (int v = 1; v <= n; v++) seenOn[v] += on[v];
            }
        } else {
            for (int[] e : flights) if (e[0] == u && on[e[1]] == 0) walk(e[1], n, paid + e[2], flights, on);
        }
        on[u]--;
    }

    static String brute(int n, int[][] flights) {
        best = Long.MAX_VALUE;
        seenOn = new int[n + 1];
        walk(1, n, 0, flights, new int[n + 1]);
        StringBuilder sb = new StringBuilder();
        int k = 0;
        for (int v = 1; v <= n; v++) {
            if (seenOn[v] == routes) {
                sb.append(' ').append(v);
                k++;
            }
        }
        return k + sb.toString();
    }

    static void check(int n, int[][] flights, String want) throws Exception {
        validate(n, flights, 1);
        if (n <= 8 && !brute(n, flights).equals(want)) throw new IllegalStateException("the test is wrong");
        if (has("cheapestWithout") && n > 1000) return;
        compare(text(n + " " + flights.length, flights), want);
    }

    /**
     * Cities 1..62: two equal flights from each city i to i + 1, so 2^(i-1) routes to city i. For every
     * bit of 1,000,000,007 * 998,244,353 one of these cities has a flight to the end. City 63 is on one
     * more route. All routes have the same price, and the number of routes without city 63 is that product.
     */
    static int[][] trap() {
        long product = 1_000_000_007L * 998_244_353L;
        int[][] flights = {f(1, 63, 1), f(63, 64, 62)};
        for (int i = 1; i <= 60; i++) {
            if (i < 60) flights = join(flights, f(i, i + 1, 1), f(i, i + 1, 1));
            if ((product >> (i - 1) & 1) == 1) flights = join(flights, f(i, 64, 64 - i));
        }
        if (product >> 60 != 0) throw new IllegalStateException("too few cities");
        return flights;
    }

    static String all(int n) {
        StringBuilder sb = new StringBuilder().append(n);
        for (int v = 1; v <= n; v++) sb.append(' ').append(v);
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        refuse(() -> check(0, new int[][] {{1, 1, 1}}, "1 1"));
        refuse(() -> check(3, new int[][] {{1, 2, 1}}, "2 1 3"));
        refuse(() -> check(2, new int[][] {{1, 2, 0}}, "2 1 2"));
        refuse(() -> check(3, new int[][] {{1, 2, 1}, {2, 3, 1}}, "2 1 3"));

        // Examples, dry runs and edge cases on the page
        check(5, new int[][] {{1, 2, 3}, {1, 3, 4}, {2, 3, 1}, {2, 4, 5}, {3, 4, 1}, {4, 5, 8}}, "4 1 3 4 5");
        check(7, new int[][] {{1, 2, 1}, {1, 3, 1}, {2, 5, 2}, {3, 5, 2}, {5, 4, 1}, {4, 7, 2}, {5, 7, 3}, {2, 6, 4}},
                "3 1 5 7");
        check(1, new int[][] {{1, 1, 1}}, "1 1");
        check(2, new int[][] {{1, 2, 3}, {1, 2, 3}}, "2 1 2");
        check(4, new int[][] {{1, 2, 1}, {1, 3, 1}, {2, 4, 1}, {3, 4, 1}}, "2 1 4");
        check(4, new int[][] {{1, 3, 1}, {3, 2, 1}, {2, 4, 1}}, "4 1 2 3 4");
        check(4, new int[][] {{1, 2, 1}, {2, 4, 1}, {1, 3, 1}, {1, 3, 1}}, "3 1 2 4");
        check(4, new int[][] {{1, 2, 1}, {2, 4, 1}, {4, 3, 1}, {3, 4, 1}, {4, 1, 1}}, "3 1 2 4");
        check(5, new int[][] {{1, 2, 1}, {2, 5, 5}, {1, 3, 1}, {1, 4, 1}, {3, 5, 5}, {4, 5, 5}}, "2 1 5");

        Random random = new Random(1203);
        for (int t = 0; t < 4000; t++) {
            int n = 1 + random.nextInt(8);
            int[][] flights = randomFlights(n, 1 + random.nextInt(3 * n), 1 + t % 5, random);
            if (reachable(n, flights)[n]) check(n, flights, brute(n, flights));
        }
        // The trap for counting modulo well-known primes
        check(64, trap(), "2 1 64");

        for (int n : new int[] {200, 100_000}) {
            check(n, chain(n, 1_000_000_000), all(n));
            check(n, join(chain(n, 1), chain(n, 1)), all(n));
            check(n, join(chain(n, 1), f(1, n, n - 1)), "2 1 " + n);
        }
        // Largest input: diamonds 1 -> {2, 3} -> 4 -> {5, 6} -> 7 ...: only the tips are certain
        int n = 99_999 + 1;
        int[][] diamonds = new int[4 * (n - 1) / 3][];
        StringBuilder want = new StringBuilder().append((n - 1) / 3 + 1).append(" 1");
        int k = 0;
        for (int v = 1; v < n; v += 3) {
            diamonds[k++] = f(v, v + 1, 1);
            diamonds[k++] = f(v, v + 2, 2);
            diamonds[k++] = f(v + 1, v + 3, 2);
            diamonds[k++] = f(v + 2, v + 3, 1);
            want.append(' ').append(v + 3);
        }
        check(n, diamonds, want.toString());
        System.out.println("PASS " + cases + " cases");
    }
}
