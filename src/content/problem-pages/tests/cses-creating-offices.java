import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Creating Offices page (run by `npm run problems:verify`).
 * The printed cities are checked, not compared: all different, pairwise at least d apart (a search from all
 * offices at once), and as many as possible. The largest number comes from all subsets for n up to 12, from
 * an O(n * n) table "best number of offices with nothing nearer than k" for n up to 300, and for larger
 * trees from a known formula or from a count with city n as the root.
 * Slow rungs: Approach 1 (method "allowed") tries 2^n sets and only gets n up to 12. Approach 2 (method
 * "block") walks over all cities near each office and only gets n up to 4,000.
 */
class Tests {
    static int cases = 0;
    static int limit = 200_000;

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

    /** neighbours[v] for every city; refuses anything that is not a tree. */
    static int[][] neighbours(int n, int[][] roads) {
        if (roads.length != n - 1) throw new IllegalStateException("a tree has n - 1 roads");
        int[] degree = new int[n + 1];
        for (int[] r : roads) {
            if (r[0] < 1 || r[0] > n || r[1] < 1 || r[1] > n) throw new IllegalStateException("bad city");
            degree[r[0]]++;
            degree[r[1]]++;
        }
        int[][] near = new int[n + 1][];
        for (int v = 0; v <= n; v++) near[v] = new int[degree[v]];
        for (int[] r : roads) {
            near[r[0]][--degree[r[0]]] = r[1];
            near[r[1]][--degree[r[1]]] = r[0];
        }
        if (order(n, near, 1)[1].length != n) throw new IllegalStateException("not connected");
        return near;
    }

    /** {parents, cities in search order} from the given root. */
    static int[][] order(int n, int[][] near, int root) {
        int[] parent = new int[n + 1], queue = new int[n];
        parent[root] = -1;
        queue[0] = root;
        int size = 1;
        for (int i = 0; i < size; i++) {
            for (int w : near[queue[i]]) {
                if (parent[w] != 0) continue;               // seen before
                parent[w] = queue[i];
                queue[size++] = w;
            }
        }
        parent[root] = 0;
        return new int[][] {parent, Arrays.copyOf(queue, size)};
    }

    static int bySubsets(int n, int d, int[][] near) {
        int[] conflicts = new int[n];
        for (int a = 1; a <= n; a++) {
            int[][] o = order(n, near, a);
            int[] dist = new int[n + 1];
            for (int v : o[1]) {
                if (v != a) dist[v] = dist[o[0][v]] + 1;
                if (v != a && dist[v] < d) conflicts[a - 1] |= 1 << (v - 1);
            }
        }
        int best = 0;
        for (int set = 1; set < 1 << n; set++) {
            boolean ok = true;
            for (int v = 0; v < n && ok; v++) ok = (set >> v & 1) == 0 || (set & conflicts[v]) == 0;
            if (ok) best = Math.max(best, Integer.bitCount(set));
        }
        return best;
    }

    /** f[v][k] = most offices below v (v included) if none of them is nearer to v than k, for k = 0..d. */
    static int byTable(int n, int d, int[][] near) {
        d = Math.min(d, n);                                 // no two cities are n or more apart
        int[][] o = order(n, near, 1), f = new int[n + 1][d + 1];
        for (int i = n - 1; i >= 0; i--) {
            int v = o[1][i];
            for (int k = d; k >= 0; k--) {
                int need = Math.max(k, d - k), all = 0;     // the nearest one is at k, the others at `need`
                for (int c : near[v]) if (c != o[0][v]) all += f[c][need - 1];
                int best = k == 0 ? all + 1 : all;
                if (k > 0) {
                    for (int c : near[v]) if (c != o[0][v]) best = Math.max(best, all - f[c][need - 1] + f[c][k - 1]);
                }
                f[v][k] = k == d ? all : Math.max(best, f[v][k + 1]);
            }
            if (d == 1) f[v][0] = f[v][1] + 1;
        }
        return f[1][0];
    }

    /** Counts from the root n: offices as deep as possible, the nearer of two that are too close is lost. */
    static int byOtherRoot(int n, int d, int[][] near) {
        int[][] o = order(n, near, n);
        int[] down = new int[n + 1];
        Arrays.fill(down, 1_000_000);
        int count = 0;
        for (int i = n - 1; i >= 0; i--) {
            int v = o[1][i], p = o[0][v];
            if (down[v] >= d) {
                down[v] = 0;
                count++;
            }
            int a = Math.min(down[p], down[v] + 1), b = Math.max(down[p], down[v] + 1);
            if (a + b < d) count--;
            down[p] = a + b < d ? b : a;
        }
        return count;
    }

