import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Grid Puzzle I page (run by `npm run problems:verify`).
 * Any valid choice is accepted: the squares of each row and column are counted. Whether a choice exists comes from trying
 * all sets of columns for each row (n at most 4), from the way the input was built, or from a counting rule for sets of
 * rows (the Gale-Ryser condition), which is itself compared with the brute force.
 * Slow rung: the program that tries every choice (a method "fill") gets only grids with n at most 4 and the CSES example.
 */
class Tests {
    static int cases = 0;
    static int largest = 50;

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

    /** Refuses input that the statement does not allow. The two sums may differ. */
    static void valid(int[] a, int[] b) {
        int n = a.length;
        if (n < 1 || n > 50 || b.length != n) throw new IllegalStateException("bad n");
        for (int v : a) if (v < 0 || v > n) throw new IllegalStateException("bad row number: " + v);
        for (int v : b) if (v < 0 || v > n) throw new IllegalStateException("bad column number: " + v);
    }

    /** Tries every set of columns for each row. */
    static boolean brute(int[] a, int[] left, int row) {
        int n = a.length;
        if (row == n) {
            for (int v : left) if (v != 0) return false;
            return true;
        }
        for (int set = 0; set < 1 << n; set++) {
            if (Integer.bitCount(set) != a[row]) continue;
            int[] next = left.clone();
            boolean ok = true;
            for (int j = 0; j < n; j++) if ((set >> j & 1) != 0 && --next[j] < 0) ok = false;
            if (ok && brute(a, next, row + 1)) return true;
        }
        return false;
    }

    /** Equal sums, and for each k the k largest rows fit into the columns. */
    static boolean rule(int[] a, int[] b) {
        int n = a.length;
        if (Arrays.stream(a).sum() != Arrays.stream(b).sum()) return false;
        int[] s = a.clone();
        Arrays.sort(s);
        int wanted = 0;
        for (int k = 1; k <= n; k++) {
            wanted += s[n - k];
            int space = 0;
            for (int v : b) space += Math.min(v, k);
            if (wanted > space) return false;
        }
        return true;
    }

    static String wrong(int[] a, int[] b, String output) {
        int n = a.length;
        String[] grid = output.trim().split("\\s+");
        if (grid.length != n) return "not " + n + " lines";
        int[] cols = new int[n];
        for (int i = 0; i < n; i++) {
            if (grid[i].length() != n) return "line " + (i + 1) + " has the wrong length";
            int count = 0;
            for (int j = 0; j < n; j++) {
                char c = grid[i].charAt(j);
                if (c != 'X' && c != '.') return "bad character";
                if (c == 'X') {
                    count++;
                    cols[j]++;
                }
            }
            if (count != a[i]) return "row " + (i + 1) + " has " + count + " squares";
        }
        return Arrays.equals(cols, b) ? null : "columns " + Arrays.toString(cols);
    }

    static void expect(boolean possible, int[] a, int[] b) throws Exception {
        valid(a, b);
        int n = a.length;
        if (rule(a, b) != possible) throw new IllegalStateException("bad expected value");
        if (n <= 4 && brute(a, b, 0) != possible) throw new IllegalStateException("the two references disagree");
        if (n > largest) return;
        StringBuilder text = new StringBuilder().append(n).append('\n');
        for (int[] list : new int[][] {a, b}) {
            for (int j = 0; j < n; j++) text.append(j == 0 ? "" : " ").append(list[j]);
            text.append('\n');
        }
        String got = run(text.toString());
        String problem = possible ? wrong(a, b, got) : got.trim().equals("-1") ? null : "-1 expected";
        if (problem != null) throw new AssertionError(text + problem + ", printed:\n" + got);
        cases++;
    }

    static void refuse(boolean possible, int[] a, int[] b) throws Exception {
        try {
            expect(possible, a, b);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(a) + " " + Arrays.toString(b));
    }

    static int[] list(int... v) {
        return v;
    }

    static int[] same(int n, int v) {
        int[] all = new int[n];
        Arrays.fill(all, v);
        return all;
    }

