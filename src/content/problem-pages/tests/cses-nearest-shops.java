import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Nearest Shops page (run by `npm run problems:verify`).
 * Small maps are compared with all distances from Floyd-Warshall. For large paths the answers are
 * computed from the positions of the shops.
 * Slow rung: one search per city (method "nearestOtherShop") needs about n * (n + m) steps when shops are
 * rare, so its large maps have 1,500 cities instead of 100,000.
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
        return buf.toString("US-ASCII");
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static int[] numbers(String text) {
        StringTokenizer st = new StringTokenizer(text);
        int[] list = new int[st.countTokens()];
        for (int i = 0; i < list.length; i++) list[i] = Integer.parseInt(st.nextToken());
        return list;
    }

    interface Attempt {
        void run() throws Exception;
    }

    static void refuse(String what, Attempt attempt) throws Exception {
        try {
            attempt.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + what);
    }

    /** Different edges, no loops, all nodes in range. */
    static void requireSimple(int n, int[][] edges) {
        Set<Long> seen = new HashSet<>();
        for (int[] e : edges) {
            int a = Math.min(e[0], e[1]), b = Math.max(e[0], e[1]);
            if (a < 1 || b > n || a == b || !seen.add(a * 1_000_000L + b)) throw new IllegalStateException("bad edge " + a + "-" + b);
        }
    }

    static int[][] randomEdges(Random random, int n, int m) {
        Set<Long> seen = new HashSet<>();
        List<int[]> edges = new ArrayList<>();
        while (edges.size() < m) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            if (a != b && seen.add(Math.min(a, b) * 1_000_000L + Math.max(a, b))) edges.add(new int[] {a, b});
        }
        return edges.toArray(new int[0][]);
    }

    /** 1-2-...-n, and back to 1 if closed. */
    static int[][] line(int n, boolean closed) {
        int[][] edges = new int[closed ? n : n - 1][];
        for (int i = 0; i < edges.length; i++) edges[i] = new int[] {i + 1, (i + 1) % n + 1};
        return edges;
    }

    static int[] brute(int n, int[][] edges, int[] shops) {
        int far = 1_000_000;
        int[][] d = new int[n + 1][n + 1];
        for (int[] row : d) Arrays.fill(row, far);
        for (int v = 1; v <= n; v++) d[v][v] = 0;
        for (int[] e : edges) d[e[0]][e[1]] = d[e[1]][e[0]] = 1;
        for (int k = 1; k <= n; k++) {
            for (int i = 1; i <= n; i++) {
                for (int j = 1; j <= n; j++) d[i][j] = Math.min(d[i][j], d[i][k] + d[k][j]);
            }
        }
        int[] answer = new int[n];
        for (int v = 1; v <= n; v++) {
            int best = far;
            for (int s : shops) if (s != v) best = Math.min(best, d[v][s]);
            answer[v - 1] = best == far ? -1 : best;
        }
        return answer;
    }

    static void check(int n, int[][] edges, int[] shops, int[] expected) throws Exception {
        if (n < 1 || n > 100_000 || edges.length > 200_000 || shops.length < 1) throw new IllegalStateException("outside the limits");
        requireSimple(n, edges);
        Set<Integer> different = new HashSet<>();
        for (int s : shops) if (s < 1 || s > n || !different.add(s)) throw new IllegalStateException("bad shop " + s);
        if (n <= 40 && !Arrays.equals(expected, brute(n, edges, shops))) throw new IllegalStateException("wrong expected value");
        StringBuilder in = new StringBuilder(n + " " + edges.length + " " + shops.length + "\n");
        for (int s : shops) in.append(s).append(' ');
        in.append('\n');
        for (int[] e : edges) in.append(e[0]).append(' ').append(e[1]).append('\n');
        int[] out = numbers(run(in.toString()));
        if (!Arrays.equals(out, expected)) {
            int i = 0;
            while (i < Math.min(out.length, n) && out[i] == expected[i]) i++;
            throw new AssertionError("n = " + n + ", m = " + edges.length + ", k = " + shops.length + ": first difference at city " + (i + 1));
        }
        cases++;
    }

    static void check(int n, int[][] edges, int... shops) throws Exception {
        check(n, edges, shops, brute(n, edges, shops));
    }

    /** The path 1-2-...-n with sorted shops: the nearest other shop is the next one on the left or right. */
    static void checkPath(int n, int... shops) throws Exception {
        int[] expected = new int[n];
        for (int v = 1; v <= n; v++) {
            int best = Integer.MAX_VALUE;
            int at = Arrays.binarySearch(shops, v);
            int left = at >= 0 ? at - 1 : -at - 2, right = at >= 0 ? at + 1 : -at - 1;
            if (left >= 0) best = v - shops[left];
            if (right < shops.length) best = Math.min(best, shops[right] - v);
            expected[v - 1] = best == Integer.MAX_VALUE ? -1 : best;
        }
        check(n, line(n, false), shops, expected);
    }

    public static void main(String[] args) throws Exception {
        int[][] example = {{1, 2}, {1, 3}, {1, 8}, {2, 4}, {3, 4}, {5, 6}};
        refuse("a shop that is listed twice", () -> check(3, line(3, false), new int[] {2, 2}, new int[] {1, -1, 1}));
        refuse("a loop", () -> check(3, new int[][] {{1, 1}}, 2));
        refuse("a wrong expected value", () -> check(2, line(2, false), new int[] {1}, new int[] {0, 1}));

        // Example, dry runs and edge cases on the page
        check(9, example, new int[] {2, 4, 5, 7}, new int[] {1, 1, 1, 1, -1, 1, -1, 2, -1});
        check(4, line(4, false), new int[] {1, 4}, new int[] {3, 1, 1, 3});
        check(5, line(5, false), new int[] {1, 5}, new int[] {4, 1, 2, 1, 4});
        check(5, line(5, false), new int[] {1, 2, 5}, new int[] {1, 1, 1, 1, 3});
        check(1, new int[0][], new int[] {1}, new int[] {-1});
        check(3, new int[0][], new int[] {1, 3}, new int[] {-1, -1, -1});
        check(3, line(3, false), new int[] {2}, new int[] {1, -1, 1});
        check(3, line(3, true), new int[] {1, 2, 3}, new int[] {1, 1, 1});
        // Large maps
        int n = has("nearestOtherShop") ? 1_500 : 100_000;
        checkPath(n, n);
        checkPath(n, 1, n);
        checkPath(n, 1, 2, n / 2, n / 2 + 1);
        int[] all = new int[n], ones = new int[n];
        for (int i = 0; i < n; i++) all[i] = i + 1;
        Arrays.fill(ones, 1);
        check(n, line(n, true), all, ones);
        int[][] star = new int[n - 1][];
        int[] leaves = new int[n - 1], expected = new int[n];
        for (int i = 0; i < n - 1; i++) {
            star[i] = new int[] {1, i + 2};
            leaves[i] = i + 2;
        }
        Arrays.fill(expected, 2);
        expected[0] = 1;
        check(n, star, leaves, expected);
        // Small random maps
        Random random = new Random(3303);
        for (int t = 0; t < 4_000; t++) {
            int size = 1 + random.nextInt(10);
            int[][] edges = randomEdges(random, size, random.nextInt(Math.min(2 * size, size * (size - 1) / 2) + 1));
            List<Integer> shops = new ArrayList<>();
            for (int v = 1; v <= size; v++) if (random.nextInt(3) == 0) shops.add(v);
            if (shops.isEmpty()) shops.add(1 + random.nextInt(size));
            check(size, edges, shops.stream().mapToInt(s -> s).toArray());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
