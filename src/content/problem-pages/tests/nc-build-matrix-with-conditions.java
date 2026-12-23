import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Build Matrix With Conditions page (run by `npm run problems:verify`).
 * Any valid matrix is accepted. Whether one exists is decided independently: with a transitive
 * closure of the conditions (Warshall), an answer exists if no number has to come before itself.
 * Slow rung: the search over all cells (method "put") gets k up to 3, and k = 4 only when an answer
 * exists. The other rungs also run on k = 400 with 10,000 conditions of each kind.
 */
class Tests {
    static int cases = 0;
    static boolean allCells;

    static void validate(int k, int[][] rows, int[][] cols) {
        if (k < 2 || k > 400) throw new IllegalStateException("bad k: " + k);
        for (int[][] conditions : new int[][][] {rows, cols}) {
            if (conditions.length < 1 || conditions.length > 10_000) throw new IllegalStateException("bad number of conditions");
            for (int[] c : conditions) {
                if (c.length != 2 || c[0] < 1 || c[0] > k || c[1] < 1 || c[1] > k || c[0] == c[1]) {
                    throw new IllegalStateException("bad condition: " + Arrays.toString(c));
                }
            }
        }
    }

    static boolean possible(int k, int[][] conditions) {
        boolean[][] r = new boolean[k + 1][k + 1];
        for (int[] c : conditions) r[c[0]][c[1]] = true;
        for (int m = 1; m <= k; m++) {
            for (int i = 1; i <= k; i++) {
                for (int j = 1; j <= k && r[i][m]; j++) r[i][j] |= r[m][j];
            }
        }
        for (int i = 1; i <= k; i++) if (r[i][i]) return false;
        return true;
    }

    /** Null if the matrix is a right answer, otherwise what is wrong with it. */
    static String problem(int k, int[][] rows, int[][] cols, boolean possible, int[][] got) {
        if (!possible) return got.length == 0 ? null : "no matrix exists, the answer must be empty";
        if (got.length != k) return "a matrix exists, but the answer has " + got.length + " rows";
        int[] row = new int[k + 1], col = new int[k + 1];
        Arrays.fill(row, -1);
        for (int r = 0; r < k; r++) {
            if (got[r].length != k) return "row " + r + " has " + got[r].length + " cells";
            for (int c = 0; c < k; c++) {
                int x = got[r][c];
                if (x < 0 || x > k) return "strange value " + x;
                if (x == 0) continue;
                if (row[x] >= 0) return x + " stands in two cells";
                row[x] = r;
                col[x] = c;
            }
        }
        for (int x = 1; x <= k; x++) if (row[x] < 0) return x + " is missing";
        for (int[] c : rows) if (row[c[0]] >= row[c[1]]) return c[0] + " is not above " + c[1];
        for (int[] c : cols) if (col[c[0]] >= col[c[1]]) return c[0] + " is not left of " + c[1];
        return null;
    }

    static void check(int k, int[][] rows, int[][] cols, boolean want) {
        validate(k, rows, cols);
        boolean possible = possible(k, rows) && possible(k, cols);
        if (possible != want) throw new IllegalStateException("the test is wrong");
        if (allCells && k > (possible ? 4 : 3)) return;
        String before = Arrays.deepToString(rows) + Arrays.deepToString(cols);
        int[][] got = new Solution().buildMatrix(k, rows, cols);
        String input = "k = " + k + ", " + (before.length() > 300 ? before.substring(0, 300) + "..." : before);
        String wrong = problem(k, rows, cols, possible, got);
        if (wrong != null) throw new AssertionError(input + ": " + wrong);
        if (!before.equals(Arrays.deepToString(rows) + Arrays.deepToString(cols))) throw new AssertionError(input + ": the input was changed");
        cases++;
    }

    static void refuse(int k, int[][] rows, int[][] cols) {
        try {
            check(k, rows, cols, true);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] random(int k, int size, boolean ordered, Random random) {
        int[] name = new int[k];
        for (int i = 0; i < k; i++) name[i] = i + 1;
        for (int i = k - 1; i > 0; i--) {
            int j = random.nextInt(i + 1), t = name[i];
            name[i] = name[j];
            name[j] = t;
        }
        int[][] out = new int[size][];
        for (int i = 0; i < size; i++) {
            int a = random.nextInt(k), b = random.nextInt(k - 1);
            if (b >= a) b++;
            out[i] = ordered ? new int[] {name[Math.min(a, b)], name[Math.max(a, b)]} : new int[] {name[a], name[b]};
        }
        return out;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("put")) allCells = true;
        int[][] one = {{1, 2}};
        refuse(1, one, one);
        refuse(401, one, one);
        refuse(2, new int[0][], one);
        refuse(2, one, new int[0][]);
        refuse(2, one, new int[][] {{1, 3}});
        refuse(2, new int[][] {{2, 2}}, one);
        if (problem(2, one, one, true, new int[][] {{2, 0}, {0, 1}}) == null) throw new IllegalStateException("the checker is too kind");
        if (problem(2, one, one, true, new int[][] {{1, 0}, {0, 0}}) == null) throw new IllegalStateException("the checker is too kind");
        if (problem(2, one, one, true, new int[][] {{1, 2}, {0, 0}}) == null) throw new IllegalStateException("the checker is too kind");

        // Examples, dry runs and edge cases on the page
        check(3, new int[][] {{1, 2}, {3, 2}}, new int[][] {{2, 1}, {3, 2}}, true);
        check(3, new int[][] {{1, 2}, {2, 3}, {3, 1}, {2, 3}}, new int[][] {{2, 1}}, false);
        check(2, one, one, true);
        check(2, one, new int[][] {{2, 1}}, true);
        check(2, new int[][] {{1, 2}, {2, 1}}, one, false);
        check(2, one, new int[][] {{1, 2}, {2, 1}}, false);
        check(2, new int[][] {{1, 2}, {1, 2}}, one, true);
        check(4, new int[][] {{4, 3}}, new int[][] {{2, 1}}, true);
        check(3, new int[][] {{1, 2}, {2, 1}}, new int[][] {{1, 3}}, false);

        Random random = new Random(34);
        for (int t = 0; t < 1500; t++) {
            int k = 2 + random.nextInt(allCells ? 2 : 7);
            int[][] rows = random(k, 1 + random.nextInt(2 * k), random.nextInt(4) > 0, random);
            int[][] cols = random(k, 1 + random.nextInt(2 * k), random.nextInt(4) > 0, random);
            check(k, rows, cols, possible(k, rows) && possible(k, cols));
        }

        // Largest sizes: random conditions, a full chain, and a cycle through all 400 numbers
        int k = 400;
        int[][] rows = random(k, 10_000, true, random), cols = random(k, 10_000, true, random);
        check(k, rows, cols, true);
        int[][] chain = new int[k - 1][], circle = new int[k][];
        for (int i = 1; i < k; i++) chain[i - 1] = circle[i - 1] = new int[] {i + 1, i};
        circle[k - 1] = new int[] {1, k};
        check(k, chain, cols, true);
        check(k, chain, circle, false);
        check(k, circle, chain, false);
        int[][] same = new int[10_000][];
        Arrays.fill(same, new int[] {400, 1});
        check(k, same, same, true);
        System.out.println("PASS " + cases + " cases");
    }
}
