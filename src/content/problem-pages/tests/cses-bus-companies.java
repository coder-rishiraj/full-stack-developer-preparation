import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Bus Companies page (run by `npm run problems:verify`).
 * Expected prices for small inputs: rounds in which every company offers "cheapest of my cities + ticket"
 * to all its cities, until nothing changes. For large inputs they follow from the construction.
 * Slow rung: the program that connects all pairs of cities (method "addPairs") skips inputs with more than
 * 200,000 pairs.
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

    static String brute(int n, int[] ticket, int[][] cities) {
        long[] price = new long[n + 1];
        Arrays.fill(price, Long.MAX_VALUE / 4);
        price[1] = 0;
        for (boolean changed = true; changed; ) {
            changed = false;
            for (int c = 0; c < ticket.length; c++) {
                long low = Long.MAX_VALUE / 4;
                for (int v : cities[c]) low = Math.min(low, price[v]);
                for (int v : cities[c]) {
                    if (low + ticket[c] < price[v]) {
                        price[v] = low + ticket[c];
                        changed = true;
                    }
                }
            }
        }
        return line(price);
    }

    static String line(long[] price) {
        StringBuilder sb = new StringBuilder();
        for (int v = 1; v < price.length; v++) sb.append(price[v]).append(' ');
        return sb.toString().trim();
    }

    static void check(int n, int[] ticket, int[][] cities, String want) throws Exception {
        int m = ticket.length;
        if (n < 1 || n > 100_000 || m < 1 || m > 100_000 || cities.length != m) throw new IllegalStateException("bad size");
        long sum = 0, pairs = 0;
        int[] usedBy = new int[n + 1];
        for (int c = 0; c < m; c++) {
            int k = cities[c].length;
            if (k < 2 || k > n) throw new IllegalStateException("bad k: " + k);
            if (ticket[c] < 1 || ticket[c] > 1_000_000_000) throw new IllegalStateException("bad price");
            for (int v : cities[c]) {
                if (v < 1 || v > n) throw new IllegalStateException("no such city");
                if (usedBy[v] == c + 1) throw new IllegalStateException("city twice in one company");
                usedBy[v] = c + 1;
            }
            sum += k;
            pairs += (long) k * (k - 1);
        }
        if (sum > 200_000) throw new IllegalStateException("too many cities in all lists");
        if (n <= 300) {
            String real = brute(n, ticket, cities);
            if (!real.equals(want)) throw new IllegalStateException("the test is wrong, or a city cannot be reached");
            for (String p : real.split(" ")) if (Long.parseLong(p) >= Long.MAX_VALUE / 4) throw new IllegalStateException("no way");
        }
        if (has("addPairs") && pairs > 200_000) return;
        StringBuilder sb = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int c : ticket) sb.append(c).append(' ');
        sb.append('\n');
        for (int[] list : cities) {
            sb.append(list.length).append('\n');
            for (int v : list) sb.append(v).append(' ');
            sb.append('\n');
        }
        compare(sb.toString(), want);
    }

    public static void main(String[] args) throws Exception {
        refuse(() -> check(1, new int[] {1}, new int[][] {{1}}, "0"));
        refuse(() -> check(3, new int[] {1}, new int[][] {{1, 1, 2}}, "0 1 1"));
        refuse(() -> check(2, new int[] {0}, new int[][] {{1, 2}}, "0 0"));
        refuse(() -> check(3, new int[] {1}, new int[][] {{1, 2}}, brute(3, new int[] {1}, new int[][] {{1, 2}})));

        // Examples, dry runs and edge cases on the page
        check(5, new int[] {4, 3, 2}, new int[][] {{1, 4, 3}, {5, 1}, {2, 3, 4, 5}}, "0 5 4 4 3");
        check(6, new int[] {5, 2, 2, 1}, new int[][] {{1, 2, 3}, {1, 4}, {3, 4, 5}, {3, 6}}, "0 5 4 2 4 5");
        check(2, new int[] {7}, new int[][] {{2, 1}}, "0 7");
        check(3, new int[] {9, 2, 9}, new int[][] {{1, 2, 3}, {3, 2, 1}, {1, 3}}, "0 2 2");
        check(3, new int[] {10, 1, 1}, new int[][] {{1, 3}, {1, 2}, {2, 3}}, "0 1 2");
        check(3, new int[] {1_000_000_000, 1_000_000_000, 1_000_000_000}, new int[][] {{1, 2}, {2, 3}, {2, 3}},
                "0 1000000000 2000000000");

        Random random = new Random(3158);
        for (int t = 0; t < 4000; t++) {
            int n = 2 + random.nextInt(8), m = 1 + random.nextInt(8);
            int[] ticket = new int[m];
            int[][] cities = new int[m][];
            boolean[] seen = new boolean[n + 1];
            for (int c = 0; c < m; c++) {
                ticket[c] = 1 + random.nextInt(t % 3 == 0 ? 3 : 20);
                List<Integer> all = new ArrayList<>();
                for (int v = 1; v <= n; v++) all.add(v);
                java.util.Collections.shuffle(all, random);
                cities[c] = new int[2 + random.nextInt(Math.min(n - 1, 3))];
                for (int i = 0; i < cities[c].length; i++) cities[c][i] = all.get(i);
            }
            String want = brute(n, ticket, cities);
            boolean reached = true;
            for (String p : want.split(" ")) reached &= Long.parseLong(p) < Long.MAX_VALUE / 4;
            if (reached) check(n, ticket, cities, want);
        }
        // Chain of companies with two cities each, all tickets 10^9
        for (int n : new int[] {200, 100_000}) {
            int[] ticket = new int[n - 1];
            int[][] cities = new int[n - 1][];
            long[] price = new long[n + 1];
            Arrays.fill(ticket, 1_000_000_000);
            for (int i = 1; i < n; i++) {
                cities[i - 1] = new int[] {i + 1, i};
                price[i + 1] = i * 1_000_000_000L;
            }
            check(n, ticket, cities, line(price));
        }
        // Two companies that serve all 100,000 cities: 2 * 10^10 ordered pairs
        int n = 100_000;
        int[] all = new int[n];
        for (int i = 0; i < n; i++) all[i] = i + 1;
        check(n, new int[] {8, 5}, new int[][] {all, all}, "0" + " 5".repeat(n - 1));
        // City 1 in 99,999 companies: a star, and every heap entry is there from the start
        int[] ticket = new int[n - 1];
        int[][] cities = new int[n - 1][];
        long[] price = new long[n + 1];
        for (int v = 2; v <= n; v++) {
            ticket[v - 2] = 1_000_000 - 7 * v;
            cities[v - 2] = new int[] {v, 1};
            price[v] = ticket[v - 2];
        }
        check(n, ticket, cities, line(price));
        System.out.println("PASS " + cases + " cases");
    }
}
