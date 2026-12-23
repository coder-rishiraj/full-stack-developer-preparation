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
 * Tests for every "public class Main" on the Necessary Roads page (run by `npm run problems:verify`).
 * The roads may be printed in any order and with either end first. The expected roads come from closing each road and
 * joining the ends of all others (union-find, up to 300 cities), and from a second method for all sizes: join the
 * two sides of every extra road along the tree and see which tree roads are left. Both are compared where possible.
 * Slow rungs: the two that search once per road (method "connectedWithout") get at most 1,000 cities. The one that
 * walks up along each extra road (method "markUp") gets only those large inputs whose extra roads are few or short.
 */
class Tests {
    static int cases = 0;
    static boolean searches = false, walksUp = false;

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

    /** How many of the cities can be reached from s, if one road and one city are closed (-1 or 0 = none)? */
    static int found(int n, int[] ends, int road, int city, int s) {
        int[] root = new int[n + 1];
        for (int v = 1; v <= n; v++) root[v] = v;
        for (int i = 0; i < ends.length; i += 2) {
            if (i / 2 == road || ends[i] == city || ends[i + 1] == city) continue;
            root[top(root, ends[i])] = top(root, ends[i + 1]);
        }
        int size = 0;
        for (int v = 1; v <= n; v++) if (top(root, v) == top(root, s)) size++;
        return size;
    }

    static int top(int[] root, int v) {
        while (root[v] != v) v = root[v] = root[root[v]];
        return v;
    }

