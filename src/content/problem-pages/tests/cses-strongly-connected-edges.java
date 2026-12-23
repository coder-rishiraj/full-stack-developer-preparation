import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Strongly Connected Edges page (run by `npm run problems:verify`).
 * Any valid choice of directions is accepted, in any order of the lines: each edge must be used once, and node 1
 * must reach all nodes along the arrows and against them. IMPOSSIBLE is accepted only if there is no solution.
 * For small graphs that is found out by taking out each edge and merging groups, and for the smallest ones by
 * trying all directions too. Large graphs are built so that the answer is known.
 * Slow rungs: the one that tries all directions (method "reachesEverything") gets at most 10 edges and 8 nodes.
 * The one that takes out every edge (method "connectedWithout") gets at most 1,000 nodes.
 */
class Tests {
    static int cases = 0;
    static int nodeLimit = Integer.MAX_VALUE, edgeLimit = Integer.MAX_VALUE;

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

    static long key(int a, int b) {
        return Math.min(a, b) * 1_000_000L + Math.max(a, b);
    }

    /** Refuses input that the statement does not allow, and returns the edges as a set. */
    static Set<Long> valid(int n, int[] ends) {
        int m = ends.length / 2;
        if (n < 1 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (ends.length % 2 != 0 || m < 1 || m > 200_000) throw new IllegalStateException("bad m");
        Set<Long> edges = new HashSet<>();
        for (int i = 0; i < ends.length; i += 2) {
            int a = ends[i], b = ends[i + 1];
            if (a < 1 || a > n || b < 1 || b > n) throw new IllegalStateException("bad node");
            if (a == b) throw new IllegalStateException("an edge from a node to itself");
            if (!edges.add(key(a, b))) throw new IllegalStateException("the same edge twice");
        }
        return edges;
    }

    static int find(int[] group, int v) {
        while (group[v] != v) v = group[v] = group[group[v]];
        return v;
    }

    /** Is the graph connected without edge number `without`? */
    static boolean connected(int n, int[] ends, int without) {
        int[] group = new int[n + 1];
        for (int v = 1; v <= n; v++) group[v] = v;
        int groups = n;
        for (int i = 0; i < ends.length; i += 2) {
            if (i / 2 == without) continue;
            int a = find(group, ends[i]), b = find(group, ends[i + 1]);
            if (a != b) groups--;
            group[a] = b;
        }
        return groups == 1;
    }

    static boolean solvable(int n, int[] ends) {
        for (int edge = 0; edge < ends.length / 2; edge++) if (!connected(n, ends, edge)) return false;
        return true;
    }

    /** Does node 1 reach all nodes with the arrows ends[2i + shift] -> ends[2i + 1 - shift]? */
    static boolean reaches(int n, int[] ends, int shift) {
        int[] start = new int[n + 2], place = new int[n + 2], to = new int[ends.length / 2];
        for (int i = 0; i < ends.length; i += 2) start[ends[i + shift] + 1]++;
        for (int v = 1; v <= n + 1; v++) place[v] = start[v] += start[v - 1];
        for (int i = 0; i < ends.length; i += 2) to[place[ends[i + shift]]++] = ends[i + 1 - shift];
        boolean[] seen = new boolean[n + 1];
        int[] list = new int[n];
        int size = 0;
        seen[1] = true;
        list[size++] = 1;
        for (int i = 0; i < size; i++) {
            for (int k = start[list[i]]; k < start[list[i] + 1]; k++) {
                if (seen[to[k]]) continue;
                seen[to[k]] = true;
                list[size++] = to[k];
            }
        }
        return size == n;
    }

    static boolean strong(int n, int[] arrows) {
        return reaches(n, arrows, 0) && reaches(n, arrows, 1);
    }

    /** Tries all directions. */
    static boolean anyDirections(int n, int[] ends) {
        for (int flips = 0; flips < 1 << ends.length / 2; flips++) {
            int[] arrows = ends.clone();
            for (int i = 0; i < ends.length / 2; i++) {
                if ((flips >> i & 1) == 0) continue;
                arrows[2 * i] = ends[2 * i + 1];
                arrows[2 * i + 1] = ends[2 * i];
            }
            if (strong(n, arrows)) return true;
        }
        return false;
    }

    static void check(boolean possible, int n, int[] ends) throws Exception {
        Set<Long> edges = valid(n, ends);
        int m = ends.length / 2;
        if (n <= 60 && solvable(n, ends) != possible) throw new IllegalStateException("bad expected value");
        if (m <= 7 && anyDirections(n, ends) != possible) throw new IllegalStateException("references differ");
        if (n > nodeLimit || m > edgeLimit) return;
        StringBuilder text = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String got = run(text.toString()).trim();
        String shown = m > 20 ? "n = " + n + ", m = " + m : text + "-> " + got;
        if (got.equals("IMPOSSIBLE")) {
            if (possible) throw new AssertionError("there is a solution: " + shown);
        } else {
            if (!possible) throw new AssertionError("there is no solution: " + shown);
            int[] arrows = Arrays.stream(got.split("\\s+")).mapToInt(Integer::parseInt).toArray();
            if (arrows.length != 2 * m) throw new AssertionError("wrong number of lines: " + shown);
            for (int i = 0; i < arrows.length; i += 2) {
                if (!edges.remove(key(arrows[i], arrows[i + 1]))) throw new AssertionError("wrong edge: " + shown);
            }
            if (!strong(n, arrows)) throw new AssertionError("not strongly connected: " + shown);
        }
        cases++;
    }

    static void expect(boolean possible, int n, int... ends) throws Exception {
        check(possible, n, ends);
    }

    static void refuse(boolean possible, int n, int... ends) throws Exception {
        try {
            check(possible, n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    /** The given edges and random further ones, up to m. With mix: random names, order and ends. */
    static int[] extend(int n, int[] ends, int m, boolean mix, Random r) {
        Set<Long> edges = new HashSet<>();
        int[] all = Arrays.copyOf(ends, 2 * m);
        for (int i = 0; i < ends.length; i += 2) edges.add(key(ends[i], ends[i + 1]));
        for (int used = ends.length; used < 2 * m; ) {
            int a = 1 + r.nextInt(n), b = 1 + r.nextInt(n);
            if (a == b || !edges.add(key(a, b))) continue;
            all[used++] = a;
            all[used++] = b;
        }
        if (!mix) return all;
        int[] name = new int[n + 1];
        for (int v = 1; v <= n; v++) name[v] = v;
        for (int v = n; v > 1; v--) {
            int j = 1 + r.nextInt(v), t = name[v];
            name[v] = name[j];
            name[j] = t;
        }
        for (int i = m - 1; i >= 0; i--) {
            int j = r.nextInt(i + 1), swap = r.nextInt(2), a = all[2 * j], b = all[2 * j + 1];
            all[2 * j] = all[2 * i];
            all[2 * j + 1] = all[2 * i + 1];
            all[2 * i + swap] = name[a];
            all[2 * i + 1 - swap] = name[b];
        }
        return all;
    }

    /** from - from+1 - ... - to, and back to `from` if closed. */
    static int[] line(int from, int to, boolean closed) {
        int[] ends = new int[2 * (to - from + (closed ? 1 : 0))];
        for (int i = 0; i < ends.length / 2; i++) {
            ends[2 * i] = from + i;
            ends[2 * i + 1] = from + i == to ? from : from + i + 1;
        }
        return ends;
    }

    static int[] join(int[] a, int... b) {
        int[] all = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, all, a.length, b.length);
        return all;
    }

    /** Triangles in a row. Two neighbours share a node. */
    static int[] triangles(int count) {
        int[] ends = new int[6 * count];
        for (int t = 0; t < count; t++) {
            int v = 2 * t + 1;
            int[] edges = {v, v + 1, v, v + 2, v + 1, v + 2};
            System.arraycopy(edges, 0, ends, 6 * t, 6);
        }
        return ends;
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("connectedWithout")) nodeLimit = 1_000;
            if (method.getName().equals("reachesEverything")) {
                nodeLimit = 8;
                edgeLimit = 10;
            }
        }
        refuse(true, 1);
        refuse(true, 2, 1, 1);
        refuse(true, 2, 1, 2, 2, 1);
        refuse(true, 2, 1, 3);
        refuse(true, 2, 1, 2);                              // wrong expected value

        // Examples, dry runs, edge cases
        expect(true, 3, 1, 2, 1, 3, 2, 3);
        expect(true, 5, 1, 2, 1, 3, 2, 3, 3, 4, 3, 5, 4, 5);
        expect(false, 4, 1, 2, 1, 3, 2, 3, 3, 4);
        expect(false, 2, 1, 2);
        expect(false, 3, 1, 2);
        expect(false, 6, 1, 2, 2, 3, 3, 1, 4, 5, 5, 6, 6, 4);
        expect(false, 6, 1, 2, 2, 3, 3, 1, 3, 4, 4, 5, 5, 6, 6, 4);
        expect(false, 4, 2, 3, 3, 4, 4, 2);
        expect(false, 4, 1, 2, 2, 3, 3, 4);
        expect(true, 4, 1, 2, 1, 3, 1, 4, 2, 3, 2, 4, 3, 4);
        // The official CSES tests stored with this site
        expect(true, 4, 2, 1, 2, 3, 1, 4, 4, 3);
        expect(false, 4, 2, 3, 4, 2, 4, 1, 1, 2);
        expect(false, 4, 3, 2, 1, 4, 2, 1);
        expect(false, 6, 5, 4, 4, 2, 3, 6, 1, 6, 5, 2, 1, 3);
        expect(false, 5, 4, 1, 2, 1, 4, 3, 2, 4, 1, 3, 3, 5);
        expect(true, 6, 5, 6, 1, 6, 3, 5, 2, 1, 4, 3, 2, 4, 2, 3, 1, 5);
        expect(true, 9, 3, 9, 7, 2, 5, 4, 4, 1, 7, 8, 9, 2, 9, 1, 5, 6, 8, 3, 4, 6, 8, 5);
        expect(false, 6, 1, 2, 1, 3, 2, 3, 3, 4, 4, 5, 5, 6, 6, 4);
        expect(true, 7, 1, 2, 2, 3, 3, 1, 1, 4, 4, 7, 7, 1, 3, 5, 5, 6, 6, 3);
        expect(false, 6, 1, 6, 1, 4, 4, 6, 6, 3, 3, 2, 2, 5, 3, 5);
        Random r = new Random(45);
        for (int t = 0; t < 1500; t++) {
            int n = 2 + r.nextInt(6), most = n * (n - 1) / 2;
            int[] ends = extend(n, new int[0], 1 + r.nextInt(Math.min(most, 9)), true, r);
            check(solvable(n, ends), n, ends);
        }
        for (int t = 0; t < 300; t++) {
            int n = 5 + r.nextInt(50);
            int[] ends = extend(n, new int[0], n + r.nextInt(n), true, r);
            check(solvable(n, ends), n, ends);
            check(true, n, extend(n, line(1, n, true), n + r.nextInt(n / 2), true, r));
        }
        check(true, 999, triangles(499));
        check(true, 1_000, extend(1_000, line(1, 1_000, true), 2_000, true, r));
        // The largest inputs
        int n = 100_000, m = 200_000, half = n / 2;
        check(true, n, line(1, n, true));
        check(false, n, line(1, n, false));
        check(true, n, extend(n, line(1, n, true), m, false, r));
        check(true, n, extend(n, line(1, n, true), m, true, r));
        check(true, n - 1, triangles(half - 1));
        check(true, n - 1, extend(n - 1, triangles(half - 1), 3 * (half - 1), true, r));
        int[] parts = join(line(1, half, true), line(half + 1, n, true));
        check(false, n, parts);
        check(false, n, join(parts, 77, half + 99));        // one edge between two circles
        check(true, n, join(parts, 77, half + 99, 78, half + 500));
        check(false, n, join(line(1, n - 1, true), n - 1, n));
        check(false, n, extend(n - 1, line(1, n - 1, true), m, false, r));  // node n has no edge
        System.out.println("PASS " + cases + " cases");
    }
}
