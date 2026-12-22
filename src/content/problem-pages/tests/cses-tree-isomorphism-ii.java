import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Tree Isomorphism II page (run by `npm run problems:verify`).
 * Small cases are checked with an independent brute force: try every way to rename the nodes and
 * compare the edges. Large cases are built so that the answer is known: a renamed and shuffled copy
 * (YES), or a copy with one leaf moved so that the sorted list of all degrees or the longest path
 * differs (NO). Many cases go into one input, so a program that carries something over fails.
 * Slow programs: the one that tries every renaming (method "rename", factorial time) gets n up to 8.
 * The one that tries every root (method "sameFromSomeRoot", n times the work of one root) gets n up to
 * 300. Only the program with the centres gets the largest inputs.
 */
class Tests {
    static int cases = 0;
    static final Random random = new Random(1701);
    static final List<int[][]> firsts = new ArrayList<>(), seconds = new ArrayList<>();
    static final StringBuilder expected = new StringBuilder();
    static int total = 0;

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

    static int find(int[] parent, int v) {
        while (parent[v] != v) v = parent[v] = parent[parent[v]];
        return v;
    }

    /** Refuses anything that is not a tree on the nodes 1, …, n. */
    static void validate(int[][] edges) {
        int n = edges.length + 1;
        if (n < 2 || n > 100_000) throw new IllegalStateException("bad test case: n = " + n);
        int[] parent = new int[n + 1];
        for (int v = 1; v <= n; v++) parent[v] = v;
        for (int[] e : edges) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("bad test case: label");
            int a = find(parent, e[0]), b = find(parent, e[1]);
            if (a == b) throw new IllegalStateException("bad test case: a cycle");
            parent[a] = b;
        }
    }

    static void refuses(int[][] edges) {
        try {
            validate(edges);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was not refused");
    }

    /** Tries every renaming of the nodes. */
    static boolean brute(int[][] a, int[][] b) {
        int n = a.length + 1;
        boolean[][] edge = new boolean[n + 1][n + 1];
        for (int[] e : b) edge[e[0]][e[1]] = edge[e[1]][e[0]] = true;
        int[] to = new int[n + 1];
        return rename(1, n, to, new boolean[n + 1], a, edge);
    }

    static boolean rename(int v, int n, int[] to, boolean[] taken, int[][] a, boolean[][] edge) {
        if (v > n) {
            for (int[] e : a) if (!edge[to[e[0]]][to[e[1]]]) return false;
            return true;
        }
        for (int w = 1; w <= n; w++) {
            if (taken[w]) continue;
            taken[w] = true;
            to[v] = w;
            if (rename(v + 1, n, to, taken, a, edge)) return true;
            taken[w] = false;
        }
        return false;
    }

    static final int[][] DRY = tree(1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 2, 7);
    static final int[][] DRY_COPY = tree(1, 2, 2, 3, 3, 4, 4, 7, 1, 5, 1, 6);

    static void add(int[][] a, int[][] b, boolean answer) throws Exception {
        validate(a);
        validate(b);
        if (a.length != b.length) throw new IllegalStateException("bad test case: two sizes");
        if (total + a.length + 1 > 100_000 || firsts.size() == 1000) flush();
        firsts.add(a);
        seconds.add(b);
        total += a.length + 1;
        expected.append(answer ? "YES\n" : "NO\n");
    }

    static void flush() throws Exception {
        if (firsts.isEmpty()) return;
        StringBuilder in = new StringBuilder().append(firsts.size()).append('\n');
        for (int i = 0; i < firsts.size(); i++) {
            in.append(firsts.get(i).length + 1).append('\n');
            for (int[] e : firsts.get(i)) in.append(e[0]).append(' ').append(e[1]).append('\n');
            for (int[] e : seconds.get(i)) in.append(e[0]).append(' ').append(e[1]).append('\n');
        }
        String[] got = run(in.toString()).trim().split("\\s+"), want = expected.toString().trim().split("\n");
        if (got.length != want.length) throw new AssertionError(got.length + " answers for " + want.length + " tests");
        for (int i = 0; i < want.length; i++) {
            if (got[i].equals(want[i])) continue;
            String detail = firsts.get(i).length > 12 ? "" : text(firsts.get(i)) + "and" + text(seconds.get(i));
            throw new AssertionError("test " + (i + 1) + " with n = " + (firsts.get(i).length + 1) + ": printed " + got[i] + ", expected " + want[i] + detail);
        }
        cases += want.length;
        firsts.clear();
        seconds.clear();
        expected.setLength(0);
        total = 0;
    }

    static String text(int[][] edges) {
        StringBuilder s = new StringBuilder(" ");
        for (int[] e : edges) s.append(e[0]).append('-').append(e[1]).append(' ');
        return s.toString();
    }

    static void small(int[][] a, int[][] b) throws Exception {
        add(a, b, brute(a, b));
    }

    static int[][] tree(int... flat) {
        int[][] edges = new int[flat.length / 2][];
        for (int i = 0; i < edges.length; i++) edges[i] = new int[] {flat[2 * i], flat[2 * i + 1]};
        return edges;
    }

    /** Edges from a parent array: node v hangs below parent[v] < v. */
    static int[][] fromParents(int[] parent) {
        int[][] edges = new int[parent.length - 2][];
        for (int v = 2; v < parent.length; v++) edges[v - 2] = new int[] {parent[v], v};
        return edges;
    }

    static int[] shape(int kind, int n) {
        int[] parent = new int[n + 1];
        for (int v = 2; v <= n; v++) {
            parent[v] = switch (kind) {
                case 0 -> v - 1;                              // chain
                case 1 -> 1;                                  // star
                case 2 -> v <= n / 2 ? v - 1 : Math.max(1, n / 2);   // broom
                case 3 -> v / 2;                              // complete binary tree
                case 4 -> v % 2 == 0 ? Math.max(1, v - 2) : v - 1;   // chain with a leaf at every node
                case 5 -> Math.max(1, v - 1 - random.nextInt(3));    // deep random tree
                default -> 1 + random.nextInt(v - 1);         // flat random tree
            };
        }
        return parent;
    }

    /** The same tree: all nodes renamed, edges in another order and direction. */
    static int[][] shuffled(int[][] edges) {
        int n = edges.length + 1;
        int[] to = new int[n + 1];
        for (int v = 1; v <= n; v++) to[v] = v;
        for (int v = n; v > 1; v--) {
            int w = 1 + random.nextInt(v), x = to[v];
            to[v] = to[w];
            to[w] = x;
        }
        int[][] out = new int[n - 1][];
        for (int i = 0; i < n - 1; i++) {
            int a = to[edges[i][0]], b = to[edges[i][1]];
            out[i] = random.nextBoolean() ? new int[] {a, b} : new int[] {b, a};
        }
        for (int i = n - 2; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int[] x = out[i];
            out[i] = out[j];
            out[j] = x;
        }
        return out;
    }

    static int farthest(List<List<Integer>> near, int start, int[] distance) {
        int[] order = new int[distance.length];
        java.util.Arrays.fill(distance, -1);
        distance[start] = 0;
        order[0] = start;
        int filled = 1;
        for (int i = 0; i < filled; i++) {
            for (int w : near.get(order[i])) {
                if (distance[w] != -1) continue;
                distance[w] = distance[order[i]] + 1;
                order[filled++] = w;
            }
        }
        return order[filled - 1];
    }

    /** Two facts that no renaming changes: how many nodes have each degree, and the longest path. */
    static String facts(int[][] edges) {
        int n = edges.length + 1;
        List<List<Integer>> near = new ArrayList<>();
        for (int v = 0; v <= n; v++) near.add(new ArrayList<>());
        for (int[] e : edges) {
            near.get(e[0]).add(e[1]);
            near.get(e[1]).add(e[0]);
        }
        java.util.TreeMap<Integer, Integer> degrees = new java.util.TreeMap<>();
        for (int v = 1; v <= n; v++) degrees.merge(near.get(v).size(), 1, Integer::sum);
        int[] distance = new int[n + 1];
        int end = farthest(near, 1, distance);
        end = farthest(near, end, distance);
        return degrees + " " + distance[end];
    }

    /** Hangs the last leaf somewhere else, so that one of the two facts changes. */
    static int[][] changed(int[] parent) {
        int n = parent.length - 1;
        String before = facts(fromParents(parent));
        for (int v = n - 1, tries = 0; v >= 1 && tries < 50; v = v > n - 25 ? v - 1 : v / 2, tries++) {
            int[] other = parent.clone();
            other[n] = v;
            if (!facts(fromParents(other)).equals(before)) return shuffled(fromParents(other));
        }
        throw new IllegalStateException("no change found");
    }

    static void known(int kind, int n) throws Exception {
        int[] parent = shape(kind, n);
        int[][] edges = fromParents(parent);
        add(edges, shuffled(edges), true);
        add(edges, changed(parent), false);
    }

    /** Node 1 has 2k neighbours; 2k more leaves hang below them, in pairs or one each. */
    static int[][] pairs(int k, boolean together) {
        int n = 1 + 4 * k;
        int[] parent = new int[n + 1];
        for (int v = 2; v <= 2 * k + 1; v++) parent[v] = 1;
        for (int i = 0; i < 2 * k; i++) parent[2 * k + 2 + i] = 2 + (together ? i / 2 * 2 : i);
        return fromParents(parent);
    }

    public static void main(String[] args) throws Exception {
        refuses(tree());
        refuses(tree(1, 2, 2, 1));
        refuses(tree(1, 2, 2, 4));
        refuses(tree(1, 2, 0, 3));

        // Examples, dry runs, edge cases and the inputs of sections 9 and 11
        small(tree(1, 2, 2, 3), tree(1, 2, 1, 3));
        small(tree(1, 2, 2, 3), tree(1, 3, 3, 2));
        small(DRY, DRY_COPY);
        small(tree(1, 2, 2, 3, 3, 4, 4, 5, 2, 6), tree(1, 2, 2, 3, 3, 4, 4, 5, 3, 6));
        small(tree(1, 2), tree(2, 1));
        small(tree(1, 2, 2, 3, 3, 4), tree(3, 1, 1, 4, 4, 2));
        small(tree(1, 2, 1, 3, 1, 4), tree(4, 1, 4, 2, 4, 3));
        small(tree(1, 2, 1, 3, 1, 4), tree(1, 2, 2, 3, 3, 4));
        small(tree(1, 2, 2, 3, 3, 4, 2, 5), tree(1, 2, 2, 3, 3, 4, 3, 5));
        // Every pair of trees given by parent arrays for n up to 6, and random pairs up to 8
        List<int[][]> all = new ArrayList<>();
        for (int n = 2; n <= 6; n++) {
            int start = all.size(), count = 1;
            for (int v = 2; v <= n; v++) count *= v - 1;
            for (int c = 0; c < count; c++) {
                int[] parent = new int[n + 1];
                for (int v = 2, rest = c; v <= n; rest /= v - 1, v++) parent[v] = 1 + rest % (v - 1);
                all.add(fromParents(parent));
            }
            for (int i = start; i < all.size(); i++) {
                for (int j = start; j < all.size(); j++) small(shuffled(all.get(i)), all.get(j));
            }
        }
        for (int round = 0; round < 600; round++) {
            int n = 7 + round % 2;
            int[][] a = fromParents(shape(5 + round % 2, n));
            int[][] b = round % 3 == 0 ? shuffled(a) : fromParents(shape(5 + round % 2, n));
            small(a, b);
        }
        flush();
        if (!has("rename")) {
            for (int round = 0; round < 140; round++) known(round % 7, 30 + round % 50);
            for (int kind = 0; kind <= 6; kind++) known(kind, 300);
            add(pairs(60, true), shuffled(pairs(60, true)), true);
            add(pairs(60, true), pairs(60, false), false);
            flush();
        }
        if (!has("rename") && !has("sameFromSomeRoot")) {
            for (int round = 0; round < 500; round++) known(round % 7, 100);   // t = 1000, sum of n = 10^5
            for (int kind = 0; kind <= 6; kind++) known(kind, 100_000);
            known(0, 99_999);                                                  // a chain with one centre
            add(pairs(24_999, true), shuffled(pairs(24_999, true)), true);
            add(pairs(24_999, true), pairs(24_999, false), false);
            flush();
        }
        System.out.println("PASS " + cases + " cases");
    }
}