    /** Refuses input that the statement does not allow. */
    static void valid(int n, int[] ends) {
        int m = ends.length / 2;
        if (n < 2 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (ends.length % 2 != 0 || m < 1 || m > 200_000) throw new IllegalStateException("bad m");
        Set<Long> roads = new HashSet<>();
        for (int i = 0; i < ends.length; i += 2) {
            int a = Math.min(ends[i], ends[i + 1]), b = Math.max(ends[i], ends[i + 1]);
            if (a < 1 || b > n || a == b) throw new IllegalStateException("bad road: " + a + " " + b);
            if (!roads.add((long) a * (n + 1) + b)) throw new IllegalStateException("repeated road: " + a + " " + b);
        }
        if (found(n, ends, -1, 0, 1) != n) throw new IllegalStateException("not connected");
    }

    static long key(int a, int b) {
        return Math.min(a, b) * 1_000_000L + Math.max(a, b);
    }

    static Set<Long> byClosing(int n, int[] ends) {
        Set<Long> list = new HashSet<>();
        for (int road = 0; road < ends.length / 2; road++) {
            if (found(n, ends, road, 0, 1) < n) list.add(key(ends[2 * road], ends[2 * road + 1]));
        }
        return list;
    }

    /** Every extra road closes a round trip: all cities on it are merged. The tree roads between groups remain. */
    static Set<Long> byMerging(int n, int[] ends) {
        int m = ends.length / 2;
        int[] at = new int[n + 2], other = new int[2 * m], up = new int[n + 1], deep = new int[n + 1], list = new int[n];
        for (int x : ends) at[x]++;
        for (int v = 1; v <= n + 1; v++) at[v] += at[v - 1];
        for (int i = 0; i < 2 * m; i++) other[--at[ends[i]]] = i ^ 1;
        int[] above = new int[n + 1];
        Arrays.fill(above, -1);
        list[0] = 1;
        for (int i = 0, size = 1; i < size; i++) {
            for (int j = at[list[i]]; j < at[list[i] + 1]; j++) {
                int w = ends[other[j]];
                if (w == 1 || up[w] != 0) continue;
                up[w] = list[i];
                above[w] = other[j] / 2;
                deep[w] = deep[list[i]] + 1;
                list[size++] = w;
            }
        }
        int[] root = new int[n + 1];                        // the highest city of the merged group
        for (int v = 1; v <= n; v++) root[v] = v;
        for (int road = 0; road < m; road++) {
            int a = top(root, ends[2 * road]), b = top(root, ends[2 * road + 1]);
            if (above[ends[2 * road]] == road || above[ends[2 * road + 1]] == road) continue;
            while (a != b) {
                if (deep[a] < deep[b]) {
                    int t = a;
                    a = b;
                    b = t;
                }
                root[a] = up[a];
                a = top(root, a);
            }
        }
        Set<Long> left = new HashSet<>();
        for (int v = 2; v <= n; v++) if (top(root, v) == v) left.add(key(v, up[v]));
        return left;
    }

    static Set<Long> necessary(int n, int[] ends) {
        valid(n, ends);
        Set<Long> list = byMerging(n, ends);
        if (n <= 300 && !list.equals(byClosing(n, ends))) throw new IllegalStateException("the two references differ");
        return list;
    }

    /**
     * A connected graph: city v is joined to one of the last `reach` cities before it (reach 1 gives a line), then up
     * to `extra` more roads between cities at most `span` apart. The cities get random names and the roads are mixed.
     */
    static int[] graph(int n, int reach, int extra, int span, Random r) {
        Set<Long> used = new HashSet<>();
        int[] ends = new int[2 * (n - 1 + extra)], name = new int[n + 1];
        int size = 0;
        for (int v = 1; v <= n; v++) {
            int j = 1 + r.nextInt(v);
            name[v] = name[j];
            name[j] = v;
        }
        for (int v = 2; v <= n; v++) {
            int w = v - 1 - r.nextInt(Math.min(reach, v - 1));
            used.add((long) w * (n + 1) + v);
            ends[size++] = name[v];
            ends[size++] = name[w];
        }
        for (int t = 0; t < extra; t++) {
            int v = 2 + r.nextInt(n - 1), w = v - 1 - r.nextInt(Math.min(span, v - 1));
            if (!used.add((long) w * (n + 1) + v)) continue;
            ends[size++] = name[w];
            ends[size++] = name[v];
        }
        ends = Arrays.copyOf(ends, size);
        for (int i = size / 2 - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            for (int k = 0; k < 2; k++) {
                int t = ends[2 * i + k];
                ends[2 * i + k] = ends[2 * j + k];
                ends[2 * j + k] = t;
            }
        }
        return ends;
    }

    static int[] line(int n) {
        int[] ends = new int[2 * (n - 1)];
        for (int v = 1; v < n; v++) {
            ends[2 * v - 2] = v;
            ends[2 * v - 1] = v + 1;
        }
        return ends;
    }

    static int[] circle(int n) {
        int[] ends = Arrays.copyOf(line(n), 2 * n);
        ends[2 * n - 2] = n;
        ends[2 * n - 1] = 1;
        return ends;
    }

    /** City c is joined to all others. */
    static int[] star(int n, int c) {
        int[] ends = new int[2 * (n - 1)];
        for (int v = 1, i = 0; v <= n; v++) {
            if (v == c) continue;
            ends[i++] = c;
            ends[i++] = v;
        }
        return ends;
    }

    static String text(int n, int[] ends) {
        StringBuilder text = new StringBuilder().append(n).append(' ').append(ends.length / 2).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        return text.toString();
    }

    static boolean right(Set<Long> want, String output) {
        String[] got = output.trim().split("\\s+");
        if (!got[0].equals("" + want.size()) || got.length != 1 + 2 * want.size()) return false;
        Set<Long> list = new HashSet<>();
        for (int i = 1; i < got.length; i += 2) list.add(key(Integer.parseInt(got[i]), Integer.parseInt(got[i + 1])));
        return list.equals(want);
    }

    static void check(int n, int... ends) throws Exception {
        Set<Long> want = necessary(n, ends);
        String got = run(text(n, ends));
        if (!right(want, got)) {
            throw new AssertionError("n = " + n + (n <= 30 ? " " + Arrays.toString(ends) + ": " + got + " not " + want : ""));
        }
        cases++;
    }

    static void expect(int k, int n, int... ends) throws Exception {
        if (necessary(n, ends).size() != k) throw new IllegalStateException("bad expected value " + k);
        check(n, ends);
    }

    static void refuse(int k, int n, int... ends) throws Exception {
        try {
            expect(k, n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    /** A line in which the cities of the last quarter have extra roads to the cities of the first quarter. */
    static int[] longDetours(int n) {
        int[] ends = new int[2 * (n / 4 + n - 1)];          // the extra roads first: then the walk takes the line
        for (int i = 0; i < n / 4; i++) {
            ends[2 * i] = i + 1;
            ends[2 * i + 1] = n - n / 4 + i + 1;
        }
        System.arraycopy(line(n), 0, ends, 2 * (n / 4), 2 * (n - 1));
        return ends;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("connectedWithout")) searches = true;
            if (m.getName().equals("markUp")) walksUp = true;
        }
        refuse(0, 1, 1, 1);
        refuse(0, 2);
        refuse(0, 2, 1, 2, 2, 1);
        refuse(1, 3, 1, 2);
        refuse(0, 2, 1, 2);                                 // wrong expected value
        if (right(necessary(2, new int[] {1, 2}), "0\n")) throw new AssertionError("a wrong output was accepted");
        if (!right(necessary(2, new int[] {1, 2}), "1\n2 1\n")) throw new AssertionError("either end may come first");

        // Examples, dry runs, edge cases
        expect(2, 5, 1, 2, 1, 4, 2, 4, 3, 5, 4, 5);
        expect(2, 8, 1, 2, 2, 3, 3, 1, 3, 4, 4, 5, 5, 6, 6, 7, 7, 4, 6, 8);
        expect(1, 2, 1, 2);
        expect(0, 3, 1, 2, 2, 3, 3, 1);
        expect(3, 4, 1, 2, 2, 3, 3, 4);
        expect(3, 4, 3, 1, 3, 2, 3, 4);
        expect(0, 5, 1, 2, 2, 3, 3, 1, 3, 4, 4, 5, 5, 3);
        expect(1, 6, 1, 2, 2, 3, 3, 1, 4, 5, 5, 6, 6, 4, 1, 4);
        // The official CSES tests stored with this site
        expect(9, 10, 1, 4, 4, 8, 3, 8, 3, 2, 7, 2, 7, 5, 5, 6, 9, 6, 9, 10);
        expect(0, 10, 2, 5, 2, 8, 8, 4, 4, 1, 1, 6, 7, 6, 3, 7, 10, 3, 9, 10, 7, 10, 9, 8, 9, 6, 1, 7, 2, 10, 6, 4, 7, 2, 4, 3, 4, 10, 9, 5, 8, 3);
        expect(6, 13, 1, 2, 1, 7, 2, 3, 2, 4, 4, 5, 4, 6, 5, 6, 7, 8, 7, 9, 8, 10, 9, 10, 9, 11, 10, 11, 10, 12, 12, 13);

        Random r = new Random(2076);
        for (int t = 0; t < 1500; t++) {
            int n = 2 + r.nextInt(8);
            check(n, graph(n, 1 + r.nextInt(n), r.nextInt(n), 1 + r.nextInt(n), r));
        }
        for (int t = 0; t < 60; t++) {
            int n = 2 + r.nextInt(150);
            check(n, graph(n, 1 + r.nextInt(n), r.nextInt(n), 1 + r.nextInt(n), r));
        }
        check(1_000, circle(1_000));
        check(1_000, line(1_000));
        check(1_000, longDetours(1_000));
        if (!searches) {
            // The largest inputs
            int n = 100_000, extra = 100_001;
            expect(n - 1, n, line(n));
            expect(0, n, circle(n));
            expect(n - 1, n, star(n, n));
            check(n, graph(n, 1, 30_000, 5, r));
            if (!walksUp) {
                check(n, graph(n, 3, 20_000, 40, r));
                check(n, graph(n, n, 50_000, n, r));
                expect(0, n, longDetours(n));
                check(n, graph(n, 1, extra, n, r));
                check(n, graph(n, n, extra, n, r));
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
