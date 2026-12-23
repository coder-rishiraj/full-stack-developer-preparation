import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Hamiltonian Flights page (run by `npm run problems:verify`).
 * Up to 7 cities, the reference tries every order of the middle cities and multiplies the numbers of flights.
 * Up to 13 cities it walks backwards from city n, layer by layer, with a map from (set, city) to a count.
 * Maps with 20 cities are built so that the answer is a product that can be worked out directly.
 * Slow rung: "travel" (Approach 1) follows every route, so it only gets maps with at most 9 cities.
 */
class Tests {
    static final long MOD = 1_000_000_007L;
    static int cases = 0;
    static int largest = 20;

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
        return buf.toString("US-ASCII");
    }

    static long orders(int[][] f, int city, int visited, long product) {
        int n = f.length;
        if (Integer.bitCount(visited) == n - 1) return product * f[city][n - 1] % MOD;
        long sum = 0;
        for (int next = 1; next < n - 1; next++) {
            if ((visited & (1 << next)) == 0) sum += orders(f, next, visited | (1 << next), product * f[city][next] % MOD);
        }
        return sum % MOD;
    }

    static long backwards(int[][] f) {
        int n = f.length;
        Map<Integer, Long> layer = new HashMap<>();         // key: set * 32 + city; the set is still to visit
        layer.put(((1 << (n - 1)) - 1) * 32 + n - 1, 1L);
        for (int step = 1; step < n; step++) {
            Map<Integer, Long> after = new HashMap<>();
            for (Map.Entry<Integer, Long> e : layer.entrySet()) {
                int left = e.getKey() / 32, city = e.getKey() % 32;
                for (int from = 0; from < n - 1; from++) {
                    if ((left >> from & 1) == 0 || f[from][city] == 0) continue;
                    if (from == 0 && left != 1) continue;   // city 1 must be the first one
                    after.merge((left - (1 << from)) * 32 + from, e.getValue() * f[from][city] % MOD, (a, b) -> (a + b) % MOD);
                }
            }
            layer = after;
        }
        long sum = 0;
        for (long v : layer.values()) sum += v;
        return sum % MOD;
    }

    /** Runs the program on a list of flights (city numbers from 1). */
    static void check(int n, List<int[]> flights, long want) throws Exception {
        int m = flights.size();
        if (n < 2 || n > 20 || m < 1 || m > n * n) throw new IllegalStateException("bad size " + n + " " + m);
        int[][] f = new int[n][n];
        StringBuilder in = new StringBuilder(n + " " + m + "\n");
        for (int[] e : flights) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("bad city");
            f[e[0] - 1][e[1] - 1]++;
            in.append(e[0]).append(' ').append(e[1]).append('\n');
        }
        if (n <= 7 && orders(f, 0, 1, 1) != want) throw new IllegalStateException("wrong answer " + want);
        if (n <= 13 && backwards(f) != want) throw new IllegalStateException("wrong answer " + want);
        if (n > largest) return;
        String got = run(in.toString()).trim();
        if (!got.equals("" + want)) throw new AssertionError(in + "expected " + want + " but got " + got);
        cases++;
    }

    static void expect(int n, long want, int... pairs) throws Exception {
        List<int[]> flights = new ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) flights.add(new int[] {pairs[i], pairs[i + 1]});
        check(n, flights, want);
    }

    static void refuse(int n, long want, int... pairs) throws Exception {
        try {
            expect(n, want, pairs);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: n = " + n);
    }

    static List<int[]> all(int n, boolean loops) {
        List<int[]> flights = new ArrayList<>();
        for (int a = 1; a <= n; a++) for (int b = 1; b <= n; b++) if (loops || a != b) flights.add(new int[] {a, b});
        return flights;
    }

    static long factorial(int k) {
        long r = 1;
        for (int i = 2; i <= k; i++) r = r * i % MOD;
        return r;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("travel")) largest = 9;
        refuse(1, 1, 1, 1);
        refuse(2, 0);
        refuse(2, 0, 1, 3);
        refuse(2, 5, 1, 2, 1, 2, 1, 2, 1, 2, 1, 2);
        refuse(2, 2, 1, 2);

        expect(4, 2, 1, 2, 1, 3, 2, 3, 3, 2, 2, 4, 3, 4);   // the CSES example
        expect(5, 4, 1, 2, 1, 3, 2, 3, 2, 3, 3, 2, 2, 4, 3, 4, 4, 3, 4, 5, 3, 5); // Example 2
        // Edge cases
        expect(2, 1, 1, 2);
        expect(2, 2, 1, 2, 1, 2);                           // an official CSES test
        expect(2, 3, 1, 2, 1, 2, 1, 2);                     // an official CSES test
        expect(2, 0, 2, 1);
        expect(2, 1, 1, 1, 1, 2, 2, 1, 2, 2);
        expect(3, 0, 1, 3, 2, 2, 3, 1, 2, 1);
        expect(3, 1, 1, 2, 2, 2, 2, 3);
        expect(3, 0, 1, 3);
        // A flight between any two cities: (n - 2)! routes, with and without flights from a city to itself
        for (int n = 2; n <= 20; n++) check(n, all(n, n % 2 == 0), factorial(n - 2));

        Random random = new Random(1690);
        for (int t = 0; t < 500; t++) {
            int n = 2 + random.nextInt(t < 400 ? 6 : 12), m = 1 + random.nextInt(n * n);
            if (random.nextBoolean()) m = Math.max(m, n * n / 2);
            List<int[]> flights = new ArrayList<>();
            int[][] f = new int[n][n];
            for (int i = 0; i < m; i++) {
                int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
                flights.add(new int[] {a, b});
                f[a - 1][b - 1]++;
            }
            check(n, flights, backwards(f));
        }
        // Many equal flights, large counts: a product overflows an int
        List<int[]> flights = all(15, false);
        for (int i = 0; i < 4; i++) flights.add(new int[] {14, 15});
        check(15, flights, 143_027_144L);                   // 13! routes; 12! of them end with 14 -> 15 and count 5 times
        if ((factorial(13) + 4 * factorial(12)) % MOD != 143_027_144L) throw new IllegalStateException("bad product");
        // 20 cities: the two groups 1, 3, 5, ... and 2, 4, 6, ... take turns
        flights = new ArrayList<>();
        for (int a = 1; a <= 20; a++) for (int b = 1; b <= 20; b++) if ((a + b) % 2 == 1) flights.add(new int[] {a, b});
        check(20, flights, factorial(9) * factorial(9) % MOD);
        // 20 cities in one line, with 21 or 22 flights between neighbours
        flights = new ArrayList<>();
        long product = 1;
        for (int a = 1; a < 20; a++) {
            int times = a == 7 ? 22 : 21;
            for (int i = 0; i < times; i++) flights.add(new int[] {a, a + 1});
            product = product * times % MOD;
        }
        check(20, flights, product);
        System.out.println("PASS " + cases + " cases");
    }
}
