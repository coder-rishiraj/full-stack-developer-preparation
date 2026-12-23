import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Grid Puzzle II page (run by `npm run problems:verify`).
 * Any best choice is accepted: the squares are counted, their coins are added up, and the sum must be the first line.
 * The largest sum comes from trying all sets of columns for each row (n at most 4). For larger grids, a printed choice is
 * the best one exactly if no circle of exchanges brings more coins; a separate search over all arrows checks that.
 * Whether a choice exists comes from the Gale-Ryser condition, which is compared with the brute force.
 * Slow rung: the program that tries every choice (a method "fill") gets only grids with n at most 5.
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

    /** Refuses input that the statement does not allow. The two sums must be equal. */
    static void valid(int[] a, int[] b, int[][] c) {
        int n = a.length;
        if (n < 1 || n > 50 || b.length != n || c.length != n) throw new IllegalStateException("bad n");
        for (int v : a) if (v < 0 || v > n) throw new IllegalStateException("bad row number: " + v);
        for (int v : b) if (v < 0 || v > n) throw new IllegalStateException("bad column number: " + v);
        if (Arrays.stream(a).sum() != Arrays.stream(b).sum()) throw new IllegalStateException("the sums differ");
        for (int[] row : c) {
            if (row.length != n) throw new IllegalStateException("bad row length");
            for (int v : row) if (v < 0 || v > 1000) throw new IllegalStateException("bad number of coins: " + v);
        }
    }

    /** The most coins with rows row..n-1 for these column needs, or a very negative number. Tries every set of columns. */
    static int brute(int[] a, int[] left, int[][] c, int row) {
        int n = a.length;
        if (row == n) {
            for (int v : left) if (v != 0) return -1_000_000;
            return 0;
        }
        int best = -1_000_000;
        for (int set = 0; set < 1 << n; set++) {
            if (Integer.bitCount(set) != a[row]) continue;
            int[] next = left.clone();
            int sum = 0;
            boolean ok = true;
            for (int j = 0; j < n; j++) {
                if ((set >> j & 1) == 0) continue;
                sum += c[row][j];
                if (--next[j] < 0) ok = false;
            }
            if (ok) best = Math.max(best, sum + brute(a, next, c, row + 1));
        }
        return best;
    }

    /** For each k, the k largest rows fit into the columns. */
    static boolean rule(int[] a, int[] b) {
        int n = a.length;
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

    /** Longest ways over all arrows, all distances at once: true if some node can get back to itself with a gain. */
    static boolean canImprove(String[] grid, int[][] c) {
        int n = c.length;
        int[] far = new int[2 * n];
        for (int round = 0; round < 2 * n; round++) {
            int[] next = far.clone();
            boolean changed = false;
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    boolean x = grid[i].charAt(j) == 'X';
                    int from = x ? n + j : i, to = x ? i : n + j, d = far[from] + (x ? -c[i][j] : c[i][j]);
                    if (d > next[to]) {
                        next[to] = d;
                        changed = true;
                    }
                }
            }
            far = next;
            if (!changed) return false;
        }
        return true;
    }

    static String wrong(int[] a, int[] b, int[][] c, String output) {
        int n = a.length;
        String[] words = output.trim().split("\\s+");
        if (words.length != n + 1) return "not " + (n + 1) + " lines";
        String[] grid = Arrays.copyOfRange(words, 1, n + 1);
        int[] cols = new int[n];
        int sum = 0;
        for (int i = 0; i < n; i++) {
            if (grid[i].length() != n) return "line " + (i + 2) + " has the wrong length";
            int count = 0;
            for (int j = 0; j < n; j++) {
                char x = grid[i].charAt(j);
                if (x != 'X' && x != '.') return "bad character";
                if (x == 'X') {
                    count++;
                    cols[j]++;
                    sum += c[i][j];
                }
            }
            if (count != a[i]) return "row " + (i + 1) + " has " + count + " squares";
        }
        if (!Arrays.equals(cols, b)) return "columns " + Arrays.toString(cols);
        if (!words[0].equals(String.valueOf(sum))) return "the squares have " + sum + " coins";
        return canImprove(grid, c) ? "more coins are possible" : null;
    }

    /** best = the largest number of coins, -1 = impossible, UNKNOWN = possible, checked by circles only. */
    static final int UNKNOWN = -2;

    static void expect(int best, int[] a, int[] b, int[][] c) throws Exception {
        valid(a, b, c);
        int n = a.length;
        if (rule(a, b) != (best != -1)) throw new IllegalStateException("bad expected value");
        if (n <= 4) {
            int most = Math.max(-1, brute(a, b, c, 0));
            if (best == UNKNOWN) best = most;
            if (most != best) throw new IllegalStateException("bad expected value");
        }
        if (n > largest) return;
        StringBuilder text = new StringBuilder().append(n).append('\n');
        add(text, a);
        add(text, b);
        for (int[] row : c) add(text, row);
        String got = run(text.toString()).trim();
        String problem = best == -1 ? got.equals("-1") ? null : "-1 expected" : wrong(a, b, c, got);
        if (problem == null && best >= 0 && !got.startsWith(best + "\n")) problem = best + " expected";
        if (problem != null) throw new AssertionError(text + problem + ", printed:\n" + got);
        cases++;
    }

    static void add(StringBuilder text, int[] list) {
        for (int j = 0; j < list.length; j++) text.append(j == 0 ? "" : " ").append(list[j]);
        text.append('\n');
    }

    static void refuse(int best, int[] a, int[] b, int[][] c) throws Exception {
        try {
            expect(best, a, b, c);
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

    static int[][] table(int n, int... v) {
        int[][] c = new int[n][];
        for (int i = 0; i < n; i++) c[i] = Arrays.copyOfRange(v, i * n, i * n + n);
        return c;
    }

    static int[][] random(int n, int most, Random r) {
        int[][] c = new int[n][n];
        for (int[] row : c) for (int j = 0; j < n; j++) row[j] = r.nextInt(most + 1);
        return c;
    }

    static void moveOne(int[] list, Random r) {
        int from = r.nextInt(list.length), to = r.nextInt(list.length);
        if (list[from] > 0 && list[to] < list.length) {
            list[from]--;
            list[to]++;
        }
    }

    /** The row and column counts of a random grid, where a square is chosen with the given chance. */
    static int[][] counts(int n, double chance, Random r) {
        int[][] sums = new int[2][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (r.nextDouble() < chance) {
                    sums[0][i]++;
                    sums[1][j]++;
                }
            }
        }
        return sums;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("fill")) largest = 5;
        refuse(0, list(), list(), new int[0][]);
        refuse(0, list(1), list(0), table(1, 5));           // the statement promises equal sums
        refuse(5, list(1), list(1), table(1, 1001));
        refuse(-1, list(2, -1), list(1, 0), table(2, 1, 1, 1, 1));
        refuse(22, list(1, 1, 2), list(1, 1, 2), table(3, 1, 5, 6, 8, 4, 9, 3, 1, 6));   // wrong expected value
        refuse(UNKNOWN, same(51, 1), same(51, 1), new int[51][51]);
        if (wrong(list(1, 1), list(1, 1), table(2, 1, 5, 5, 1), "2\nX.\n.X") == null) throw new AssertionError("a poor grid was accepted");
        if (wrong(list(1, 1), list(1, 1), table(2, 1, 5, 5, 1), "9\n.X\nX.") == null) throw new AssertionError("a wrong sum was accepted");

        // Examples, dry runs, edge cases
        expect(32, list(0, 1, 3, 2, 0), list(1, 2, 2, 0, 1),
                table(5, 2, 5, 1, 5, 1, 0, 2, 5, 1, 2, 3, 8, 9, 3, 5, 1, 4, 3, 7, 3, 0, 3, 6, 2, 8));
        expect(23, list(1, 1, 2), list(1, 1, 2), table(3, 1, 5, 6, 8, 4, 9, 3, 1, 6));
        expect(-1, list(3, 3, 1), list(3, 3, 1), table(3, 1, 2, 3, 4, 5, 6, 7, 8, 9));
        expect(0, list(0), list(0), table(1, 7));
        expect(7, list(1), list(1), table(1, 7));
        expect(0, list(0, 0), list(0, 0), table(2, 9, 9, 9, 9));
        expect(0, list(1, 1), list(1, 1), table(2, 0, 0, 0, 0));
        expect(10, list(2, 2), list(2, 2), table(2, 1, 2, 3, 4));
        expect(0, same(5, 0), same(5, 0),                   // the smallest official CSES test
                table(5, 50, 0, 1, 16, 6, 83, 34, 59, 61, 91, 84, 50, 38, 69, 1, 26, 2, 74, 33, 41, 92, 62, 33, 32, 28));

        Random r = new Random(475);
        for (int t = 0; t < 1500; t++) {
            int n = 1 + r.nextInt(4);
            int[][] s = counts(n, r.nextDouble(), r), c = random(n, r.nextInt(3) == 0 ? 2 : r.nextInt(2) == 0 ? 9 : 1000, r);
            expect(UNKNOWN, s[0], s[1], c);
            moveOne(s[0], r);
            moveOne(s[1], r);
            expect(rule(s[0], s[1]) ? UNKNOWN : -1, s[0], s[1], c);
        }
        for (int t = 0; t < 60; t++) {
            int n = 5 + r.nextInt(16);
            int[][] s = counts(n, r.nextDouble(), r), c = random(n, t % 3 == 0 ? 3 : 1000, r);
            expect(UNKNOWN, s[0], s[1], c);
            for (int k = 0; k < 2 * n; k++) moveOne(s[k % 2], r);
            expect(rule(s[0], s[1]) ? UNKNOWN : -1, s[0], s[1], c);
        }
        // The largest inputs
        int n = 50;
        int[] stairs = new int[n], short1 = same(n, n);
        for (int i = 0; i < n; i++) stairs[i] = i + 1;
        short1[n - 1] = 0;
        int[][] full = new int[n][n], product = new int[n][n], near = new int[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                full[i][j] = 1000;
                product[i][j] = (i + 1) * (j + 1) / 3;
                near[i][j] = Math.max(0, 1000 - (i - j) * (i - j));
            }
        }
        expect(2_500_000, same(n, n), same(n, n), full);    // the largest total
        expect(1_250_000, same(n, 25), same(n, 25), full);
        expect(0, same(n, 0), same(n, 0), full);
        expect(50_000, same(n, 1), same(n, 1), near);       // the main diagonal
        expect(UNKNOWN, same(n, 25), same(n, 25), product);
        expect(UNKNOWN, stairs, stairs, near);
        expect(UNKNOWN, same(n, 25), same(n, 25), random(n, 1000, r));
        expect(-1, short1, short1, random(n, 1000, r));
        System.out.println("PASS " + cases + " cases");
    }
}
