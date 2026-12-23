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
 * Tests for every "public class Main" on the Necessary Cities page (run by `npm run problems:verify`).
 * The cities may be printed in any order. For up to 300 cities, the expected ones come from closing each city and
 * joining the ends of all other roads (union-find). Large inputs are built from circles and single roads that are
 * glued together at cities, so the necessary cities are known: those that belong to more than one piece.
 * Slow rungs: the one that searches once per city (method "splitsWithout") gets at most 1,000 cities. The one that scans
 * the part below every city (method "highest") gets the large inputs only if the tree is not deep.
 */
class Tests {
    static int cases = 0;
    static boolean searches = false, scansBranches = false;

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

    static Set<Integer> byClosing(int n, int[] ends) {
        Set<Integer> list = new HashSet<>();
        for (int c = 1; c <= n; c++) if (found(n, ends, -1, c, c == 1 ? 2 : 1) < n - 1) list.add(c);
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

    /**
     * Pieces glued together: a piece is a circle of 3 to `longest` new cities or a single road, and it hangs on a random
     * one of the last `reach` cities. known receives the cities that are in more than one piece.
     */
    static int[] glued(int n, int longest, int reach, Set<Integer> known, Random r) {
        int[] name = new int[n + 1], ends = new int[4 * n], pieces = new int[n + 1];
        for (int v = 1; v <= n; v++) {
            int j = 1 + r.nextInt(v);
            name[v] = name[j];
            name[j] = v;
        }
        int size = 0;
        for (int v = 1; v < n; ) {
            int from = v - r.nextInt(Math.min(reach, v)), fresh = Math.min(n - v, 1 + r.nextInt(longest));
            pieces[from]++;
            for (int i = 1, last = from; i <= fresh; last = v + i++) {
                ends[size++] = name[last];
                ends[size++] = name[v + i];
                pieces[v + i]++;
            }
            v += fresh;
            if (fresh > 1) {
                ends[size++] = name[v];
                ends[size++] = name[from];
            }
        }
        for (int v = 1; v <= n; v++) if (pieces[v] > 1) known.add(name[v]);
        return Arrays.copyOf(ends, size);
    }

    static boolean right(Set<Integer> want, String output) {
        String[] got = output.trim().split("\\s+");
        if (!got[0].equals("" + want.size()) || got.length != 1 + want.size()) return false;
        Set<Integer> list = new HashSet<>();
        for (int i = 1; i < got.length; i++) list.add(Integer.parseInt(got[i]));
        return list.equals(want);
    }

    static void check(Set<Integer> want, int n, int... ends) throws Exception {
        valid(n, ends);
        if (n <= 300 && !want.equals(byClosing(n, ends))) throw new IllegalStateException("bad expected cities " + want);
        String got = run(text(n, ends));
        if (!right(want, got)) {
            throw new AssertionError("n = " + n + (n <= 30 ? " " + Arrays.toString(ends) + ": " + got + " not " + want : ""));
        }
        cases++;
    }

    static void refuse(Set<Integer> want, int n, int... ends) throws Exception {
        try {
            check(want, n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    static Set<Integer> inner(int n) {
        Set<Integer> list = new HashSet<>();
        for (int v = 2; v < n; v++) list.add(v);
        return list;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("splitsWithout")) searches = true;
            if (m.getName().equals("highest")) scansBranches = true;
        }
        refuse(Set.of(), 1, 1, 1);
        refuse(Set.of(), 2);
        refuse(Set.of(), 2, 1, 2, 2, 1);
        refuse(Set.of(), 3, 1, 2);
        refuse(Set.of(1), 2, 1, 2);                         // wrong expected value
        if (right(Set.of(2), "1\n3\n") || right(Set.of(2), "2\n2 2\n")) throw new AssertionError("a wrong output was accepted");

        // Examples, dry runs, edge cases
        check(Set.of(4, 5), 5, 1, 2, 1, 4, 2, 4, 3, 5, 4, 5);
        check(Set.of(1, 3, 6), 8, 2, 1, 1, 3, 3, 4, 4, 5, 5, 6, 6, 3, 6, 7, 7, 8, 8, 6);
        check(Set.of(), 2, 1, 2);
        check(Set.of(), 3, 1, 2, 2, 3, 3, 1);
        check(Set.of(2, 3), 4, 1, 2, 2, 3, 3, 4);
        check(Set.of(1), 4, 1, 2, 1, 3, 1, 4);
        check(Set.of(4), 4, 4, 1, 4, 2, 4, 3);
        check(Set.of(3), 5, 1, 2, 2, 3, 3, 1, 3, 4, 4, 5, 5, 3);
        check(Set.of(1), 5, 1, 2, 2, 3, 3, 1, 1, 4, 4, 5, 5, 1);
        check(Set.of(), 4, 1, 2, 1, 3, 1, 4, 2, 3, 2, 4, 3, 4);
        // The official CSES tests stored with this site
        check(Set.of(4, 8, 2, 10, 5, 3, 9, 1), 10, 4, 6, 4, 8, 2, 8, 2, 10, 10, 1, 9, 1, 9, 3, 5, 3, 7, 5);
        check(Set.of(8, 1), 10, 2, 1, 1, 8, 8, 6, 6, 3, 5, 3, 9, 5, 9, 10, 4, 10, 4, 7, 9, 4, 4, 6, 10, 7, 3, 7, 7, 9, 3, 9, 3, 4, 10, 6, 4, 5, 9, 8, 4, 8);
        check(Set.of(4, 2, 12, 10, 7, 1), 13, 1, 2, 1, 7, 2, 3, 2, 4, 4, 5, 4, 6, 5, 6, 7, 8, 7, 9, 8, 10, 9, 10, 9, 11, 10, 11, 10, 12, 12, 13);
        check(Set.of(4), 5, 1, 2, 1, 4, 2, 4, 3, 5, 4, 5, 3, 4);
        check(Set.of(20, 11, 2, 27, 22, 26, 21, 6, 3, 1), 30, 1, 2, 1, 3, 2, 4, 2, 5, 3, 6, 4, 7, 4, 11, 5, 7, 6, 8, 6, 9, 6, 10, 7, 11, 8, 12, 8, 13,
            8, 18, 10, 14, 10, 22, 11, 15, 11, 16, 12, 17, 13, 17, 14, 18, 14, 19, 15, 20, 16, 20, 17, 21, 18, 21, 19, 22, 20, 23, 20, 24, 21, 25, 21, 26,
            22, 27, 23, 28, 24, 28, 25, 26, 26, 29, 27, 30);

        Random r = new Random(2077);
        for (int t = 0; t < 1500; t++) {
            int n = 2 + r.nextInt(8);
            int[] ends = graph(n, 1 + r.nextInt(n), r.nextInt(n), 1 + r.nextInt(n), r);
            check(byClosing(n, ends), n, ends);
        }
        for (int t = 0; t < 60; t++) {
            int n = 2 + r.nextInt(150);
            int[] ends = graph(n, 1 + r.nextInt(n), r.nextInt(n), 1 + r.nextInt(n), r);
            check(byClosing(n, ends), n, ends);
            Set<Integer> known = new HashSet<>();
            ends = glued(n, 1 + r.nextInt(6), 1 + r.nextInt(n), known, r);
            check(known, n, ends);
        }
        check(Set.of(), 1_000, circle(1_000));
        check(inner(1_000), 1_000, line(1_000));
        if (!searches) {
            // The largest inputs
            int n = 100_000;
            check(Set.of(1), n, star(n, 1));
            check(Set.of(n), n, star(n, n));
            for (int longest : new int[] {1, 4, 30}) {
                Set<Integer> known = new HashSet<>();
                int[] ends = glued(n, longest, n, known, r);
                check(known, n, ends);
            }
            if (!scansBranches) {
                check(inner(n), n, line(n));
                check(Set.of(), n, circle(n));
                int[] full = Arrays.copyOf(circle(n), 2 * (2 * n - 3));     // city 1 to all others, and a line
                for (int v = 3, i = 2 * n; v < n; v++) {
                    full[i++] = 1;
                    full[i++] = v;
                }
                check(Set.of(), n, full);
                for (int longest : new int[] {2, 5, 50_000}) {
                    Set<Integer> known = new HashSet<>();
                    int[] ends = glued(n, longest, 3, known, r);
                    check(known, n, ends);
                }
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
