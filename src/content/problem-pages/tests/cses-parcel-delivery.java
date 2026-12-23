import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Parcel Delivery page (run by `npm run problems:verify`).
 * Small inputs are checked against a search over all possible numbers of parcels on every route. Larger random inputs
 * are checked against a second min-cost flow in this file, which is itself checked against that search.
 * Slow rungs: the search over all plans (a method "tryAll") gets only inputs with at most 8 routes and 4 parcels.
 * The repair of circles (a method "findCircle") gets every input; its worst one here needs about 10^8 steps.
 */
class Tests {
    static int cases = 0;
    static boolean smallOnly = false;

    static String run(String input) throws Exception {
        for (Field f : Main.class.getDeclaredFields()) {    // Approach 1 keeps its best plan in a static field
            if (f.getName().equals("best") && Modifier.isStatic(f.getModifiers())) f.setInt(null, Integer.MAX_VALUE);
        }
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

    /** Refuses input that the statement does not allow. Each route is {a, b, r, c}. */
    static void valid(int n, int k, int[][] routes) {
        if (n < 2 || n > 500) throw new IllegalStateException("bad n: " + n);
        if (k < 1 || k > 100) throw new IllegalStateException("bad k: " + k);
        if (routes.length < 1 || routes.length > 1000) throw new IllegalStateException("bad m: " + routes.length);
        for (int[] r : routes) {
            if (r.length != 4) throw new IllegalStateException("a route needs four numbers");
            if (r[0] < 1 || r[0] > n || r[1] < 1 || r[1] > n) throw new IllegalStateException("bad city");
            if (r[2] < 1 || r[2] > 1000 || r[3] < 1 || r[3] > 1000) throw new IllegalStateException("bad room or cost");
        }
    }

    /** Tries every number of parcels on every route. Right if each city sends on what it gets, and k go from 1 to n. */
    static long brute(int n, int k, int[][] routes) {
        int[] extra = new int[n + 1];                       // extra[v] = parcels that leave v minus parcels that arrive
        long best = brute(n, k, routes, 0, extra, 0);
        return best == Long.MAX_VALUE ? -1 : best;
    }

    static long brute(int n, int k, int[][] routes, int i, int[] extra, long paid) {
        if (i == routes.length) {
            for (int v = 1; v <= n; v++) if (extra[v] != (v == 1 ? k : v == n ? -k : 0)) return Long.MAX_VALUE;
            return paid;
        }
        long best = Long.MAX_VALUE;
        for (int x = 0; x <= Math.min(k, routes[i][2]); x++) {
            extra[routes[i][0]] += x;
            extra[routes[i][1]] -= x;
            best = Math.min(best, brute(n, k, routes, i + 1, extra, paid + (long) x * routes[i][3]));
            extra[routes[i][0]] -= x;
            extra[routes[i][1]] += x;
        }
        return best;
    }

    /** A second solution: one parcel at a time, a queue of cities, and the parcels on each route instead of its room. */
    static long reference(int n, int k, int[][] routes) {
        int m = routes.length;
        int[] load = new int[m];
        long total = 0;
        for (int parcel = 0; parcel < k; parcel++) {
            long[] dist = new long[n + 1];
            int[] via = new int[n + 1];                     // route + 1 forwards, -(route + 1) backwards
            boolean[] waiting = new boolean[n + 1];
            Arrays.fill(dist, Long.MAX_VALUE);
            dist[1] = 0;
            ArrayDeque<Integer> queue = new ArrayDeque<>();
            queue.add(1);
            while (!queue.isEmpty()) {
                int v = queue.poll();
                waiting[v] = false;
                for (int i = 0; i < m; i++) {
                    int w = 0;
                    long d = 0;
                    if (routes[i][0] == v && load[i] < routes[i][2]) {
                        w = routes[i][1];
                        d = dist[v] + routes[i][3];
                        if (d < dist[w]) via[w] = i + 1;
                    }
                    if (w == 0 || d >= dist[w]) {
                        if (routes[i][1] != v || load[i] == 0) continue;
                        w = routes[i][0];
                        d = dist[v] - routes[i][3];
                        if (d < dist[w]) via[w] = -i - 1;
                    }
                    if (d >= dist[w]) continue;
                    dist[w] = d;
                    if (!waiting[w]) queue.add(w);
                    waiting[w] = true;
                }
            }
            if (dist[n] == Long.MAX_VALUE) return -1;
            for (int v = n; v != 1; ) {
                int i = Math.abs(via[v]) - 1;
                load[i] += via[v] > 0 ? 1 : -1;
                v = via[v] > 0 ? routes[i][0] : routes[i][1];
            }
            total += dist[n];
        }
        return total;
    }

    static void expect(long answer, int n, int k, int[]... routes) throws Exception {
        valid(n, k, routes);
        double choices = 1;
        for (int[] r : routes) choices *= 1 + Math.min(k, r[2]);
        if (choices <= 20_000 && brute(n, k, routes) != answer) throw new IllegalStateException("bad expected value");
        if (smallOnly && (routes.length > 8 || k > 4)) return;
        StringBuilder text = new StringBuilder().append(n).append(' ').append(routes.length).append(' ').append(k).append('\n');
        for (int[] r : routes) {
            text.append(r[0]).append(' ').append(r[1]).append(' ').append(r[2]).append(' ').append(r[3]).append('\n');
        }
        String got = run(text.toString()).trim();
        if (!got.equals(Long.toString(answer))) {
            String shown = routes.length <= 20 ? Arrays.deepToString(routes) : "m = " + routes.length;
            throw new AssertionError("n = " + n + ", k = " + k + ", " + shown + ": expected " + answer + ", got " + got);
        }
        cases++;
    }

    static void refuse(long answer, int n, int k, int[]... routes) throws Exception {
        try {
            expect(answer, n, k, routes);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + k + " " + Arrays.deepToString(routes));
    }

    static int[] r(int... route) {
        return route;
    }

    static int[][] random(int n, int m, int room, int cost, Random rnd) {
        int[][] routes = new int[m][];
        for (int i = 0; i < m; i++) {
            routes[i] = r(1 + rnd.nextInt(n), 1 + rnd.nextInt(n), 1 + rnd.nextInt(room), 1 + rnd.nextInt(cost));
        }
        return routes;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("tryAll")) smallOnly = true;
        refuse(-1, 1, 1, r(1, 1, 1, 1));
        refuse(0, 2, 0, r(1, 2, 1, 1));
        refuse(-1, 2, 101, r(1, 2, 1, 1));
        refuse(-1, 2, 1);
        refuse(1, 2, 1, r(1, 3, 1, 1));
        refuse(1, 2, 1, r(1, 2, 0, 1));
        refuse(1001, 2, 1, r(1, 2, 1, 1001));
        refuse(6, 2, 1, r(1, 2, 1, 5));                     // wrong expected value

        // Examples, dry runs, edge cases
        expect(750, 4, 3, r(1, 2, 5, 100), r(1, 3, 10, 50), r(1, 4, 7, 500), r(2, 4, 8, 350), r(3, 4, 2, 100));
        int[][] back = {r(1, 2, 1, 1), r(2, 3, 1, 1), r(3, 4, 1, 1), r(1, 3, 1, 5), r(2, 4, 1, 5), r(1, 4, 1, 20)};
        expect(3, 4, 1, back);
        expect(12, 4, 2, back);
        expect(32, 4, 3, back);
        expect(-1, 4, 4, back);
        expect(-1, 2, 2, r(1, 2, 1, 5));
        expect(-1, 3, 1, r(1, 2, 5, 5), r(3, 2, 5, 5));
        expect(25, 2, 6, r(1, 2, 2, 10), r(1, 2, 5, 3));
        expect(16, 2, 3, r(1, 2, 2, 3), r(1, 2, 1, 10));
        expect(8, 3, 1, r(2, 2, 1, 1), r(1, 2, 1, 4), r(2, 3, 1, 4), r(3, 1, 1, 1));
        // The two smallest official CSES tests stored with this site
        expect(14, 7, 3, r(1, 3, 2, 2), r(3, 2, 1, 1), r(3, 4, 1, 1), r(4, 2, 1, 1), r(2, 7, 2, 1), r(1, 5, 1, 3), r(5, 2, 1, 1),
            r(3, 6, 1, 2), r(6, 7, 1, 1));
        expect(70, 7, 2, r(2, 6, 1, 11), r(7, 6, 1, 12), r(4, 7, 1, 6), r(7, 7, 1, 18), r(2, 2, 1, 15), r(4, 1, 1, 11), r(3, 4, 1, 4),
            r(2, 5, 1, 13), r(4, 6, 1, 10), r(3, 3, 1, 18), r(1, 2, 1, 17), r(6, 7, 1, 7), r(1, 5, 1, 15), r(1, 5, 1, 10),
            r(5, 3, 1, 15), r(5, 6, 1, 16), r(4, 2, 1, 11), r(6, 3, 1, 1));

        Random rnd = new Random(45);
        for (int t = 0; t < 3000; t++) {
            int n = 2 + rnd.nextInt(4), k = 1 + rnd.nextInt(3), cost = rnd.nextBoolean() ? 3 : 20;
            int[][] routes = random(n, 1 + rnd.nextInt(7), 2, cost, rnd);
            long answer = brute(n, k, routes);
            if (answer != reference(n, k, routes)) throw new IllegalStateException("the two references differ");
            expect(answer, n, k, routes);
        }
        for (int t = 0; t < 300; t++) {
            int n = 2 + rnd.nextInt(20), k = 1 + rnd.nextInt(30);
            int[][] routes = random(n, 1 + rnd.nextInt(100), 1 + rnd.nextInt(8), rnd.nextBoolean() ? 5 : 1000, rnd);
            expect(reference(n, k, routes), n, k, routes);
        }
        // The largest inputs
        for (int n : new int[] {30, 200, 500}) {
            int[][] routes = random(n, 1000, 3, 1000, rnd);
            expect(reference(n, 40, routes), n, 40, routes);
        }
        int[][] line = new int[499][];                      // the largest possible total
        for (int i = 0; i < 499; i++) line[i] = r(499 - i, 500 - i, 100, 1000);
        expect(49_900_000, 500, 100, line);
        int[][] fan = new int[1000][];                      // a long way, and then 502 routes with room for one parcel
        for (int i = 0; i < 498; i++) fan[i] = r(498 - i, 499 - i, 100, 1000);
        for (int i = 0; i < 502; i++) fan[498 + i] = r(499, 500, 1, 1000 - i);
        expect(49_854_850, 500, 100, fan);
        int[][] wide = new int[1000][];                     // 1000 routes from city 1 to city 2, the 100 cheapest are used
        for (int i = 0; i < 1000; i++) wide[i] = r(1, 2, 1, 1000 - i);
        expect(5050, 2, 100, wide);
        System.out.println("PASS " + cases + " cases");
    }
}
