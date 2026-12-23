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
 * Tests for every "public class Main" on the Tree Coin Collecting II page (run by `npm run problems:verify`).
 * The expected answers for up to 9 nodes come from a search over pairs (node, set of coins seen). It moves
 * edge by edge and knows nothing about trees. For larger trees they come from counting the edges with a coin
 * or the end behind them, for all ends b in one pass from a. That is the idea of Approach 2, so it is compared
 * with the search on every small tree. The large tests use few different starting nodes and many ends.
 * Slow rungs: Approach 1 (method "visitRest") tries all orders and only gets up to 5 coins, n up to 160 and
 * 200 questions. Approach 2 (method "countEdges") only gets inputs with n * q up to 2 * 10^6. Approach 3
 * (method "climb") only gets inputs with q * (depth) up to 2 * 10^7, which leaves out large paths.
 */
class Tests {
    static int cases = 0;
    static boolean orders = false, searches = false, climbs = false;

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

    static int[][] neighbours(int n, int[][] edges) {
        if (edges.length != n - 1) throw new IllegalStateException("a tree has n - 1 edges");
        int[] degree = new int[n + 1];
        for (int[] e : edges) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("bad node");
            degree[e[0]]++;
            degree[e[1]]++;
        }
        int[][] near = new int[n + 1][];
        for (int v = 0; v <= n; v++) near[v] = new int[degree[v]];
        for (int[] e : edges) {
            near[e[0]][--degree[e[0]]] = e[1];
            near[e[1]][--degree[e[1]]] = e[0];
        }
        return near;
    }

    /** want[b] = shortest walk from a to b with all coins, by a search over (node, coins seen). */
    static int[] bySets(int n, int[][] near, int[] coin, int a) {
        int[] bit = new int[n + 1];
        int k = 0;
        for (int v = 1; v <= n; v++) if (coin[v - 1] == 1) bit[v] = 1 << k++;
        int[] dist = new int[(n + 1) << k], queue = new int[(n + 1) << k];
        Arrays.fill(dist, -1);
        int size = 0;
        queue[size++] = a << k | bit[a];
        dist[queue[0]] = 0;
        for (int i = 0; i < size; i++) {
            int v = queue[i] >> k, seen = queue[i] & ((1 << k) - 1);
            for (int w : near[v]) {
                int state = w << k | seen | bit[w];
                if (dist[state] >= 0) continue;
                dist[state] = dist[queue[i]] + 1;
                queue[size++] = state;
            }
        }
        int[] want = new int[n + 1];
        for (int v = 1; v <= n; v++) want[v] = dist[v << k | ((1 << k) - 1)];
        return want;
    }

    /** The same by counting: 2 * (edges to a coin or to b) - distance(a, b). */
    static int[] byEdges(int n, int[][] near, int[] coin, int a) {
        int[] parent = new int[n + 1], queue = new int[n], dist = new int[n + 1], below = new int[n + 1];
        parent[a] = -1;
        queue[0] = a;
        int size = 1;
        for (int i = 0; i < size; i++) {
            for (int w : near[queue[i]]) {
                if (parent[w] != 0) continue;
                parent[w] = queue[i];
                dist[w] = dist[queue[i]] + 1;
                queue[size++] = w;
            }
        }
        if (size != n) throw new IllegalStateException("not connected");
        int edges = 0;
        for (int i = n - 1; i > 0; i--) {
            int v = queue[i];
            below[v] += coin[v - 1];
            below[parent[v]] += below[v];
            if (below[v] > 0) edges++;
        }
        int[] want = new int[n + 1], extra = new int[n + 1];
        for (int v : queue) {
            if (v != a) extra[v] = extra[parent[v]] + (below[v] == 0 ? 1 : 0);
            want[v] = 2 * (edges + extra[v]) - dist[v];
        }
        return want;
    }

    static void check(int[] coin, int[][] edges, int[][] queries, int... expected) throws Exception {
        int n = coin.length, q = queries.length, sum = 0;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size");
        for (int c : coin) {
            if (c != 0 && c != 1) throw new IllegalStateException("bad coin");
            sum += c;
        }
        if (sum == 0) throw new IllegalStateException("no coin");
        int[][] near = neighbours(n, edges);
        int[][] from = new int[n + 1][];
        int[] want = new int[q];
        for (int i = 0; i < q; i++) {
            int a = queries[i][0], b = queries[i][1];
            if (a < 1 || a > n || b < 1 || b > n) throw new IllegalStateException("bad query");
            if (from[a] == null && from[b] != null) {       // the way back has the same length
                int t = a; a = b; b = t;
            }
            if (from[a] == null) {
                from[a] = byEdges(n, near, coin, a);
                if (n <= 9 && !Arrays.equals(from[a], bySets(n, near, coin, a))) {
                    throw new IllegalStateException("the references differ");
                }
            }
            want[i] = from[a][b];
        }
        if (expected.length > 0 && !Arrays.equals(expected, want)) throw new IllegalStateException("bad expected value");
        if (orders && (sum > 5 || n > 160 || q > 200)) return;
        if (searches && (long) n * q > 2_000_000) return;
        if (climbs) {
            int[] free = new int[n];                        // from the first coin, with a coin only there
            int root = 0, deepest = 0;
            while (coin[root] == 0) root++;
            free[root] = 1;
            for (int depth : byEdges(n, near, free, root + 1)) deepest = Math.max(deepest, depth);
            if ((long) deepest * q > 20_000_000) return;
        }

        StringBuilder input = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int c : coin) input.append(c).append(' ');
        input.append('\n');
        for (int[] e : edges) input.append(e[0]).append(' ').append(e[1]).append('\n');
        for (int[] e : queries) input.append(e[0]).append(' ').append(e[1]).append('\n');
        StringTokenizer got = new StringTokenizer(run(input.toString()));
        if (got.countTokens() != q) throw new AssertionError("expected " + q + " answers, got " + got.countTokens());
        for (int i = 0; i < q; i++) {
            int answer = Integer.parseInt(got.nextToken());
            if (answer != want[i]) {
                throw new AssertionError("query " + queries[i][0] + " " + queries[i][1] + ": expected " + want[i]
                    + " but got " + answer + "\ninput: " + input.substring(0, Math.min(300, input.length())));
            }
        }
        cases++;
    }

    static void refuse(int[] coin, int[][] edges, int[][] queries) throws Exception {
        try {
            check(coin, edges, queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] pairs(int... ends) {
        int[][] list = new int[ends.length / 2][];
        for (int i = 0; i < list.length; i++) list[i] = new int[] {ends[2 * i], ends[2 * i + 1]};
        return list;
    }

    /** kind 0: any earlier node, 1: one of the last three (deep), 2: one of the first three (flat), 3: a path. */
    static int[][] tree(Random random, int n, int kind, boolean mixed) {
        int[] name = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            int j = mixed ? 1 + random.nextInt(i) : i;
            name[i] = name[j];
            name[j] = i;
        }
        int[][] edges = new int[n - 1][];
        for (int i = 2; i <= n; i++) {
            int to = kind == 0 ? 1 + random.nextInt(i - 1)
                : kind == 1 ? Math.max(1, i - 1 - random.nextInt(3))
                : kind == 2 ? 1 + random.nextInt(Math.min(3, i - 1)) : i - 1;
            edges[i - 2] = random.nextBoolean() ? new int[] {name[i], name[to]} : new int[] {name[to], name[i]};
        }
        return edges;
    }

    static int[] coins(Random random, int n, int wanted) {
        int[] coin = new int[n];
        for (int i = 0; i < wanted; i++) coin[random.nextInt(n)] = 1;
        return coin;
    }

    static int[][] queries(Random random, int n, int q, int starts) {
        int[] start = new int[starts];
        for (int i = 0; i < starts; i++) start[i] = 1 + random.nextInt(n);
        int[][] list = new int[q][];
        for (int i = 0; i < q; i++) {
            int a = start[random.nextInt(starts)], b = 1 + random.nextInt(n);
            list[i] = starts == n && random.nextBoolean() ? new int[] {b, a} : new int[] {a, b};
        }
        return list;
    }

    static int[][] allPairs(int n) {
        int[][] list = new int[n * n][];
        for (int i = 0; i < n * n; i++) list[i] = new int[] {i / n + 1, i % n + 1};
        return list;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("visitRest")) orders = true;
            if (m.getName().equals("countEdges")) searches = true;
            if (m.getName().equals("climb")) climbs = true;
        }
        refuse(new int[] {0, 0}, pairs(1, 2), pairs(1, 2));
        refuse(new int[] {0, 2}, pairs(1, 2), pairs(1, 2));
        refuse(new int[] {0, 1}, pairs(1, 2), pairs());
        refuse(new int[] {0, 1}, pairs(1, 2), pairs(1, 3));
        refuse(new int[] {0, 1, 1}, pairs(1, 2), pairs(1, 2));
        refuse(new int[] {0, 1, 1}, pairs(2, 3, 3, 2), pairs(1, 2));

        check(new int[] {1, 0, 0, 1, 0}, pairs(2, 4, 2, 3, 1, 3, 3, 5),
            pairs(1, 5, 3, 2, 4, 4, 5, 5), 6, 5, 6, 8);     // the CSES example
        int[] coins = {0, 0, 1, 0, 1, 0, 0, 1, 0};          // Example 2, the dry runs
        int[][] nine = pairs(1, 2, 2, 3, 2, 5, 1, 8, 3, 4, 1, 6, 6, 7, 6, 9);
        check(coins, nine, pairs(4, 7, 7, 9, 5, 5, 3, 8, 4, 4), 9, 12, 8, 5, 10);
        check(coins, nine, allPairs(9));
        // Edge cases
        check(new int[] {1}, pairs(), pairs(1, 1), 0);
        check(new int[] {0, 1}, pairs(2, 1), pairs(1, 1, 1, 2, 2, 1, 2, 2), 2, 1, 1, 0);
        check(new int[] {0, 0, 1, 0}, pairs(1, 2, 2, 3, 3, 4), pairs(1, 4, 1, 2, 4, 4, 3, 3), 3, 3, 2, 0);
        check(new int[] {1, 1, 1, 1}, pairs(1, 2, 2, 3, 3, 4), pairs(1, 4, 2, 2, 2, 3), 3, 6, 5);
        check(new int[] {0, 1, 1, 1, 1}, pairs(1, 2, 1, 3, 1, 4, 1, 5), pairs(1, 1, 2, 3, 4, 4), 8, 6, 8);
        check(new int[] {1, 0, 0, 0, 0, 1}, pairs(1, 2, 2, 3, 3, 4, 4, 5, 5, 6), pairs(1, 6, 3, 3, 3, 4), 5, 10, 9);
        // The second official CSES test
        check(new int[] {
            0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 0, 1, 0, 0, 1, 0, 0, 1,
            0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 1, 0, 1, 1, 0, 0, 0, 0, 1, 0, 1, 0, 0, 0,
            0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0,
            1, 0, 0, 0, 0, 0, 0
        }, pairs(
            31, 64, 88, 83, 88, 22, 57, 65, 93, 37, 78, 42, 44, 5, 79, 89, 12, 48, 84, 58, 25, 97, 71, 36,
            69, 41, 21, 16, 32, 45, 15, 22, 65, 53, 16, 61, 43, 37, 89, 5, 70, 42, 77, 96, 29, 50, 33, 32,
            30, 80, 78, 36, 57, 78, 38, 22, 34, 5, 62, 1, 8, 40, 93, 67, 5, 23, 30, 36, 37, 48, 94, 55,
            75, 40, 49, 5, 35, 10, 52, 78, 57, 11, 27, 33, 86, 18, 95, 42, 61, 69, 58, 54, 28, 9, 38, 35,
            14, 93, 42, 94, 75, 68, 91, 33, 16, 1, 42, 96, 38, 72, 25, 59, 28, 50, 38, 20, 48, 16, 49, 36,
            56, 32, 65, 4, 7, 5, 88, 81, 7, 76, 98, 24, 3, 46, 6, 32, 57, 17, 38, 31, 32, 92, 78, 60, 2,
            86, 87, 42, 75, 94, 51, 29, 24, 13, 85, 38, 38, 87, 90, 16, 2, 6, 66, 51, 73, 38, 63, 99, 43,
            82, 100, 6, 42, 32, 31, 59, 39, 78, 3, 38, 19, 38, 74, 42, 37, 38, 51, 37, 77, 26, 97, 47, 98,
            89, 63, 38, 54, 70
        ), pairs(
            37, 17, 48, 79, 76, 47, 79, 68, 7, 96, 34, 94, 97, 35, 40, 97, 4, 77, 87, 77, 11, 17, 43, 68,
            33, 86, 52, 76, 20, 44, 19, 91, 36, 56, 13, 21, 42, 91, 79, 74, 45, 99, 24, 1, 96, 58, 99, 30,
            46, 85, 2, 53, 44, 66, 92, 97, 51, 34, 40, 6, 47, 12, 63, 47, 45, 40, 10, 93, 79, 37, 33, 21,
            54, 35, 62, 54, 15, 22, 68, 9, 67, 41, 52, 15, 53, 12, 48, 75, 96, 23, 83, 93, 50, 9, 46, 4,
            66, 45, 42, 85, 15, 12, 95, 22, 7, 9, 10, 44, 33, 16, 52, 65, 7, 67, 98, 87, 5, 44, 55, 18,
            48, 37, 13, 26, 31, 51, 88, 87, 26, 40, 57, 91, 70, 52, 88, 24, 75, 100, 38, 63, 42, 74, 80,
            62, 47, 59, 99, 15, 80, 77, 46, 35, 3, 97, 42, 100, 88, 6, 13, 43, 97, 48, 83, 10, 17, 50, 60,
            63, 94, 100, 41, 16, 22, 38, 79, 81, 70, 99, 66, 57, 50, 35, 56, 1, 66, 2, 79, 15, 28, 74, 78,
            92, 8, 5, 81, 59, 3, 5, 36, 36
        ),
            60, 58, 55, 59, 62, 60, 61, 57, 66, 65, 66, 59, 62, 62, 60, 64, 62, 62, 65, 61, 64, 61, 68,
            63, 67, 61, 58, 56, 57, 61, 60, 60, 63, 66, 57, 64, 65, 67, 65, 57, 71, 60, 63, 60, 60, 65,
            64, 64, 61, 63, 65, 62, 55, 61, 63, 63, 60, 59, 65, 61, 65, 65, 61, 63, 66, 63, 63, 59, 61,
            65, 65, 65, 61, 66, 66, 67, 61, 63, 60, 58, 60, 67, 57, 63, 62, 71, 63, 59, 65, 59, 61, 64,
            58, 58, 58, 61, 60, 63, 59, 64);

        Random random = new Random(3149);
        for (int t = 0; t < 700; t++) {                     // every pair of every small tree
            int n = 1 + random.nextInt(9);
            check(coins(random, n, 1 + random.nextInt(4)), tree(random, n, random.nextInt(4), true), allPairs(n));
        }
        for (int t = 0; t < 150; t++) {
            int n = 10 + random.nextInt(150);
            check(coins(random, n, 1 + random.nextInt(t % 2 == 0 ? 4 : n)), tree(random, n, random.nextInt(4), true),
                queries(random, n, 200, n));
        }
        for (int t = 0; t < 8; t++) {
            check(coins(random, 1500, 1 + random.nextInt(60)), tree(random, 1500, t % 4, true),
                queries(random, 1500, 1000, 1500));
        }
        // The largest inputs: paths, stars, random trees, with few and with many coins
        int max = 200_000;
        for (int kind = 0; kind < 4; kind++) {
            check(coins(random, max, kind % 2 == 0 ? 3 : max / 1000), tree(random, max, kind, true),
                queries(random, max, max, 6));
        }
        int[] one = new int[max];
        one[max - 1] = 1;                                   // the coin at the far end of a path
        int[][] far = queries(random, max, max, 4);
        far[0] = new int[] {1, 1};
        check(one, tree(random, max, 3, false), far);
        one[max / 2] = 1;
        far = queries(random, max, max, 4);
        far[0] = new int[] {1, max};
        check(one, tree(random, max, 3, false), far);
        System.out.println("PASS " + cases + " cases");
    }
}
