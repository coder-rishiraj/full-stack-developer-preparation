import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Fixed-Length Paths I page (run by `npm run problems:verify`).
 * Small trees are compared with the distances between all pairs of nodes, which are built row by row
 * from the parents. Trees with at most 12 nodes are also compared with Floyd-Warshall. Large trees have
 * a known formula, or a small k for which the neighbourhood of each node can be searched.
 * Slow rungs: the walk from every node (method "nodesAt") gets at most 2,000 nodes. The version that
 * goes from the root down without a centre (it has "pathsThrough" but no "findCentre") skips trees
 * whose levels add up to more than 20 million.
 */
class Tests {
    static int cases = 0;
    static int nodeLimit = Integer.MAX_VALUE;
    static long levelSumLimit = Long.MAX_VALUE;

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

    /** Checks the limits and that the edges form a tree. Returns {parents, order from node 1}. */
    static int[][] root(int n, int k, int[] ends) {
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad n: " + n);
        if (k < 1 || k > n) throw new IllegalStateException("bad k: " + k);
        if (ends.length != 2 * (n - 1)) throw new IllegalStateException("a tree has n - 1 edges");
        int[] start = new int[n + 2], place = new int[n + 2], other = new int[ends.length];
        for (int v : ends) {
            if (v < 1 || v > n) throw new IllegalStateException("bad node: " + v);
            start[v + 1]++;
        }
        for (int v = 1; v <= n + 1; v++) place[v] = start[v] += start[v - 1];
        for (int i = 0; i < ends.length; i++) other[place[ends[i]]++] = ends[i ^ 1];
        int[] parent = new int[n + 1], order = new int[n];
        order[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            for (int j = start[order[i]]; j < start[order[i] + 1]; j++) {
                int u = other[j];
                if (u == parent[order[i]]) continue;
                if (u == 1 || parent[u] != 0) throw new IllegalStateException("the edges contain a circle");
                parent[u] = order[i];
                order[size++] = u;
            }
        }
        if (size != n) throw new IllegalStateException("not connected");
        return new int[][] {parent, order};
    }

    static long levelSum(int[][] rooted) {
        int[] level = new int[rooted[0].length];
        long sum = 0;
        for (int v : rooted[1]) {
            level[v] = v == 1 ? 0 : level[rooted[0][v]] + 1;
            sum += level[v];
        }
        return sum;
    }

    static String text(int n, int k, int[] ends) {
        StringBuilder text = new StringBuilder().append(n).append(' ').append(k).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        return text.toString();
    }

