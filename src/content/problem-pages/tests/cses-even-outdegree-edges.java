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
 * Tests for every "public class Main" on the Even Outdegree Edges page (run by `npm run problems:verify`).
 * Any valid choice of directions is accepted, in any order of the lines: each edge must be used once, and each
 * outdegree must be even. IMPOSSIBLE is accepted only if there is no solution. That is found out by counting the
 * edges of each connected part, and for small graphs also by trying all directions.
 * Slow rungs: the one that tries all directions (method "allEven") gets at most 11 edges. The one that repairs
 * pairs (method "repair") gets at most 3,000 nodes, because its worst case is quadratic.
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

    /** Does every connected part have an even number of edges? */
    static boolean solvable(int n, int[] ends) {
        int[] group = new int[n + 1], count = new int[n + 1];
        for (int v = 1; v <= n; v++) group[v] = v;
        for (int i = 0; i < ends.length; i += 2) group[find(group, ends[i])] = find(group, ends[i + 1]);
        for (int i = 0; i < ends.length; i += 2) count[find(group, ends[i])]++;
        return Arrays.stream(count).allMatch(c -> c % 2 == 0);
    }

    static boolean even(int n, int[] arrows) {
        int[] out = new int[n + 1];
        for (int i = 0; i < arrows.length; i += 2) out[arrows[i]]++;
        return Arrays.stream(out).allMatch(d -> d % 2 == 0);
    }

    /** Tries all directions. */
    static boolean anyDirections(int n, int[] ends) {
        for (int flips = 0; flips < 1 << ends.length / 2; flips++) {
            int[] arrows = ends.clone();
            for (int i = 0; i < ends.length / 2; i++) {
                if ((flips >> i & 1) == 1) arrows[2 * i] = ends[2 * i + 1];
            }
            if (even(n, arrows)) return true;
        }
        return false;
    }

    static void check(boolean possible, int n, int[] ends) throws Exception {
        Set<Long> edges = valid(n, ends);
        int m = ends.length / 2;
        if (solvable(n, ends) != possible) throw new IllegalStateException("bad expected value");
        if (m <= 10 && n <= 12 && anyDirections(n, ends) != possible) throw new IllegalStateException("references differ");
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
            if (!even(n, arrows)) throw new AssertionError("an odd outdegree: " + shown);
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

    /** m random edges between the nodes 1 to n, after the given ones. */
    static int[] random(int n, int m, Random r, int... first) {
        Set<Long> edges = new HashSet<>();
        int[] all = Arrays.copyOf(first, 2 * m);
        for (int i = 0; i < first.length; i += 2) edges.add(key(first[i], first[i + 1]));
        for (int used = first.length; used < 2 * m; ) {
            int a = 1 + r.nextInt(n), b = 1 + r.nextInt(n);
            if (a == b || !edges.add(key(a, b))) continue;
            all[used++] = a;
            all[used++] = b;
        }
        return all;
    }

    /** A tree: node v is connected to a node at most `reach` before it. With mix, the names are shuffled. */
    static int[] tree(int n, int reach, boolean mix, Random r) {
        int[] name = new int[n + 1], ends = new int[2 * (n - 1)];
        for (int v = 1; v <= n; v++) name[v] = v;
        for (int v = n; mix && v > 1; v--) {
            int j = 1 + r.nextInt(v), t = name[v];
            name[v] = name[j];
            name[j] = t;
        }
        for (int v = 2; v <= n; v++) {
            int side = r.nextInt(2);
            ends[2 * v - 4 + side] = name[v];
            ends[2 * v - 3 - side] = name[v - 1 - r.nextInt(Math.min(reach, v - 1))];
        }
        return ends;
    }

    /** A centre, k nodes around it, and one more node behind each. Only the outer nodes are odd at first. */
    static int[] longArms(int k) {
        int[] ends = new int[4 * k];
        for (int i = 0; i < k; i++) {
            ends[4 * i] = 1;
            ends[4 * i + 1] = 2 + i;
            ends[4 * i + 2] = 2 + k + i;
            ends[4 * i + 3] = 2 + i;
        }
        return ends;
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("repair")) nodeLimit = 3_000;
            if (method.getName().equals("allEven")) {
                nodeLimit = 3_000;
                edgeLimit = 11;
            }
        }
        refuse(true, 1);
        refuse(false, 2, 1, 1);
        refuse(true, 2, 1, 2, 2, 1);
        refuse(true, 3, 1, 2, 2, 4);
        refuse(true, 2, 1, 2);                              // wrong expected value

        // Examples, dry runs, edge cases
        expect(true, 4, 1, 2, 2, 3, 3, 4, 1, 4);
        expect(true, 6, 1, 2, 2, 3, 3, 4, 4, 5, 2, 5, 5, 6);
        expect(false, 5, 1, 2, 2, 3, 1, 3, 4, 5);
        expect(false, 2, 1, 2);
        expect(true, 3, 1, 2, 2, 3);
        expect(false, 4, 1, 2, 2, 3, 3, 4);
        expect(true, 6, 1, 2, 2, 3, 4, 5, 5, 6);
        expect(true, 4, 2, 3, 3, 4);
        expect(false, 3_000, 1_500, 2_999);
        expect(true, 5, 1, 2, 1, 3, 1, 4, 1, 5, 2, 3, 2, 4, 2, 5, 3, 4, 3, 5, 4, 5);

        Random r = new Random(46);
        int yes = 0;
        for (int t = 0; t < 2000; t++) {
            int n = 2 + r.nextInt(7), most = n * (n - 1) / 2;
            int[] ends = random(n, 1 + r.nextInt(Math.min(most, 11)), r);
            if (solvable(n, ends)) yes++;
            check(solvable(n, ends), n, ends);
        }
        if (yes < 500 || yes > 1500) throw new AssertionError("the random cases are one-sided: " + yes);
        for (int t = 0; t < 300; t++) {
            int n = 3 + r.nextInt(80), m = n + r.nextInt(n);
            if (m > n * (n - 1) / 2) continue;
            int[] ends = random(n, m, r);
            check(solvable(n, ends), n, ends);
            check(m % 2 == 0, n, random(n, m, r, tree(n, 1 + r.nextInt(n), true, r)));
        }
        check(true, 1_001, longArms(500));
        check(true, 2_999, tree(2_999, 1, true, r));
        // The largest inputs
        int n = 100_000, m = 200_000;
        check(true, n - 1, tree(n - 1, 1, false, r));       // a line
        check(false, n, tree(n, 1, false, r));
        check(true, n - 1, tree(n - 1, 1, true, r));
        check(true, n - 1, tree(n - 1, n, true, r));
        check(true, n - 1, longArms(n / 2 - 1));
        check(true, n, random(n, m, r, tree(n, 1, true, r)));
        check(true, n, random(n, m, r, tree(n, 5, true, r)));
        check(false, n, random(n, m - 1, r, tree(n, n, true, r)));
        int[] loose = random(n, m, r);
        check(solvable(n, loose), n, loose);
        check(true, n, random(700, m, r, tree(700, 9, true, r)));   // very dense, and many nodes without edges
        System.out.println("PASS " + cases + " cases");
    }
}
