import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Shortest Routes II page (run by `npm run problems:verify`).
 * Expected distances come from repeated passes over all roads from one start (Bellman-Ford) for small
 * inputs, and from the construction (a line of cities) for large ones.
 * Slow rung: one search per query (method "distanceBetween") gets only inputs with q * m up to 2,000,000.
 */
class Tests {
    static int cases = 0;
    static boolean slow;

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

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static String cut(String s) {
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    static void validate(int n, int[][] roads, int[][] queries) {
        if (n < 1 || n > 500) throw new IllegalStateException("bad n: " + n);
        if (roads.length < 1 || roads.length > n * n) throw new IllegalStateException("bad m: " + roads.length);
        if (queries.length < 1 || queries.length > 100_000) throw new IllegalStateException("bad q: " + queries.length);
        for (int[] r : roads) {
            if (r[0] < 1 || r[0] > n || r[1] < 1 || r[1] > n) throw new IllegalStateException("no such city");
            if (r[2] < 1 || r[2] > 1_000_000_000) throw new IllegalStateException("bad length: " + r[2]);
        }
        for (int[] q : queries) {
            if (q[0] < 1 || q[0] > n || q[1] < 1 || q[1] > n) throw new IllegalStateException("no such city");
        }
    }

    static long[] reference(int n, int[][] roads, int s) {
        long[] d = new long[n + 1];
        Arrays.fill(d, -1);
        d[s] = 0;
        for (boolean changed = true; changed; ) {
            changed = false;
            for (int[] r : roads) {
                for (int side = 0; side < 2; side++) {
                    int a = r[side], b = r[1 - side];
                    if (d[a] >= 0 && (d[b] < 0 || d[a] + r[2] < d[b])) {
                        d[b] = d[a] + r[2];
                        changed = true;
                    }
                }
            }
        }
        return d;
    }

    static void check(int n, int[][] roads, int[][] queries, long[] expected) throws Exception {
        validate(n, roads, queries);
        if (n <= 20) {
            for (int i = 0; i < queries.length; i++) {
                if (reference(n, roads, queries[i][0])[queries[i][1]] != expected[i]) throw new IllegalStateException("wrong expected value");
            }
        }
        if (slow && (long) queries.length * roads.length > 2_000_000) return;
        StringBuilder sb = new StringBuilder().append(n).append(' ').append(roads.length).append(' ').append(queries.length).append('\n');
        for (int[] r : roads) sb.append(r[0]).append(' ').append(r[1]).append(' ').append(r[2]).append('\n');
        for (int[] q : queries) sb.append(q[0]).append(' ').append(q[1]).append('\n');
        String[] out = run(sb.toString()).trim().split("\\s+");
        if (out.length != expected.length) throw new AssertionError(cut(sb.toString()) + "got " + out.length + " numbers");
        for (int i = 0; i < out.length; i++) {
            if (!out[i].equals("" + expected[i])) {
                throw new AssertionError(cut(sb.toString()) + "query " + i + ": expected " + expected[i] + " but got " + out[i]);
            }
        }
        cases++;
    }

    static void refuse(int n, int[][] roads, int[][] queries, long... expected) throws Exception {
        try {
            check(n, roads, queries, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] r(int... values) {
        return values;
    }

    public static void main(String[] args) throws Exception {
        slow = has("distanceBetween");
        int[][] ask = {r(1, 2)};
        refuse(2, new int[][] {}, ask, -1);
        refuse(2, new int[][] {r(1, 2, 0)}, ask, 0);
        refuse(2, new int[][] {r(1, 3, 1)}, ask, -1);
        refuse(2, new int[][] {r(1, 2, 1)}, new int[][] {r(0, 1)}, 1);
        refuse(2, new int[][] {r(1, 2, 1)}, ask, 2);            // wrong expected value

        final int max = 1_000_000_000;
        check(4, new int[][] {r(1, 2, 5), r(1, 3, 9), r(2, 3, 3)},
                new int[][] {r(1, 2), r(2, 1), r(1, 3), r(1, 4), r(3, 2)}, new long[] {5, 5, 8, -1, 3});
        check(5, new int[][] {r(1, 2, 9), r(1, 4, 1), r(4, 3, 1), r(3, 2, 1), r(2, 4, 8), r(3, 4, 6)},
                new int[][] {r(1, 2), r(2, 1), r(4, 2), r(3, 3), r(1, 5)}, new long[] {3, 3, 2, 0, -1});
        check(1, new int[][] {r(1, 1, 7)}, new int[][] {r(1, 1)}, new long[] {0});
        check(2, new int[][] {r(1, 1, 5), r(1, 2, 3)}, new int[][] {r(1, 1), r(2, 1)}, new long[] {0, 3});
        check(2, new int[][] {r(1, 2, 4), r(2, 1, 2), r(1, 2, 6)}, ask, new long[] {2});
        check(3, new int[][] {r(1, 2, 1)}, new int[][] {r(3, 3), r(3, 1), r(1, 2)}, new long[] {0, -1, 1});
        check(5, new int[][] {r(1, 2, max), r(2, 3, max), r(3, 4, max), r(4, 5, max)},
                new int[][] {r(1, 5), r(5, 1)}, new long[] {4L * max, 4L * max});

        Random random = new Random(1672);
        for (int t = 0; t < 2500; t++) {
            int n = 1 + random.nextInt(9), m = 1 + random.nextInt(Math.min(n * n, 2 * n));
            int top = t % 3 == 0 ? max : 12;
            int[][] roads = new int[m][];
            for (int i = 0; i < m; i++) roads[i] = r(1 + random.nextInt(n), 1 + random.nextInt(n), 1 + random.nextInt(top));
            int[][] queries = new int[n * n][];
            long[] expected = new long[n * n];
            for (int a = 1; a <= n; a++) {
                long[] d = reference(n, roads, a);
                for (int b = 1; b <= n; b++) {
                    queries[(a - 1) * n + b - 1] = r(a, b);
                    expected[(a - 1) * n + b - 1] = d[b];
                }
            }
            check(n, roads, queries, expected);
        }

        // A line of cities in mixed order; every other road is too long to help.
        int n = 500;
        int[] place = new int[n];
        for (int i = 0; i < n; i++) {
            int j = random.nextInt(i + 1);
            place[i] = place[j];
            place[j] = i + 1;
        }
        long[] at = new long[n];
        for (int m : new int[] {n - 1, 2_000, n * n}) {
            for (int q : new int[] {1_000, 100_000}) {
                int[][] roads = new int[m][], queries = new int[q][];
                long[] expected = new long[q];
                int longest = m == n - 1 ? max : 1_000_000;
                for (int i = 0; i < m; i++) {
                    if (i < n - 1) {
                        int c = m == n - 1 ? max : 1 + random.nextInt(longest);
                        at[i + 1] = at[i] + c;
                        roads[i] = r(place[i], place[i + 1], c);
                    } else {
                        roads[i] = r(1 + random.nextInt(n), 1 + random.nextInt(n), max - random.nextInt(1000));
                    }
                }
                for (int i = 0; i < q; i++) {
                    int a = i == 0 ? 0 : random.nextInt(n), b = i == 0 ? n - 1 : random.nextInt(n);
                    queries[i] = r(place[a], place[b]);
                    expected[i] = Math.abs(at[a] - at[b]);
                }
                check(n, roads, queries, expected);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
