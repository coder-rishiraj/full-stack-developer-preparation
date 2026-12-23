import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the High Score page (run by `npm run problems:verify`).
 * Small answers come from a table of best scores between all pairs of rooms (Floyd-Warshall with max),
 * large ones from the way the input is built.
 * Slow rung: the program that tries all routes (method "tryRoutes") gets at most 8 rooms.
 */
class Tests {
    static final long NONE = Long.MIN_VALUE;
    static int cases = 0;
    static boolean slow;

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

    static String cut(String s) {
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    static String text(int n, int[][] t) {
        StringBuilder sb = new StringBuilder().append(n).append(' ').append(t.length).append('\n');
        for (int[] e : t) sb.append(e[0]).append(' ').append(e[1]).append(' ').append(e[2]).append('\n');
        return sb.toString();
    }

    static void validate(int n, int[][] t) {
        if (n < 1 || n > 2500) throw new IllegalStateException("bad n: " + n);
        if (t.length < 1 || t.length > 5000) throw new IllegalStateException("bad m: " + t.length);
        for (int[] e : t) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("no such room");
            if (Math.abs((long) e[2]) > 1_000_000_000L) throw new IllegalStateException("bad score: " + e[2]);
        }
        boolean[] seen = new boolean[n + 1];
        seen[1] = true;
        for (boolean more = true; more; ) {
            more = false;
            for (int[] e : t) if (seen[e[0]] && !seen[e[1]]) more = seen[e[1]] = true;
        }
        if (!seen[n]) throw new IllegalStateException("room n cannot be reached");
    }

    /** Best scores for all pairs, only for few rooms (values can double in each step). */
    static long reference(int n, int[][] t) {
        long[][] d = new long[n + 1][n + 1];
        for (long[] row : d) java.util.Arrays.fill(row, NONE);
        for (int i = 1; i <= n; i++) d[i][i] = 0;
        for (int[] e : t) d[e[0]][e[1]] = Math.max(d[e[0]][e[1]], e[2]);
        for (int k = 1; k <= n; k++) {
            for (int i = 1; i <= n; i++) {
                for (int j = 1; j <= n; j++) {
                    if (d[i][k] != NONE && d[k][j] != NONE) d[i][j] = Math.max(d[i][j], d[i][k] + d[k][j]);
                }
            }
        }
        for (int v = 1; v <= n; v++) {
            if (d[v][v] > 0 && d[1][v] != NONE && d[v][n] != NONE) return -1;
        }
        return d[1][n];
    }

    static void check(int n, int[][] t, long expected) throws Exception {
        validate(n, t);
        if (n <= 8 && reference(n, t) != expected) throw new IllegalStateException("the expected value is wrong: " + text(n, t));
        if (slow && n > 8) return;
        String input = text(n, t), out = run(input).trim();
        if (!out.equals("" + expected)) throw new AssertionError(cut(input) + "expected " + expected + " but got " + cut(out));
        cases++;
    }

    static void refuse(int n, int[]... t) throws Exception {
        try {
            check(n, t, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] t(int a, int b, int x) {
        return new int[] {a, b, x};
    }

    public static void main(String[] args) throws Exception {
        slow = has("tryRoutes");
        refuse(2);
        refuse(3, t(1, 2, 0));                                  // room 3 cannot be reached
        refuse(1, t(1, 2, 0));
        refuse(2, t(1, 2, 1_000_000_001));
        refuse(2, t(1, 2, 5));                                  // wrong expected value

        final int max = 1_000_000_000;
        int[][] two = {t(4, 6, 3), t(2, 4, -1), t(1, 2, 4), t(1, 3, 5), t(3, 2, 1), t(2, 5, 2), t(5, 5, 1)};
        check(4, new int[][] {t(1, 2, 3), t(2, 4, -1), t(1, 3, -2), t(3, 4, 7), t(1, 4, 4)}, 5);
        check(6, two, 8);
        check(4, new int[][] {t(1, 2, -3), t(2, 3, 2), t(3, 2, -1), t(2, 4, 1)}, -1);
        check(4, new int[][] {t(1, 4, 5), t(1, 2, 1), t(2, 3, 1), t(3, 2, 1)}, 5);
        check(4, new int[][] {t(1, 4, 5), t(2, 3, 1), t(3, 2, 1), t(3, 4, 1)}, 5);
        check(2, new int[][] {t(1, 2, 3), t(2, 1, -2)}, -1);
        check(3, new int[][] {t(1, 2, 4), t(2, 2, 0), t(2, 3, 1)}, 5);
        check(3, new int[][] {t(3, 1, 0), t(2, 3, 1), t(1, 2, 0)}, -1);
        check(1, new int[][] {t(1, 1, 5)}, -1);
        check(1, new int[][] {t(1, 1, -5)}, 0);
        check(2, new int[][] {t(1, 2, -5)}, -5);
        check(2, new int[][] {t(1, 2, -1)}, -1);
        check(2, new int[][] {t(1, 2, 3), t(1, 2, 7), t(1, 2, -4)}, 7);
        check(5, new int[][] {t(4, 5, max), t(3, 4, max), t(2, 3, max), t(1, 2, max)}, 4L * max);
        check(5, new int[][] {t(4, 5, -max), t(3, 4, -max), t(2, 3, -max), t(1, 2, -max)}, -4L * max);

        Random random = new Random(32);
        for (int i = 0; i < 4000; i++) {
            int n = 1 + random.nextInt(7), m = 1 + random.nextInt(14);
            int low = i % 2 == 0 ? -6 : -20, high = i % 2 == 0 ? 2 : 6;
            int[][] t = new int[m][];
            for (int j = 0; j < m; j++) {
                t[j] = t(1 + random.nextInt(n), 1 + random.nextInt(n), low + random.nextInt(high - low + 1));
            }
            try {
                validate(n, t);
            } catch (IllegalStateException e) {
                continue;                                       // room n cannot be reached
            }
            check(n, t, reference(n, t));
        }

        int n = 2500;
        for (int x : new int[] {max, -max}) {
            int[][] chain = new int[n - 1][], full = new int[5000][];
            for (int i = 1; i < n; i++) chain[n - 1 - i] = t(i, i + 1, x);      // listed backwards: slowest order
            for (int i = 0; i < 5000; i++) full[i] = i < n - 1 ? chain[i] : t(i % n + 1, i % n + 1, -1);
            check(n, chain, (n - 1L) * x);
            check(n, full, (n - 1L) * x);
            full[4999] = t(n - 1, n - 1, 1);                    // now one loop gains something
            check(n, full, -1);
            full[4999] = t(n, 1, x < 0 ? max : -max);           // back from the last room to the first
            check(n, full, x < 0 ? (n - 1L) * x : -1);
        }
        int[][] loops = new int[5000][];
        for (int i = 0; i < 5000; i++) loops[i] = t(1, 1, max);
        loops[4999] = t(1, n, 1);
        check(n, loops, -1);                                    // the values grow fastest here
        System.out.println("PASS " + cases + " cases");
    }
}