    static void refuse(int n, int k, int... ends) throws Exception {
        try {
            expect(0, n, k, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + k + " " + Arrays.toString(ends));
    }

    /** Each new node hangs on one of the last `reach` nodes. With mix: random names, order and direction. */
    static int[] random(int n, int reach, boolean mix, Random r) {
        int[] name = new int[n], ends = new int[2 * (n - 1)];
        for (int i = 0; i < n; i++) name[i] = i + 1;
        for (int i = n - 1; mix && i > 0; i--) {
            int j = r.nextInt(i + 1), t = name[i];
            name[i] = name[j];
            name[j] = t;
        }
        for (int i = 1; i < n; i++) {
            int a = name[i], b = name[i - 1 - r.nextInt(Math.min(i, reach))];
            boolean swap = mix && r.nextBoolean();
            ends[2 * i - 2] = swap ? a : b;
            ends[2 * i - 1] = swap ? b : a;
        }
        for (int i = n - 2; mix && i > 0; i--) {
            int j = r.nextInt(i + 1);
            for (int c = 0; c < 2; c++) {
                int t = ends[2 * i + c];
                ends[2 * i + c] = ends[2 * j + c];
                ends[2 * j + c] = t;
            }
        }
        return ends;
    }

    static int[] star(int n, int centre) {
        int[] ends = new int[2 * (n - 1)];
        for (int v = 1, i = 0; v <= n; v++) {
            if (v == centre) continue;
            ends[i++] = centre;
            ends[i++] = v;
        }
        return ends;
    }

    /** A path of m nodes 1..m, and one leaf m + v at each node v of it. */
    static int[] comb(int m) {
        int[] ends = new int[2 * (2 * m - 1)];
        int i = 0;
        for (int v = 1; v <= m; v++) {
            if (v > 1) {
                ends[i++] = v - 1;
                ends[i++] = v;
            }
            ends[i++] = v;
            ends[i++] = m + v;
        }
        return ends;
    }

    static long combPaths(int m, int k) {
        long bothOnPath = Math.max(0, m - k);
        long oneLeaf = k == 1 ? m : 2L * Math.max(0, m - (k - 1));
        long twoLeaves = k < 3 ? 0 : Math.max(0, m - (k - 2));
        return bothOnPath + oneLeaf + twoLeaves;
    }

    /** answer[d] = pairs at distance d. The row of a new node is the row of its parent plus 1. */
    static long[] allPairs(int n, int[][] rooted) {
        int[][] dist = new int[n + 1][n + 1];
        long[] answer = new long[n + 1];
        for (int i = 1; i < n; i++) {
            int v = rooted[1][i], p = rooted[0][v];
            for (int j = 0; j < i; j++) {
                int u = rooted[1][j];
                dist[v][u] = dist[u][v] = dist[p][u] + 1;
                answer[dist[v][u]]++;
            }
        }
        return answer;
    }

    static long[] floyd(int n, int[] ends) {
        int[][] dist = new int[n + 1][n + 1];
        for (int a = 1; a <= n; a++) for (int b = 1; b <= n; b++) dist[a][b] = a == b ? 0 : 1000;
        for (int i = 0; i < ends.length; i += 2) dist[ends[i]][ends[i + 1]] = dist[ends[i + 1]][ends[i]] = 1;
        for (int m = 1; m <= n; m++) for (int a = 1; a <= n; a++) for (int b = 1; b <= n; b++) {
            dist[a][b] = Math.min(dist[a][b], dist[a][m] + dist[m][b]);
        }
        long[] answer = new long[n + 1];
        for (int a = 1; a <= n; a++) for (int b = 1; b < a; b++) answer[dist[a][b]]++;
        return answer;
    }

    /** For a small k and many nodes: search the neighbourhood of each node. Uses sorted link arrays. */
    static long nearby(int n, int k, int[] ends) {
        int[] start = new int[n + 2], place = new int[n + 2], other = new int[ends.length];
        for (int v : ends) start[v + 1]++;
        for (int v = 1; v <= n + 1; v++) place[v] = start[v] += start[v - 1];
        for (int i = 0; i < ends.length; i++) other[place[ends[i]]++] = ends[i ^ 1];
        long twice = 0;
        for (int v = 1; v <= n; v++) twice += deeper(v, 0, k, start, other);
        return twice / 2;
    }

    static long deeper(int v, int from, int steps, int[] start, int[] other) {
        if (steps == 0) return 1;
        long found = 0;
        for (int j = start[v]; j < start[v + 1]; j++) if (other[j] != from) found += deeper(other[j], v, steps - 1, start, other);
        return found;
    }

    /** Compares with a value that is known from elsewhere. */
    static void expect(long wanted, int n, int k, int... ends) throws Exception {
        int[][] rooted = root(n, k, ends);
        if (n <= 12 && floyd(n, ends)[k] != wanted) throw new IllegalStateException("bad expected value " + wanted);
        if (n > nodeLimit || levelSum(rooted) > levelSumLimit) return;
        String got = run(text(n, k, ends)).trim();
        if (!got.equals(Long.toString(wanted))) {
            throw new AssertionError("n = " + n + ", k = " + k + (n <= 30 ? " " + Arrays.toString(ends) : "")
                    + ": expected " + wanted + ", got " + got);
        }
        cases++;
    }

    static void check(int n, int k, int[] ends) throws Exception {
        expect(allPairs(n, root(n, k, ends))[k], n, k, ends);
    }

    public static void main(String[] args) throws Exception {
        boolean centre = false, through = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("nodesAt")) nodeLimit = 2_000;
            if (m.getName().equals("findCentre")) centre = true;
            if (m.getName().equals("pathsThrough")) through = true;
        }
        if (through && !centre) levelSumLimit = 20_000_000;
        refuse(0, 1);
        refuse(1, 2);
        refuse(3, 0, 1, 2, 2, 3);
        refuse(3, 1, 1, 2);
        refuse(3, 1, 1, 2, 2, 1);
        refuse(4, 2, 1, 2, 2, 3, 3, 1);
        refuse(2, 1, 1, 3);
        refuse(3, 2, 1, 2, 2, 3);                           // a wrong expected value is noticed as well

