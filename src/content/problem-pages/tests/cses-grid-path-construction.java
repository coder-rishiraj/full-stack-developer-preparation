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
 * Tests for every "public class Main" on the Grid Path Construction page (run by `npm run problems:verify`).
 * Many paths are right, so the test walks each path and checks that it visits every square once and ends at b.
 * Whether a path exists is taken from a rule, which is compared with a complete search on all grids with at most 30
 * squares (all pairs of ends).
 * Slow rungs, found by the name of a method: the plain search (no method "possible") gets all grids with at most 16
 * squares, "hopeless" all grids with at most 30 squares and a few larger ones.
 */
class Tests {
    static int cases = 0;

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

    interface Action {
        void run() throws Exception;
    }

    static void mustReject(Action guarded) throws Exception {
        try {
            guarded.run();
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted an invalid test case");
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    static boolean rule(int n, int m, int y1, int x1, int y2, int x2) {
        if (n > m) return rule(m, n, x1, y1, x2, y2);
        boolean even1 = (y1 + x1) % 2 == 0, even2 = (y2 + x2) % 2 == 0;
        if (n * m % 2 == 1 && !(even1 && even2)) return false;
        if (n * m % 2 == 0 && even1 == even2) return false;
        if (n == 1) return x1 == 1 && x2 == m || x2 == 1 && x1 == m;
        if (n == 2 && x1 == x2) return x1 == 1 || x1 == m;
        if (n == 3 && m % 2 == 0) {
            if (even1) return rule(n, m, y2, x2, y1, x1);
            for (int c = 1; c < m; c += 2) if (x1 <= c && c < x2) return false;     // an odd cut between the ends
        }
        return true;
    }

    /** Marks every end of a path from (y, x) through all free squares. */
    static void ends(int n, int m, int y, int x, int free, boolean[] found) {
        if (y < 0 || x < 0 || y == n || x == m || (free >> y * m + x & 1) == 0) return;
        free ^= 1 << y * m + x;
        if (free == 0) {
            found[y * m + x] = true;
            return;
        }
        // stop if the free squares are not connected
        int part = free & -free, last = 0;
        while (part != last) {
            last = part;
            for (int k = 0; k < n * m; k++) {
                if ((part >> k & 1) == 0) continue;
                if (k % m > 0) part |= 1 << k - 1 & free;
                if (k % m < m - 1) part |= 1 << k + 1 & free;
                if (k >= m) part |= 1 << k - m & free;
                if (k < n * m - m) part |= 1 << k + m & free;
            }
        }
        if (part != free) return;
        ends(n, m, y - 1, x, free, found);
        ends(n, m, y + 1, x, free, found);
        ends(n, m, y, x - 1, free, found);
        ends(n, m, y, x + 1, free, found);
    }

    static void compareRule(int n, int m) {
        for (int a = 0; a < n * m; a++) {
            boolean[] found = new boolean[n * m];
            ends(n, m, a / m, a % m, (1 << n * m) - 1, found);
            for (int b = 0; b < n * m; b++) {
                if (a != b && found[b] != rule(n, m, a / m + 1, a % m + 1, b / m + 1, b % m + 1)) {
                    throw new AssertionError("the rule is wrong: " + n + " x " + m + ", " + a + " to " + b);
                }
            }
        }
    }

    static void check(List<int[]> tests) throws Exception {
        if (tests.isEmpty() || tests.size() > 100) throw new IllegalStateException("bad t");
        StringBuilder in = new StringBuilder().append(tests.size()).append('\n');
        for (int[] q : tests) {
            int n = q[0], m = q[1];
            if (n < 1 || m < 1 || n > 50 || m > 50) throw new IllegalStateException("bad size");
            if (Math.min(q[2], q[4]) < 1 || Math.max(q[2], q[4]) > n) throw new IllegalStateException("bad row");
            if (Math.min(q[3], q[5]) < 1 || Math.max(q[3], q[5]) > m) throw new IllegalStateException("bad column");
            if (q[2] == q[4] && q[3] == q[5]) throw new IllegalStateException("a = b");
            for (int v : q) in.append(v).append(' ');
            in.append('\n');
        }
        String[] lines = run(in.toString()).split("\n");
        int at = 0;
        for (int[] q : tests) {
            String name = java.util.Arrays.toString(q) + ": ";
            boolean possible = rule(q[0], q[1], q[2], q[3], q[4], q[5]);
            if (!lines[at++].equals(possible ? "YES" : "NO")) throw new AssertionError(name + "wrong word");
            if (!possible) continue;
            String path = lines[at++];
            if (path.length() != q[0] * q[1] - 1) throw new AssertionError(name + "wrong length");
            boolean[][] seen = new boolean[q[0] + 2][q[1] + 2];
            int y = q[2], x = q[3];
            seen[y][x] = true;
            for (char c : path.toCharArray()) {
                if (c == 'U') y--;
                else if (c == 'D') y++;
                else if (c == 'L') x--;
                else if (c == 'R') x++;
                else throw new AssertionError(name + "letter " + c);
                if (y < 1 || x < 1 || y > q[0] || x > q[1] || seen[y][x]) throw new AssertionError(name + "bad step");
                seen[y][x] = true;
            }
            if (y != q[4] || x != q[5]) throw new AssertionError(name + "wrong end");
        }
        if (at != lines.length) throw new AssertionError("too many lines");
        cases += tests.size();
        tests.clear();
    }

    static List<int[]> list(int[]... tests) {
        return new ArrayList<>(List.of(tests));
    }

    static void allPairs(int n, int m) throws Exception {
        List<int[]> tests = new ArrayList<>();
        for (int a = 0; a < n * m; a++) {
            for (int b = 0; b < n * m; b++) {
                if (a != b) tests.add(new int[] {n, m, a / m + 1, a % m + 1, b / m + 1, b % m + 1});
                if (tests.size() == 100) check(tests);
            }
        }
        if (!tests.isEmpty()) check(tests);
    }

    public static void main(String[] args) throws Exception {
        boolean rule = has("possible"), cuts = has("hopeless");
        mustReject(() -> check(list(new int[] {3, 3, 1, 1, 1, 1})));
        mustReject(() -> check(list(new int[] {3, 3, 1, 1, 4, 1})));
        mustReject(() -> check(list(new int[] {51, 3, 1, 1, 2, 1})));

        for (int n = 1; n <= 5; n++) for (int m = n; n * m <= 30; m++) compareRule(n, m);

        check(list(new int[] {1, 3, 1, 1, 1, 3}, new int[] {1, 3, 1, 2, 1, 3}, new int[] {2, 2, 1, 1, 2, 2},
                new int[] {2, 2, 1, 1, 2, 1}, new int[] {4, 7, 1, 3, 3, 6}));       // the official example
        check(list(new int[] {3, 3, 1, 1, 2, 2}, new int[] {2, 5, 1, 3, 2, 3}, new int[] {3, 4, 2, 1, 1, 3},
                new int[] {4, 5, 1, 1, 1, 2}, new int[] {1, 50, 1, 50, 1, 1}, new int[] {5, 5, 1, 1, 5, 5}));
        int limit = !rule ? 16 : cuts ? 30 : 64;
        for (int n = 1; n <= 8; n++) for (int m = 1; m <= 8; m++) if (n * m <= limit) allPairs(n, m);
        if (cuts) check(list(new int[] {8, 8, 4, 4, 4, 5}, new int[] {10, 10, 1, 1, 10, 9}));
        if (rule && !cuts) {
            for (int m = 9; m <= 12; m++) {
                allPairs(2, m);
                allPairs(3, m);
                allPairs(m, 3);
            }
            Random random = new Random(2418);
            List<int[]> tests = new ArrayList<>();
            for (int i = 0; i < 5000; i++) {
                int n = i % 5 == 0 ? 50 : 1 + random.nextInt(50), m = i % 5 == 0 ? 50 : 2 + random.nextInt(49);
                int y1 = 1 + random.nextInt(n), x1 = 1 + random.nextInt(m), y2 = 1 + random.nextInt(n), x2 = 1 + random.nextInt(m);
                if (y1 != y2 || x1 != x2) tests.add(new int[] {n, m, y1, x1, y2, x2});
                if (tests.size() == 100) check(tests);
            }
            tests.clear();
            int[][] corners = {{1, 1}, {1, 50}, {50, 1}, {50, 50}, {25, 25}, {25, 26}, {1, 2}, {2, 1}};
            for (int[] a : corners) for (int[] b : corners) if (a != b) tests.add(new int[] {50, 50, a[0], a[1], b[0], b[1]});
            check(tests);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
