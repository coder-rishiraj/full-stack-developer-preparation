import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Distinct Sums Grid page (run by `npm run problems:verify`).
 * Many grids are right, so the test counts each number and compares all 2n sums.
 * That n = 1, 2, 3 are impossible is confirmed by a separate search over all grids of these sizes.
 * Slow rung, found by the name of a method: "fill" searches cell by cell and gets n up to 5.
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

    static boolean valid(int[][] g) {
        int n = g.length;
        int[] count = new int[n + 1];
        boolean[] seen = new boolean[n * n + 1];
        for (int[] row : g) {
            int sum = 0;
            for (int v : row) {
                if (v < 1 || v > n) return false;
                count[v]++;
                sum += v;
            }
            if (seen[sum]) return false;
            seen[sum] = true;
        }
        for (int c = 0; c < n; c++) {
            int sum = 0;
            for (int[] row : g) sum += row[c];
            if (seen[sum]) return false;
            seen[sum] = true;
        }
        for (int v = 1; v <= n; v++) if (count[v] != n) return false;
        return true;
    }

    /** Tries every grid with numbers 1 to n. */
    static boolean exists(int[][] g, int k) {
        int n = g.length;
        if (k == n * n) return valid(g);
        for (int v = 1; v <= n; v++) {
            g[k / n][k % n] = v;
            if (exists(g, k + 1)) return true;
        }
        return false;
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > 1000) throw new IllegalStateException("bad n");
        String out = run(n + "\n").trim();
        if (out.equals("IMPOSSIBLE") != (n <= 3)) throw new AssertionError(n + ": IMPOSSIBLE is wrong or missing");
        if (n > 3) {
            String[] lines = out.split("\n");
            if (lines.length != n) throw new AssertionError(n + ": wrong number of rows");
            int[][] g = new int[n][n];
            for (int r = 0; r < n; r++) {
                StringTokenizer st = new StringTokenizer(lines[r]);
                if (st.countTokens() != n) throw new AssertionError(n + ": wrong length of a row");
                for (int c = 0; c < n; c++) g[r][c] = Integer.parseInt(st.nextToken());
            }
            if (!valid(g)) throw new AssertionError(n + ": wrong numbers or equal sums");
        }
        cases++;
    }

    public static void main(String[] args) throws Exception {
        boolean search = has("fill");
        mustReject(() -> check(0));
        mustReject(() -> check(1001));
        for (int n = 1; n <= 3; n++) if (exists(new int[n][n], 0)) throw new AssertionError(n + " is possible");
        if (!valid(new int[][] {{2, 3, 1, 1, 1}, {1, 5, 5, 3, 3}, {2, 3, 5, 2, 4}, {5, 4, 5, 4, 1}, {2, 3, 4, 4, 2}})) {
            throw new AssertionError("the official example must be valid");
        }
        if (valid(new int[][] {{1, 1}, {2, 2}})) throw new AssertionError("equal column sums must be rejected");

        for (int n = 1; n <= 5; n++) check(n);              // with the official example 5
        if (!search) {
            for (int n = 6; n <= 150; n++) check(n);
            for (int n = 151; n < 1000; n += 53) check(n);
            check(998);
            check(999);
            check(1000);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