    static void check(int n, int d, int[][] roads) throws Exception {
        check(n, d, roads, -1);
    }

    static void check(int n, int d, int[][] roads, int expected) throws Exception {
        if (n < 1 || n > 200_000 || d < 1 || d > 200_000) throw new IllegalStateException("bad size");
        int[][] near = neighbours(n, roads);
        int want = byOtherRoot(n, d, near);
        if (n <= 300 && byTable(n, d, near) != want) throw new IllegalStateException("the references differ");
        if (n <= 12 && bySubsets(n, d, near) != want) throw new IllegalStateException("the references differ");
        if (expected >= 0 && expected != want) throw new IllegalStateException("bad expected value: " + expected);
        if (n > limit) return;
        StringBuilder input = new StringBuilder().append(n).append(' ').append(d).append('\n');
        for (int[] r : roads) input.append(r[0]).append(' ').append(r[1]).append('\n');
        String got = run(input.toString());
        String problem = judge(n, d, near, want, got);
        if (problem != null) {
            throw new AssertionError(problem + "\ninput: " + input.substring(0, Math.min(300, input.length()))
                + "\noutput: " + got.substring(0, Math.min(300, got.length())));
        }
        cases++;
    }

    /** null if the output is right, otherwise what is wrong with it. */
    static String judge(int n, int d, int[][] near, int want, String got) {
        StringTokenizer st = new StringTokenizer(got);
        if (!st.hasMoreTokens()) return "no output";
        int k = Integer.parseInt(st.nextToken());
        if (k != want) return "expected " + want + " offices but got " + k;
        if (st.countTokens() != k) return "the number of cities is not " + k;
        int[] owner = new int[n + 1], dist = new int[n + 1], queue = new int[n];
        int size = 0;
        while (st.hasMoreTokens()) {
            int c = Integer.parseInt(st.nextToken());
            if (c < 1 || c > n) return "not a city: " + c;
            if (owner[c] != 0) return "city twice: " + c;
            owner[c] = c;
            queue[size++] = c;
        }
        for (int i = 0; i < size; i++) {                    // from all offices at once
            for (int w : near[queue[i]]) {
                if (owner[w] != 0) continue;
                owner[w] = owner[queue[i]];
                dist[w] = dist[queue[i]] + 1;
                queue[size++] = w;
            }
        }
        for (int v = 1; v <= n; v++) {
            for (int w : near[v]) {
                if (owner[v] != owner[w] && dist[v] + dist[w] + 1 < d) {
                    return "offices too close: " + owner[v] + " and " + owner[w];
                }
            }
        }
        return null;
    }

    static void refuse(int n, int d, int[][] roads) throws Exception {
        try {
            check(n, d, roads);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** kind 0: any earlier city, 1: one of the last three (deep), 2: one of the first three (flat), 3: a path. */
    static int[][] tree(Random random, int n, int kind) {
        int[] name = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            int j = 1 + random.nextInt(i);
            name[i] = name[j];
            name[j] = i;
        }
        int[][] roads = new int[n - 1][];
        for (int i = 2; i <= n; i++) {
            int to = kind == 0 ? 1 + random.nextInt(i - 1)
                : kind == 1 ? Math.max(1, i - 1 - random.nextInt(3))
                : kind == 2 ? 1 + random.nextInt(Math.min(3, i - 1)) : i - 1;
            roads[i - 2] = random.nextBoolean() ? new int[] {name[i], name[to]} : new int[] {name[to], name[i]};
        }
        return roads;
    }

    /** City 1 in the middle, and arms with the given number of cities. */
    static int[][] arms(int n, int length) {
        int[][] roads = new int[n - 1][];
        for (int i = 2; i <= n; i++) roads[i - 2] = new int[] {(i - 2) % length == 0 ? 1 : i - 1, i};
        return roads;
    }

    static int[][] pairs(int... ends) {
        int[][] roads = new int[ends.length / 2][];
        for (int i = 0; i < roads.length; i++) roads[i] = new int[] {ends[2 * i], ends[2 * i + 1]};
        return roads;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("allowed")) limit = 12;
            if (m.getName().equals("block")) limit = 4_000;
        }
        refuse(0, 1, pairs());
        refuse(2, 0, pairs(1, 2));
        refuse(3, 1, pairs(1, 2));
        refuse(3, 1, pairs(1, 2, 2, 1));
        refuse(4, 1, pairs(1, 2, 2, 3, 3, 1));
        refuse(3, 1, pairs(1, 2, 2, 4));
        // The judge itself must notice wrong outputs
        int[][] path = neighbours(3, pairs(1, 2, 2, 3));
        if (judge(3, 2, path, 2, "2\n1 3") != null || judge(3, 2, path, 2, "2\n1 2") == null
            || judge(3, 2, path, 2, "1\n1") == null || judge(3, 2, path, 2, "2\n1 1") == null
            || judge(3, 2, path, 2, "2\n1") == null || judge(3, 2, path, 2, "2\n1 4") == null) {
            throw new IllegalStateException("the judge is wrong");
        }

