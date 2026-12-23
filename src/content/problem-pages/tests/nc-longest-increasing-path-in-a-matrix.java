import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Longest Increasing Path In a Matrix page (run by
 * `npm run problems:verify`). The expected length comes from repeated passes over the whole matrix until no
 * value changes. For matrices with at most 6 cells it is also compared with a list of all sequences of moves.
 * Slow rung: trying every walk (method "walk") only gets matrices in which it makes at most 300,000 calls;
 * the number of calls is computed before.
 * All tests run in a thread with a large stack, because the recursion with a table (method "longestFrom") gets
 * 40,000 calls deep on the winding matrix. With the default stack it can overflow there, as the page says.
 */
class Tests {
    static final int MAX = Integer.MAX_VALUE;
    static final int[][] STEPS = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}};
    static int cases = 0;
    static double mostCalls = Double.MAX_VALUE;

    /** Relaxes the lengths (and the numbers of walks) until nothing changes. Returns {length, calls}. */
    static double[] reference(int[][] m) {
        int rows = m.length, cols = m[0].length;
        Integer[] order = new Integer[rows * cols];
        for (int i = 0; i < order.length; i++) order[i] = i;
        // Large numbers first makes the first pass sufficient; the second pass checks that.
        Arrays.sort(order, (x, y) -> Integer.compare(m[y / cols][y % cols], m[x / cols][x % cols]));
        int[] length = new int[rows * cols];
        double[] calls = new double[rows * cols];
        boolean changed = true;
        for (int pass = 0; changed; pass++) {
            if (pass > 1) throw new IllegalStateException("the reference is not stable");
            changed = false;
            for (int cell : order) {
                int r = cell / cols, c = cell % cols, best = 1;
                double sum = 1;
                for (int[] s : STEPS) {
                    int nr = r + s[0], nc = c + s[1];
                    if (nr < 0 || nc < 0 || nr >= rows || nc >= cols || m[nr][nc] <= m[r][c]) continue;
                    best = Math.max(best, 1 + length[nr * cols + nc]);
                    sum += calls[nr * cols + nc];
                }
                if (best != length[cell]) changed = true;
                length[cell] = best;
                calls[cell] = sum;
            }
        }
        double total = 0;
        for (double x : calls) total += x;
        return new double[] {Arrays.stream(length).max().getAsInt(), total};
    }

    /** Follows every sequence of moves from every cell, written as a number in base 4. */
    static int allMoves(int[][] m) {
        int rows = m.length, cols = m[0].length, best = 1;
        for (int start = 0; start < rows * cols; start++) {
            for (int code = 0; code < 1 << 2 * (rows * cols - 1); code++) {
                int r = start / cols, c = start % cols, cells = 1;
                for (int left = code; cells < rows * cols; left >>= 2) {
                    int nr = r + STEPS[left & 3][0], nc = c + STEPS[left & 3][1];
                    if (nr < 0 || nc < 0 || nr >= rows || nc >= cols || m[nr][nc] <= m[r][c]) break;
                    r = nr;
                    c = nc;
                    cells++;
                }
                best = Math.max(best, cells);
            }
        }
        return best;
    }

    static void check(int[][] m) {
        if (m.length < 1 || m.length > 200) throw new IllegalStateException("bad number of rows");
        for (int[] row : m) {
            if (row.length < 1 || row.length > 200 || row.length != m[0].length) throw new IllegalStateException("bad row");
            for (int x : row) if (x < 0) throw new IllegalStateException("bad number: " + x);
        }
        double[] want = reference(m);
        if (m.length * m[0].length <= 6 && allMoves(m) != want[0]) throw new IllegalStateException("the references differ");
        if (want[1] > mostCalls) return;
        int[][] copy = new int[m.length][];
        for (int r = 0; r < m.length; r++) copy[r] = m[r].clone();
        int got = new Solution().longestIncreasingPath(m);
        String shown = m.length * m[0].length <= 30 ? Arrays.deepToString(copy) : m.length + " x " + m[0].length;
        if (got != (int) want[0]) throw new AssertionError(shown + ": expected " + (int) want[0] + " but got " + got);
        for (int r = 0; r < m.length; r++) {
            if (!Arrays.equals(m[r], copy[r])) throw new AssertionError(shown + ": the matrix was changed");
        }
        cases++;
    }

    static void expect(int want, int[][] m) {
        if (reference(m)[0] != want) throw new IllegalStateException("bad expected value " + want);
        check(m);
    }

    static void refuse(int[][] m) {
        try {
            check(m);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] random(int rows, int cols, int values, Random random) {
        int[][] m = new int[rows][cols];
        for (int[] row : m) for (int c = 0; c < cols; c++) row[c] = random.nextInt(values);
        return m;
    }

    /** Numbers that go down the first column, up the second one, and so on. */
    static int[][] winding(int rows, int cols, int step) {
        int[][] m = new int[rows][cols];
        for (int c = 0, next = 0; c < cols; c++) {
            for (int i = 0; i < rows; i++, next += step) m[c % 2 == 0 ? i : rows - 1 - i][c] = next;
        }
        return m;
    }

    static int[][] sums(int rows, int cols) {
        int[][] m = new int[rows][cols];
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) m[r][c] = r + c;
        return m;
    }

    static void all() {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("walk")) mostCalls = 300_000;
        refuse(new int[0][0]);
        refuse(new int[][] {{}});
        refuse(new int[][] {{1, 2}, {3}});
        refuse(new int[][] {{-1}});
        refuse(new int[201][1]);
        refuse(new int[1][201]);

        // Examples, dry runs, edge cases
        expect(4, new int[][] {{9, 9, 4}, {6, 6, 8}, {2, 1, 1}});
        expect(4, new int[][] {{3, 4, 5}, {3, 2, 6}, {2, 2, 1}});
        expect(1, new int[][] {{1}});
        expect(1, new int[][] {{0}});
        expect(1, new int[][] {{MAX}});
        expect(1, new int[][] {{7, 7}, {7, 7}});
        expect(3, new int[][] {{1, 2, 3, 2}});
        expect(3, new int[][] {{2, 1, 3, 4}});
        expect(2, new int[][] {{4}, {3}, {5}});
        expect(2, new int[][] {{MAX, 0}});
        expect(3, new int[][] {{0, MAX - 1, MAX}});
        expect(4, new int[][] {{1, 2}, {4, 3}});
        expect(5, sums(3, 3));
        expect(19, sums(10, 10));

        Random random = new Random(329);
        for (int t = 0; t < 300; t++) check(random(1 + random.nextInt(2), 1 + random.nextInt(3), 1 + random.nextInt(8), random));
        for (int t = 0; t < 1_000; t++) check(random(1 + random.nextInt(8), 1 + random.nextInt(8), 1 + random.nextInt(40), random));
        for (int t = 0; t < 20; t++) check(random(1 + random.nextInt(200), 1 + random.nextInt(200), 1 + random.nextInt(MAX), random));

        // The largest matrices
        expect(40_000, winding(200, 200, 1));
        expect(40_000, winding(200, 200, 53_687));          // numbers up to about 2^31
        expect(399, sums(200, 200));
        expect(1, new int[200][200]);
        expect(200, winding(200, 1, 1));
        expect(200, sums(1, 200));
        check(random(200, 200, MAX, random));
        check(random(200, 200, 3, random));
    }

    public static void main(String[] args) throws Exception {
        Throwable[] failure = new Throwable[1];
        Thread thread = new Thread(null, Tests::all, "tests", 1L << 29);
        thread.setUncaughtExceptionHandler((t, e) -> failure[0] = e);
        thread.start();
        thread.join();
        if (failure[0] != null) throw new AssertionError(failure[0].toString(), failure[0]);
        System.out.println("PASS " + cases + " cases");
    }
}
