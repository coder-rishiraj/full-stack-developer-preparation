import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Flight Routes Check page (run by `npm run problems:verify`).
 * After NO any pair without a route is accepted: the pair is checked with a search that is separate from the
 * page. YES and NO come from a table of all pairs (small inputs) or from the way the input was built.
 * Slow rungs: the two that start a search in every city (a method "firstMissing" with two parameters, or a
 * method "canReach") get at most 1,000 cities.
 */
class Tests {
    static int cases = 0;
    static int cityLimit = Integer.MAX_VALUE;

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

    /** reach[a][b], by allowing one more stop in between each time (Warshall). Shares no code with the page. */
    static boolean[][] closure(int n, int[] ends) {
        boolean[][] reach = new boolean[n + 1][n + 1];
        for (int v = 1; v <= n; v++) reach[v][v] = true;
        for (int i = 0; i < ends.length; i += 2) reach[ends[i]][ends[i + 1]] = true;
        for (int k = 1; k <= n; k++) {
            for (int a = 1; a <= n; a++) {
                if (!reach[a][k]) continue;
                for (int b = 1; b <= n; b++) reach[a][b] |= reach[k][b];
            }
        }
        return reach;
    }

    static int[] random(int n, int m, Random r) {
        int[] ends = new int[2 * m];
        for (int i = 0; i < ends.length; i++) ends[i] = 1 + r.nextInt(n);
        return ends;
    }

    /**
     * A graph whose components are known because it is built from them. The numbers 1..n are cut into `blocks`
     * parts. Each part gets a circle through all its members. All other edges stay inside a part or lead from
     * a part to a later one, so no way leads back. names[] hides the parts; block[name] is the answer.
     */
    static int[] planted(int n, int m, int blocks, boolean mix, int[] block, Random r) {
        int[] name = new int[n + 1], part = new int[n + 1], ends = new int[2 * m];
        for (int v = 1; v <= n; v++) name[v] = v;
        for (int v = n; mix && v > 1; v--) {
            int j = 1 + r.nextInt(v), t = name[v];
            name[v] = name[j];
            name[j] = t;
        }
        for (int v = 1; v <= n; v++) part[v] = 1 + (int) ((long) (v - 1) * blocks / n);
        int used = 0;
        for (int v = 1, first = 1; v <= n; v++) {
            block[name[v]] = part[v];
            boolean last = v == n || part[v + 1] != part[v];
            if (!last || v != first) {
                ends[used++] = name[v];
                ends[used++] = name[last ? first : v + 1];
            }
            if (last && v < n && used < ends.length) {          // on to the next part
                ends[used++] = name[v];
                ends[used++] = name[v + 1];
            }
            if (last) first = v + 1;
        }
        while (used < ends.length) {
            int a = 1 + r.nextInt(n), b = 1 + r.nextInt(n);
            boolean swap = part[a] > part[b];
            ends[used++] = name[swap ? b : a];
            ends[used++] = name[swap ? a : b];
        }
        for (int i = m - 1; mix && i > 0; i--) {
            int j = r.nextInt(i + 1);
            for (int k = 0; k < 2; k++) {
                int t = ends[2 * i + k];
                ends[2 * i + k] = ends[2 * j + k];
                ends[2 * j + k] = t;
            }
        }
        return ends;
    }

    /** 1 -> 2 -> ... -> n, or the other way round. */
    static int[] line(int n, boolean down) {
        int[] ends = new int[2 * (n - 1)];
        for (int v = 1; v < n; v++) {
            ends[2 * v - 2] = down ? v + 1 : v;
            ends[2 * v - 1] = down ? v : v + 1;
        }
        return ends;
    }

    static int[] circle(int n) {
        int[] ends = Arrays.copyOf(line(n, false), 2 * n);
        ends[2 * n - 2] = n;
        ends[2 * n - 1] = 1;
        return ends;
    }

    static boolean route(int n, int[] ends, int from, int to) {
        int[] start = new int[n + 2], other = new int[ends.length / 2], list = new int[n];
        for (int i = 0; i < ends.length; i += 2) start[ends[i] + 1]++;
        for (int v = 1; v <= n + 1; v++) start[v] += start[v - 1];
        int[] place = start.clone();
        for (int i = 0; i < ends.length; i += 2) other[place[ends[i]]++] = ends[i + 1];
        boolean[] seen = new boolean[n + 1];
        list[0] = from;
        seen[from] = true;
        for (int i = 0, size = 1; i < size; i++) {
            for (int k = start[list[i]]; k < start[list[i] + 1]; k++) {
                if (!seen[other[k]]) {
                    seen[other[k]] = true;
                    list[size++] = other[k];
                }
            }
        }
        return seen[to];
    }

    static void expect(boolean yes, int n, int... ends) throws Exception {
        valid(n, ends);
        if (n <= 300) {
            boolean all = true;
            for (boolean[] row : Arrays.asList(closure(n, ends)).subList(1, n + 1)) {
                for (int b = 1; b <= n; b++) all &= row[b];
            }
            if (all != yes) throw new IllegalStateException("bad expected value for n = " + n);
        }
        if (n > cityLimit) return;
        StringBuilder text = new StringBuilder().append(n).append(' ').append(ends.length / 2).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String[] got = run(text.toString()).trim().split("\\s+");
        boolean fine;
        if (yes) {
            fine = got.length == 1 && got[0].equals("YES");
        } else {
            fine = got.length == 3 && got[0].equals("NO");
            if (fine) {
                int a = Integer.parseInt(got[1]), b = Integer.parseInt(got[2]);
                fine = a >= 1 && a <= n && b >= 1 && b <= n && !route(n, ends, a, b);
            }
        }
        if (!fine) {
            throw new AssertionError("n = " + n + (n <= 30 ? " " + Arrays.toString(ends) : "") + ": " + String.join(" ", got));
        }
        cases++;
    }