        int[][] nine = pairs(1, 2, 2, 3, 3, 4, 2, 5, 1, 6, 6, 7, 1, 8, 8, 9);
        check(5, 3, pairs(1, 2, 2, 3, 3, 4, 3, 5), 2);      // the CSES example
        check(9, 4, nine, 3);                               // Example 2, the dry runs
        // Edge cases
        check(1, 1, pairs(), 1);
        check(1, 200_000, pairs(), 1);
        check(2, 1, pairs(2, 1), 2);
        check(2, 2, pairs(1, 2), 1);
        check(5, 1, pairs(1, 2, 2, 3, 3, 4, 3, 5), 5);
        check(5, 200_000, pairs(1, 2, 2, 3, 3, 4, 3, 5), 1);
        check(5, 2, pairs(1, 2, 1, 3, 1, 4, 1, 5), 4);
        check(5, 2, pairs(3, 1, 3, 2, 3, 4, 3, 5), 4);
        check(5, 3, pairs(1, 2, 1, 3, 1, 4, 1, 5), 1);
        check(7, 3, pairs(1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7), 3);
        for (int d = 1; d <= 10; d++) check(9, d, nine);
        // Official CSES tests
        check(10, 3, pairs(5, 10, 8, 7, 1, 4, 3, 5, 2, 1, 6, 3, 10, 9, 4, 6, 7, 2), 4);
        check(10, 5, pairs(8, 7, 8, 2, 8, 5, 8, 3, 8, 1, 8, 6, 8, 4, 8, 9, 8, 10), 1);
        check(10, 5, pairs(3, 7, 7, 10, 7, 8, 9, 1, 5, 4, 3, 9, 7, 5, 3, 2, 7, 6), 2);
        check(10, 4, pairs(8, 5, 8, 6, 1, 8, 4, 9, 5, 3, 7, 10, 8, 4, 7, 2, 1, 7), 3);
        check(10, 3, pairs(7, 8, 1, 10, 4, 3, 1, 5, 1, 7, 2, 9, 1, 4, 7, 2, 2, 6), 4);

        Random random = new Random(1752);
        for (int t = 0; t < 1200; t++) {
            int n = 1 + random.nextInt(11);
            check(n, 1 + random.nextInt(n + 1), tree(random, n, random.nextInt(4)));
        }
        for (int t = 0; t < 400; t++) {
            int n = 13 + random.nextInt(100);
            check(n, 1 + random.nextInt(random.nextBoolean() ? 8 : n), tree(random, n, random.nextInt(4)));
        }
        for (int t = 0; t < 12; t++) {
            check(4_000, 1 + random.nextInt(60), tree(random, 4_000, t % 4));
        }
        // The largest trees
        int max = 200_000;
        int[][] line = new int[max - 1][];
        for (int i = 1; i < max; i++) line[i - 1] = new int[] {i, i + 1};
        check(max, 1, line, max);
        check(max, 2, line, max / 2);
        check(max, 894, line, 224);
        check(max, max - 1, line, 2);
        check(max, max, line, 1);
        check(max - 1, 4, arms(max - 1, 2), (max - 2) / 2);
        check(max, 1000, arms(max, 500));
        for (int kind = 0; kind < 4; kind++) check(max, 2 + random.nextInt(20), tree(random, max, kind));
        check(max, 300, tree(random, max, 1));
        System.out.println("PASS " + cases + " cases");
    }
}
