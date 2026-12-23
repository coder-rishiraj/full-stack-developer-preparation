import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the New Flight Routes page (run by `npm run problems:verify`).
 * Any valid list is accepted: the flights are added to the input, two searches from city 1 test whether everyone
 * reaches everyone, and the number of flights must be the smallest one. That number comes from a trial of all sets
 * (up to 3 cities), from a table of all pairs (up to 300 cities) and from Tarjan's method, which the page does not
 * use. The three are compared with each other wherever more than one is possible.
 * Slow rungs: the one that tries all sets (method "place") gets at most 5 cities, and the page examples and
 * official tests with up to 10. The one with a fresh search for each start (array "seenBy") gets the large inputs only if few starts are searched far.
 */
class Tests {
    static int cases = 0;
    static boolean allSets = false, freshSearches = false;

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

    /** Refuses input that the statement does not allow. */
    static void valid(int n, int[] ends) {
        int m = ends.length / 2;
        if (n < 1 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (ends.length % 2 != 0 || m < 1 || m > 200_000) throw new IllegalStateException("bad m");
        for (int v : ends) if (v < 1 || v > n) throw new IllegalStateException("bad end: " + v);
    }

    /** Are all cities found from city 1, along the flights (side 0) and against them (side 1)? */
    static boolean strong(int n, int[] ends) {
        for (int side = 0; side < 2; side++) {
            int[] at = new int[n + 2], to = new int[ends.length / 2];
            for (int i = side; i < ends.length; i += 2) at[ends[i]]++;
            for (int v = 1; v <= n + 1; v++) at[v] += at[v - 1];
            for (int i = side; i < ends.length; i += 2) to[--at[ends[i]]] = ends[i ^ 1];
            boolean[] seen = new boolean[n + 1];
            int[] list = new int[n];
            int size = 1;
            list[0] = 1;
            seen[1] = true;
            for (int i = 0; i < size; i++) {
                for (int j = at[list[i]]; j < at[list[i] + 1]; j++) {
                    if (seen[to[j]]) continue;
                    seen[to[j]] = true;
                    list[size++] = to[j];
                }
            }
            if (size < n) return false;
        }
        return true;
    }

    /** The smallest number of new flights: tries all sets of pairs. For up to 3 cities. */
    static int byTrying(int n, int[] ends) {
        int best = n;                                       // a round trip through all cities always works
        for (int set = 0; set < 1 << (n * n); set++) {
            int size = Integer.bitCount(set);
            if (size >= best) continue;
            int[] all = Arrays.copyOf(ends, ends.length + 2 * size);
            for (int p = 0, at = ends.length; p < n * n; p++) {
                if ((set >> p & 1) == 0) continue;
                all[at++] = p / n + 1;
                all[at++] = p % n + 1;
            }
            if (strong(n, all)) best = size;
        }
        return best;
    }

    /** The larger number of starts or ends, from a table of all pairs. */
    static int byTable(int n, int[] ends) {
        boolean[][] reach = new boolean[n + 1][n + 1];
        for (int v = 1; v <= n; v++) reach[v][v] = true;
        for (int i = 0; i < ends.length; i += 2) reach[ends[i]][ends[i + 1]] = true;
        for (int k = 1; k <= n; k++) {
            for (int a = 1; a <= n; a++) {
                if (!reach[a][k]) continue;
                for (int b = 1; b <= n; b++) reach[a][b] |= reach[k][b];
            }
        }
        int starts = 0, stops = 0, groups = 0;
        for (int v = 1; v <= n; v++) {
            boolean smallest = true, start = true, stop = true;
            for (int w = 1; w <= n; w++) {
                if (reach[v][w] && reach[w][v]) smallest &= v <= w;
                else {
                    start &= !reach[w][v];
                    stop &= !reach[v][w];
                }
            }
            if (!smallest) continue;
            groups++;
            if (start) starts++;
            if (stop) stops++;
        }
        return groups == 1 ? 0 : Math.max(starts, stops);
    }

    /** The same number with one walk and entry numbers (Tarjan). For all sizes. */
    static int byWalk(int n, int[] ends) {
        int m = ends.length / 2;
        int[] at = new int[n + 2], to = new int[m];
        for (int i = 0; i < 2 * m; i += 2) at[ends[i]]++;
        for (int v = 1; v <= n + 1; v++) at[v] += at[v - 1];
        for (int i = 0; i < 2 * m; i += 2) to[--at[ends[i]]] = ends[i + 1];
        int[] use = at.clone(), enter = new int[n + 1], low = new int[n + 1], of = new int[n + 1];
        int[] path = new int[n], open = new int[n];
        int clock = 0, groups = 0, opened = 0;
        for (int s = 1; s <= n; s++) {
            if (enter[s] != 0) continue;
            int size = 0;
            path[size++] = open[opened++] = s;
            enter[s] = low[s] = ++clock;
            while (size > 0) {
                int v = path[size - 1];
                if (use[v] < at[v + 1]) {
                    int w = to[use[v]++];
                    if (enter[w] == 0) {
                        path[size++] = open[opened++] = w;
                        enter[w] = low[w] = ++clock;
                    } else if (of[w] == 0) low[v] = Math.min(low[v], enter[w]);
                    continue;
                }
                size--;
                if (size > 0) low[path[size - 1]] = Math.min(low[path[size - 1]], low[v]);
                if (low[v] < enter[v]) continue;
                groups++;
                while (of[v] == 0) of[open[--opened]] = groups;
            }
        }
        boolean[] in = new boolean[groups + 1], out = new boolean[groups + 1];
        for (int i = 0; i < 2 * m; i += 2) {
            if (of[ends[i]] != of[ends[i + 1]]) out[of[ends[i]]] = in[of[ends[i + 1]]] = true;
        }
        int starts = 0, stops = 0;
        for (int g = 1; g <= groups; g++) {
            if (!in[g]) starts++;
            if (!out[g]) stops++;
        }
        return groups == 1 ? 0 : Math.max(starts, stops);
    }

    static int fewest(int n, int[] ends) {
        valid(n, ends);
        int k = byWalk(n, ends);
        if (n <= 300 && byTable(n, ends) != k) throw new IllegalStateException("table and walk differ");
        if (n <= 3 && byTrying(n, ends) != k) throw new IllegalStateException("trying and walk differ");
        return k;
    }

    /** null if the printed list is right, otherwise what is wrong. */
    static String wrong(int n, int[] ends, int k, String output) {
        String[] got = output.trim().split("\\s+");
        if (!got[0].equals("" + k)) return "k is " + got[0] + ", not " + k;
        if (got.length != 1 + 2 * k) return "not " + k + " lines";
        int[] all = Arrays.copyOf(ends, ends.length + 2 * k);
        for (int i = 1; i < got.length; i++) {
            int v = Integer.parseInt(got[i]);
            if (v < 1 || v > n) return "no such city: " + v;
            all[ends.length + i - 1] = v;
        }
        return strong(n, all) ? null : "some city is still not reached";
    }

    static void check(int n, int... ends) throws Exception {
        int k = fewest(n, ends);
        StringBuilder text = new StringBuilder().append(n).append(' ').append(ends.length / 2).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String got = run(text.toString()), problem = wrong(n, ends, k, got);
        if (problem != null) {
            throw new AssertionError(problem + ", n = " + n + (n <= 30 ? " " + Arrays.toString(ends) + ": " + got : ""));
        }
        cases++;
    }

    static void expect(int k, int n, int... ends) throws Exception {
        if (fewest(n, ends) != k) throw new IllegalStateException("bad expected value " + k);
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

    static void mustBeWrong(String output, int k, int n, int... ends) {
        if (wrong(n, ends, k, output) == null) throw new AssertionError("a wrong output was accepted: " + output);
    }

    /** m random flights. With upwards, they lead to larger numbers only, so there are many groups. */
    static int[] random(int n, int m, boolean upwards, Random r) {
        int[] ends = new int[2 * m];
        for (int i = 0; i < m; i++) {
            int a = 1 + r.nextInt(n), b = 1 + r.nextInt(n);
            ends[2 * i] = upwards ? Math.min(a, b) : a;
            ends[2 * i + 1] = upwards ? Math.max(a, b) : b;
        }
        return ends;
    }

    /** Gives the cities random new numbers and mixes the flights. */
    static int[] mix(int n, int[] ends, Random r) {
        int[] name = new int[n + 1], result = new int[ends.length];
        for (int v = 1; v <= n; v++) {
            int j = 1 + r.nextInt(v);
            name[v] = name[j];
            name[j] = v;
        }
        int m = ends.length / 2;
        for (int i = 0; i < m; i++) {
            int j = r.nextInt(i + 1);
            result[2 * i] = result[2 * j];
            result[2 * i + 1] = result[2 * j + 1];
            result[2 * j] = name[ends[2 * i]];
            result[2 * j + 1] = name[ends[2 * i + 1]];
        }
        return result;
    }

    static int[] line(int n) {
        int[] ends = new int[2 * (n - 1)];
        for (int v = 1; v < n; v++) {
            ends[2 * v - 2] = v;
            ends[2 * v - 1] = v + 1;
        }
        return ends;
    }

    static int[] turned(int[] ends) {
        int[] back = ends.clone();
        for (int i = 0; i < back.length; i++) back[i] = ends[i ^ 1];
        return back;
    }

    /** Half of the cities lead into the first city of a line that is made of the other half. */
    static int[] broom(int n) {
        int[] ends = line(n);
        for (int v = 1; v < n / 2; v++) ends[2 * v - 1] = n / 2;
        return ends;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("place")) allSets = true;
        for (java.lang.reflect.Field f : Main.class.getDeclaredFields()) if (f.getName().equals("seenBy")) freshSearches = true;
        refuse(1, 0, 1, 1);
        refuse(0, 1);
        refuse(1, 2, 1, 3);
        refuse(1, 2, 1, 2, 2, 1);                           // wrong expected value
        mustBeWrong("1\n1 2\n", 1, 2, 1, 2);
        mustBeWrong("2\n2 1\n2 1\n", 1, 2, 1, 2);
        mustBeWrong("2\n2 1\n4 3\n", 2, 4, 1, 2, 3, 4);
        mustBeWrong("1\n2 3\n", 1, 2, 1, 2);

        // Examples, dry runs, edge cases
        expect(1, 4, 1, 2, 2, 3, 3, 1, 1, 4, 3, 4);
        expect(4, 8, 7, 8, 8, 7, 8, 3, 3, 5, 3, 4, 1, 4, 2, 4);
        expect(0, 1, 1, 1);
        expect(0, 3, 1, 2, 2, 3, 3, 1);
        expect(1, 2, 1, 2);
        expect(1, 2, 2, 1);
        expect(2, 2, 1, 1, 2, 2);
        expect(3, 3, 1, 1);
        expect(2, 4, 1, 2, 3, 4);
        expect(3, 4, 1, 4, 2, 4, 3, 4);
        expect(3, 4, 1, 2, 1, 3, 1, 4);
        expect(2, 4, 1, 3, 1, 4, 2, 3);
        expect(1, 3, 1, 2, 1, 2, 2, 2, 2, 3);
        // The official CSES tests stored with this site
        expect(2, 4, 4, 1, 4, 2, 3, 2);
        expect(0, 2, 1, 2, 2, 1);
        expect(2, 4, 2, 3, 1, 3, 2, 4);
        expect(2, 4, 1, 3, 2, 3, 1, 4);
        expect(1, 10, 2, 1, 1, 10, 5, 4, 8, 7, 5, 6, 7, 6, 9, 4, 7, 8, 4, 6, 9, 7, 3, 4, 9, 3, 9, 6, 3, 2, 6, 4, 10, 9, 6, 7, 4, 9, 10, 4, 9, 8);
        expect(1, 10, 4, 3, 10, 3, 10, 7, 8, 9, 2, 9, 4, 5, 6, 7, 7, 4, 2, 3, 8, 7, 5, 6, 10, 9, 9, 10, 9, 4, 9, 1, 8, 10, 1, 2, 8, 4, 7, 1, 2, 6);
        expect(1, 10, 1, 10, 5, 9, 6, 7, 6, 1, 1, 6, 3, 4, 2, 3, 9, 4, 8, 6, 6, 5, 5, 1, 2, 1, 7, 6, 9, 8, 5, 3, 1, 2, 9, 6, 9, 10, 8, 7, 4, 5);
        expect(4, 10, 6, 7, 6, 2, 9, 1, 2, 10, 8, 3, 5, 2, 6, 2, 4, 10, 5, 1, 8, 5);
        expect(4, 10, 4, 7, 8, 6, 4, 6, 7, 3, 10, 2, 3, 8, 1, 10, 4, 7, 1, 7, 3, 7);
        expect(4, 10, 6, 2, 9, 1, 2, 10, 8, 3, 5, 2, 6, 2, 6, 7, 4, 10, 5, 1, 8, 5);
        Random r = new Random(1685);
        for (int t = 0; t < 1500; t++) {
            int n = 1 + r.nextInt(allSets && t % 10 > 0 ? 4 : allSets ? 5 : 9);
            check(n, random(n, 1 + r.nextInt(2 * n), r.nextBoolean(), r));
        }
        if (!allSets) {
            for (int t = 0; t < 300; t++) {
                int n = 2 + r.nextInt(120);
                check(n, random(n, 1 + r.nextInt(2 * n), t % 3 > 0, r));
            }
            check(2_000, broom(2_000));
            // The largest inputs
            int n = 100_000, m = 200_000;
            int[] circle = Arrays.copyOf(line(n), 2 * n);
            circle[2 * n - 2] = n;
            circle[2 * n - 1] = 1;
            expect(1, n, line(n));
            expect(1, n, turned(line(n)));
            expect(1, n, mix(n, line(n), r));
            expect(0, n, circle);
            int[] loops = new int[2 * m];
            Arrays.fill(loops, 1);
            expect(n, n, loops);
            check(n, random(n, m, false, r));
            int[] star = line(n);
            for (int v = 1; v < n; v++) star[2 * v - 2] = n;
            for (int v = 1; v < n; v++) star[2 * v - 1] = v;
            expect(n - 1, n, star);
            expect(n - 1, n, turned(star));
            if (!freshSearches) {
                expect(n / 2 - 1, n, broom(n));
                expect(n / 2 - 1, n, turned(broom(n)));
                check(n, mix(n, broom(n), r));
                check(n, random(n, m, true, r));
                check(n, random(n, n / 2, true, r));
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