        // Examples, dry runs, edge cases
        expect(4, 5, 2, 1, 2, 2, 3, 3, 4, 3, 5);
        expect(8, 8, 3, 1, 2, 2, 3, 3, 4, 4, 5, 3, 6, 6, 7, 6, 8);
        for (int k = 1; k <= 8; k++) check(8, k, new int[] {1, 2, 2, 3, 3, 4, 4, 5, 3, 6, 6, 7, 6, 8});
        expect(0, 1, 1);
        expect(1, 2, 1, 1, 2);
        expect(0, 2, 2, 1, 2);
        expect(4, 5, 1, 1, 2, 2, 3, 3, 4, 3, 5);
        expect(0, 5, 5, 1, 2, 2, 3, 3, 4, 3, 5);
        expect(1, 6, 5, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6);
        expect(2, 6, 4, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6);
        expect(10, 6, 2, 6, 1, 6, 2, 6, 3, 6, 4, 6, 5);
        expect(0, 6, 3, 6, 1, 6, 2, 6, 3, 6, 4, 6, 5);
        // The official CSES test stored with this site
        expect(9, 10, 3, 1, 2, 2, 3, 2, 4, 2, 5, 1, 6, 6, 7, 6, 8, 7, 9, 7, 10);

        Random r = new Random(42);
        for (int t = 0; t < 600; t++) {
            int n = 1 + r.nextInt(12);
            check(n, 1 + r.nextInt(Math.min(n, 1 + r.nextInt(12))), random(n, 1 + r.nextInt(12), true, r));
        }
        for (int t = 0; t < 40; t++) {
            int n = 1 + r.nextInt(400), reach = 1 + r.nextInt(30);
            check(n, 1 + r.nextInt(Math.min(n, 2 + 2 * n / reach)), random(n, reach, t % 2 == 0, r));
        }
        for (int reach : new int[] {1, 2, 4, 2_000}) check(2_000, reach > 4 ? 12 : 500, random(2_000, reach, true, r));
        for (int k = 1; k <= 10; k++) check(12, k, comb(6));
        for (int k = 1; k <= 7; k++) if (combPaths(6, k) != floyd(12, comb(6))[k]) throw new IllegalStateException("comb formula");

        // The largest inputs
        int n = 200_000;
        long starPaths = 199_999L * 199_998 / 2;            // 19,999,700,001: more than an int can hold
        expect(starPaths, n, 2, star(n, 1));
        expect(starPaths, n, 2, star(n, n));
        expect(n - 1, n, 1, star(n, n));
        int[] hubs = new int[2 * (n - 2)];                  // 1 has the children 2 and 3 with 99,998 leaves each
        hubs[0] = hubs[2] = 1;
        for (int v = 2; v < n; v++) {
            if (v > 3) hubs[2 * v - 4] = 2 + v % 2;
            hubs[2 * v - 3] = v;
        }
        expect(99_998L * 99_998, n - 1, 4, hubs);           // one product that is too large for an int
        expect(0, n, n, star(n, 1));
        expect(100_000, n, 100_000, random(n, 1, false, r));
        expect(1, n, n - 1, random(n, 1, true, r));
        expect(0, n, n, random(n, 1, false, r));
        expect(combPaths(n / 2, 3), n, 3, comb(n / 2));
        expect(combPaths(n / 2, 50_000), n, 50_000, comb(n / 2));
        int[] flat = random(n, n, true, r), narrow = random(n, 3, true, r);
        expect(nearby(n, 4, flat), n, 4, flat);
        expect(nearby(n, 6, narrow), n, 6, narrow);
        System.out.println("PASS " + cases + " cases");
    }
}