    static void check(int n, int... ends) throws Exception {
        boolean all = true;
        boolean[][] reach = closure(n, ends);
        for (int a = 1; a <= n; a++) for (int b = 1; b <= n; b++) all &= reach[a][b];
        expect(all, n, ends);
    }

    static void refuse(boolean yes, int n, int... ends) throws Exception {
        try {
            expect(yes, n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            boolean everyCity = m.getName().equals("firstMissing") && m.getParameterCount() == 2;
            if (everyCity || m.getName().equals("canReach")) cityLimit = 1_000;
        }
        refuse(true, 0, 1, 1);
        refuse(true, 1);
        refuse(false, 2, 1, 3);
        refuse(true, 2, 1, 2);                              // wrong expected value
        refuse(false, 2, 1, 2, 2, 1);

        // Examples, dry runs, edge cases
        expect(false, 4, 1, 2, 2, 3, 3, 1, 1, 4, 3, 4);
        expect(true, 5, 1, 2, 2, 3, 3, 1, 3, 4, 4, 5, 5, 3);
        expect(true, 1, 1, 1);
        expect(false, 2, 1, 2);
        expect(false, 2, 2, 1);
        expect(false, 2, 1, 1, 2, 2);
        expect(true, 2, 1, 2, 1, 2, 2, 1, 2, 2);
        expect(false, 4, 1, 2, 2, 1, 3, 4, 4, 3);
        expect(false, 4, 2, 1, 2, 3, 3, 4, 4, 2);
        expect(false, 3, 1, 2, 2, 1, 2, 3, 1, 3);
        // The official CSES tests stored with this site
        expect(false, 10, 8, 1, 9, 5, 6, 10, 6, 1, 8, 2, 8, 7, 8, 3, 10, 9, 6, 9, 3, 2, 1, 4, 2, 4, 2, 6, 4, 9, 5, 3, 5, 10, 3, 4, 5, 8, 4, 10, 3, 10);
        expect(false, 10, 2, 10, 10, 6, 8, 5, 3, 8, 3, 5, 3, 6, 8, 9, 7, 10, 6, 9, 4, 3, 8, 6, 10, 4, 4, 5, 2, 9, 7, 9, 9, 1, 5, 6, 9, 7, 7, 2, 2, 8);
        expect(false, 10, 10, 2, 1, 5, 8, 3, 5, 6, 5, 4, 3, 1, 3, 2, 2, 7, 1, 10, 7, 8, 7, 5, 6, 4, 2, 9, 4, 8, 10, 4, 3, 5, 1, 2, 2, 8, 2, 6, 7, 6);
        expect(false, 10, 9, 6, 10, 4, 7, 2, 10, 5, 4, 5, 10, 1, 9, 3, 4, 2, 7, 1, 3, 4, 5, 7, 8, 10, 7, 8, 8, 4, 3, 2, 7, 5, 2, 5, 3, 5, 1, 9, 10, 2);
        expect(true, 10, 5, 9, 10, 2, 3, 5, 7, 4, 7, 1, 6, 3, 1, 6, 8, 2, 6, 10, 6, 2, 10, 3, 8, 4, 4, 2, 2, 7, 5, 8, 4, 9, 10, 9, 3, 9, 9, 2, 7, 10);
        expect(false, 2, 1, 2);
        expect(false, 4, 1, 2, 2, 3, 3, 1, 1, 4, 3, 4);
        expect(true, 1, 1, 1);
        expect(false, 4, 1, 2, 2, 1, 3, 4, 4, 3);
        expect(false, 4, 1, 2, 2, 1, 1, 3, 2, 3, 3, 4, 4, 3);
        expect(false, 4, 1, 2, 1, 3, 2, 3, 2, 1, 3, 1, 3, 2, 4, 2);
        expect(false, 9, 1, 2, 2, 3, 3, 4, 4, 1, 2, 5, 5, 6, 6, 7, 7, 9, 9, 8, 8, 6);

        Random r = new Random(43);
        for (int t = 0; t < 1500; t++) {
            int n = 1 + r.nextInt(8);
            check(n, random(n, 1 + r.nextInt(3 * n), r));
        }
        for (int t = 0; t < 40; t++) {
            int n = 2 + r.nextInt(200), blocks = 1 + r.nextInt(Math.min(n, 3));
            expect(blocks == 1, n, planted(n, 2 * n + r.nextInt(n), blocks, true, new int[n + 1], r));
        }
        expect(true, 1_000, circle(1_000));
        expect(false, 1_000, line(1_000, false));
        // The largest inputs
        int n = 100_000, m = 200_000;
        expect(true, n, circle(n));
        expect(false, n, line(n, false));
        expect(false, n, line(n, true));
        for (int blocks = 1; blocks <= 3; blocks++) {
            expect(blocks == 1, n, planted(n, m, blocks, true, new int[n + 1], r));
            expect(blocks == 1, n, planted(n, m, blocks, false, new int[n + 1], r));
        }
        int[] loops = new int[2 * m];
        Arrays.fill(loops, 1);
        expect(true, 1, loops);
        expect(false, n, loops);
        System.out.println("PASS " + cases + " cases");
    }
}
