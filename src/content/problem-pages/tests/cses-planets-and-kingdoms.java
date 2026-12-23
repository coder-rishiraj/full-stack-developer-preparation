import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Planets and Kingdoms page (run by `npm run problems:verify`).
 * Any numbering of the kingdoms is accepted: the labels must be 1 to k, and two planets must have the same label
 * exactly when they are in the same kingdom. The kingdoms come from a table of all pairs (small inputs), or
 * from the way the input was built (large inputs).
 * Slow rungs: the one with a table of all pairs (method "reachableFrom") and the one with two searches for each
 * kingdom (method "search") get at most 1,000 planets.
 */
class Tests {
    static int cases = 0;
    static int planetLimit = Integer.MAX_VALUE;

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

    /** home[p] = any number that is the same for all planets of a kingdom and different for other kingdoms. */
    static int[] homes(int n, int[] ends) {
        valid(n, ends);
        boolean[][] reach = closure(n, ends);
        int[] home = new int[n + 1];
        for (int p = 1; p <= n; p++) {
            for (int q = 1; q <= p && home[p] == 0; q++) if (reach[p][q] && reach[q][p]) home[p] = q;
        }
        return home;
    }

    static void check(int n, int[] ends, int[] home) throws Exception {
        valid(n, ends);
        if (n <= 300) {
            int[] sure = homes(n, ends);
            for (int p = 1; p <= n; p++) {
                for (int q = 1; q <= n; q++) {
                    if ((sure[p] == sure[q]) != (home[p] == home[q])) throw new IllegalStateException("bad kingdoms");
                }
            }
        }
        if (n > planetLimit) return;
        StringBuilder text = new StringBuilder().append(n).append(' ').append(ends.length / 2).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String[] got = run(text.toString()).trim().split("\\s+");
        int[] labelOf = new int[n + 1], homeOf = new int[n + 1];
        int kingdoms = 0;
        boolean fine = got.length == n + 1;
        for (int p = 1; p <= n && fine; p++) {
            int x = Integer.parseInt(got[p]);
            fine = x >= 1 && x <= n;
            if (!fine) break;
            if (labelOf[home[p]] == 0 && homeOf[x] == 0) {
                labelOf[home[p]] = x;
                homeOf[x] = home[p];
                kingdoms++;
            }
            fine = labelOf[home[p]] == x && homeOf[x] == home[p];
        }
        fine = fine && got[0].equals("" + kingdoms);
        for (int x = 1; x <= kingdoms && fine; x++) fine = homeOf[x] != 0;
        if (!fine) {
            throw new AssertionError("n = " + n + (n <= 30 ? " " + Arrays.toString(ends) + ": " + String.join(" ", got) : ""));
        }
        cases++;
    }

    static void expect(int kingdoms, int n, int... ends) throws Exception {
        int[] home = homes(n, ends);
        int count = 0;
        for (int p = 1; p <= n; p++) if (home[p] == p) count++;
        if (count != kingdoms) throw new IllegalStateException("bad expected value " + kingdoms);
        check(n, ends, home);
    }

    static void refuse(int kingdoms, int n, int... ends) throws Exception {
        try {
            expect(kingdoms, n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    static int[] numbered(int n) {
        int[] home = new int[n + 1];
        for (int p = 1; p <= n; p++) home[p] = p;
        return home;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("reachableFrom") || m.getName().equals("search")) planetLimit = 1_000;
        }
        refuse(1, 0, 1, 1);
        refuse(1, 1);
        refuse(2, 2, 1, 3);
        refuse(1, 2, 1, 2);                                 // wrong expected value

        // Examples, dry runs, edge cases
        expect(2, 5, 1, 2, 2, 3, 3, 1, 3, 4, 4, 5, 5, 4);
        expect(4, 6, 4, 1, 1, 2, 2, 1, 2, 3, 3, 5, 5, 3, 5, 6);
        expect(1, 1, 1, 1);
        expect(3, 3, 1, 2, 2, 3);
        expect(3, 3, 3, 2, 2, 1);
        expect(1, 3, 1, 2, 2, 3, 3, 1);
        expect(3, 3, 1, 2, 1, 2, 2, 2);
        expect(2, 4, 1, 2, 2, 1, 3, 4, 4, 3);
        expect(2, 3, 1, 3, 1, 2, 2, 1);
        expect(1, 4, 1, 2, 2, 3, 3, 1, 3, 4, 4, 2);
        expect(3, 3, 1, 2, 1, 3, 3, 2);
        // The official CSES tests stored with this site
        expect(4, 10, 4, 5, 10, 7, 6, 1, 6, 5, 5, 1, 7, 8, 7, 6, 8, 4, 10, 8, 8, 1, 6, 8, 4, 10, 3, 2, 10, 5, 9, 3, 8, 9, 7, 10, 3, 9, 9, 10, 10, 9);
        expect(2, 10, 5, 6, 1, 2, 7, 9, 7, 3, 7, 8, 3, 5, 6, 3, 10, 2, 3, 1, 2, 8, 5, 1, 8, 9, 10, 7, 8, 10, 10, 9, 8, 1, 6, 8, 6, 4, 9, 8, 9, 10);
        expect(3, 10, 1, 6, 10, 1, 1, 10, 9, 10, 1, 4, 4, 7, 5, 8, 5, 9, 10, 9, 6, 10, 4, 9, 9, 5, 4, 10, 7, 8, 5, 4, 6, 8, 8, 10, 3, 9, 3, 1, 3, 7);
        expect(7, 10, 4, 7, 10, 6, 10, 5, 10, 7, 9, 10, 9, 6, 5, 9, 3, 8, 10, 9, 5, 10, 3, 7, 10, 8, 9, 8, 5, 7, 2, 7, 8, 6, 1, 2, 1, 7, 1, 3, 7, 9);
        expect(3, 10, 8, 1, 7, 6, 6, 4, 3, 1, 3, 7, 1, 2, 9, 10, 2, 4, 10, 5, 9, 1, 8, 5, 2, 8, 5, 3, 8, 7, 6, 8, 4, 1, 9, 8, 7, 5, 8, 6, 4, 7);

        Random r = new Random(43);
        for (int t = 0; t < 1500; t++) {
            int n = 1 + r.nextInt(9);
            int[] ends = random(n, 1 + r.nextInt(2 * n), r);
            check(n, ends, homes(n, ends));
        }
        for (int t = 0; t < 40; t++) {
            int n = 1 + r.nextInt(250);
            int[] home = new int[n + 1], ends = planted(n, 2 * n + r.nextInt(n), 1 + r.nextInt(n), true, home, r);
            check(n, ends, home);
        }
        check(1_000, line(1_000, true), numbered(1_000));
        // The largest inputs
        int n = 100_000, m = 200_000;
        check(n, line(n, false), numbered(n));
        check(n, line(n, true), numbered(n));
        for (int blocks : new int[] {1, 2, 300, 40_000, n}) {
            for (int mix = 0; mix < 2; mix++) {
                int[] home = new int[n + 1], ends = planted(n, m, blocks, mix == 1, home, r);
                check(n, ends, home);
            }
        }
        int[] loops = new int[2 * m];
        Arrays.fill(loops, 1);
        check(n, loops, numbered(n));
        System.out.println("PASS " + cases + " cases");
    }
}