    /** The row and column counts of a random grid, where a square is chosen with the given chance. */
    static int[][] counts(int n, double chance, Random r) {
        int[][] sums = new int[2][n];
        double[] weight = new double[n];
        for (int j = 0; j < n; j++) weight[j] = r.nextBoolean() ? 1 : r.nextDouble() * 2;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (r.nextDouble() < chance * weight[j]) {
                    sums[0][i]++;
                    sums[1][j]++;
                }
            }
        }
        return sums;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("fill")) largest = 4;
        refuse(true, list(), list());
        refuse(false, list(2), list(0));
        refuse(false, list(-1), list(0));
        refuse(false, list(1, 1), list(1));
        refuse(true, same(51, 1), same(51, 1));
        refuse(false, list(1, 2), list(1, 2));              // wrong expected value
        if (wrong(list(1, 1), list(1, 1), "X.\nX.\n") == null) throw new AssertionError("a bad grid was accepted");
        if (wrong(list(1, 1), list(1, 1), "X.\n.X\nXX\n") == null) throw new AssertionError("a bad grid was accepted");

        // Examples, dry runs, edge cases
        int limit = largest;
        largest = 50;
        expect(true, list(0, 1, 3, 2, 0), list(1, 2, 2, 0, 1));
        largest = limit;
        expect(true, list(1, 1, 2, 3), list(1, 2, 1, 3));
        expect(false, list(3, 3, 1), list(3, 3, 1));
        expect(true, list(1, 2), list(1, 2));
        expect(true, list(0), list(0));
        expect(true, list(1), list(1));
        expect(false, list(0), list(1));
        expect(false, list(1), list(0));
        expect(true, list(0, 0, 0), list(0, 0, 0));
        expect(true, list(3, 3, 3), list(3, 3, 3));
        expect(false, list(1, 1), list(1, 2));
        expect(false, list(1, 2), list(1, 1));
        // The small official CSES tests
        expect(false, list(0, 0, 3), list(3, 0, 0));
        expect(false, list(5, 5, 5, 5, 5), list(0, 5, 0, 5, 0));

        // Every input with n up to 3, then random ones with n = 4
        for (int n = 1; n <= 3; n++) {
            int all = 1;
            for (int i = 0; i < 2 * n; i++) all *= n + 1;
            for (int code = 0; code < all; code++) {
                int[] v = new int[2 * n];
                for (int i = 0, c = code; i < 2 * n; i++, c /= n + 1) v[i] = c % (n + 1);
                int[] a = Arrays.copyOfRange(v, 0, n), b = Arrays.copyOfRange(v, n, 2 * n);
                expect(brute(a, b, 0), a, b);
            }
        }
        Random r = new Random(474);
        for (int t = 0; t < 600; t++) {
            int[][] s = counts(4, r.nextDouble(), r);
            expect(true, s[0], s[1]);
            for (int step = 0; step < 2; step++) {          // move one square in the numbers: often impossible, same sum
                int from = r.nextInt(4), to = r.nextInt(4);
                if (s[step][from] > 0 && s[step][to] < 4) {
                    s[step][from]--;
                    s[step][to]++;
                }
            }
            expect(brute(s[0], s[1], 0), s[0], s[1]);
        }
        // Larger grids
        for (int t = 0; t < 300; t++) {
            int n = 5 + r.nextInt(46);
            int[][] s = counts(n, r.nextDouble(), r);
            expect(true, s[0], s[1]);
            for (int step = 0; step < 3 * n; step++) {
                int side = r.nextInt(2), from = r.nextInt(n), to = r.nextInt(n);
                if (s[side][from] > 0 && s[side][to] < n) {
                    s[side][from]--;
                    s[side][to]++;
                }
            }
            expect(rule(s[0], s[1]), s[0], s[1]);
        }
        int n = 50;
        expect(true, same(n, 0), same(n, 0));
        expect(true, same(n, n), same(n, n));
        expect(true, same(n, 25), same(n, 25));
        int[] stairs = new int[n], mirrored = new int[n], short1 = same(n, n);
        for (int i = 0; i < n; i++) {
            stairs[i] = i + 1;
            mirrored[i] = n - i;
        }
        expect(true, stairs, stairs);                       // exactly one choice exists
        expect(true, stairs, mirrored);
        short1[n - 1] = 0;
        expect(true, short1, same(n, n - 1));
        expect(false, short1, short1);                      // equal sums, no choice
        System.out.println("PASS " + cases + " cases");
    }
}
