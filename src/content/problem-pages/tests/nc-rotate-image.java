import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Rotate Image page (run by `npm run problems:verify`).
 * rotate returns nothing, so each check inspects the matrix the method was given.
 * Two independent references: reading each column from bottom to top gives the rows of the answer;
 * and coordinates measured from the centre turn (x, y) into (y, -x). Rotating four times must also
 * give the original back. The slowest approach moves each ring one step at a time, O(n^3), which is
 * 5,320 writes at the largest n (20), so every approach runs the same cases.
 */
class Tests {
    static int cases = 0;

    public static void main(String[] args) {
        // Examples and dry-run inputs used on the page
        check(new int[][] {{1, 2, 3}, {4, 5, 6}, {7, 8, 9}}, new int[][] {{7, 4, 1}, {8, 5, 2}, {9, 6, 3}});
        check(new int[][] {{1, 2, 3, 4}, {5, 6, 7, 8}, {9, 10, 11, 12}, {13, 14, 15, 16}},
              new int[][] {{13, 9, 5, 1}, {14, 10, 6, 2}, {15, 11, 7, 3}, {16, 12, 8, 4}});
        check(new int[][] {{5, 1, 9, 11}, {2, 4, 8, 10}, {13, 3, 6, 7}, {15, 14, 12, 16}},
              new int[][] {{15, 13, 2, 5}, {14, 3, 4, 1}, {12, 6, 8, 9}, {16, 7, 10, 11}});

        // Edge cases listed in section 3 and traced in section 7
        check(new int[][] {{5}}, new int[][] {{5}});
        check(new int[][] {{1, 2}, {3, 4}}, new int[][] {{3, 1}, {4, 2}});
        check(new int[][] {{-1000, 1000}, {0, -1000}}, new int[][] {{0, -1000}, {-1000, 1000}});
        check(new int[][] {{7, 7}, {7, 7}}, new int[][] {{7, 7}, {7, 7}});

        // Every size the statement allows, distinct values so that any misplacement shows
        for (int n = 1; n <= 20; n++) {
            int[][] a = new int[n][n];
            for (int k = 0; k < n * n; k++) {
                a[k / n][k % n] = k - 200;
            }
            check(a, null);
        }

        // Random sizes and values, limits included
        Random random = new Random(20261222L);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(20);
            int[][] a = new int[n][n];
            for (int[] row : a) {
                for (int c = 0; c < n; c++) {
                    row[c] = random.nextInt(2001) - 1000;
                }
            }
            check(a, null);
        }

        System.out.println("PASS " + cases + " cases");
    }

    static int[][] copy(int[][] a) {
        int[][] b = new int[a.length][];
        for (int r = 0; r < a.length; r++) {
            b[r] = a[r].clone();
        }
        return b;
    }

    /** Row i of the answer is column i of the input, read from bottom to top. */
    static int[][] columnReference(int[][] a) {
        int n = a.length;
        int[][] out = new int[n][n];
        for (int i = 0; i < n; i++) {
            int at = 0;
            for (int r = n - 1; r >= 0; r--) {
                out[i][at++] = a[r][i];
            }
        }
        return out;
    }

    /** Geometry: x to the right, y up, origin in the centre (doubled, to stay in integers). */
    static int[][] centreReference(int[][] a) {
        int n = a.length;
        int[][] out = new int[n][n];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                int x = 2 * c - (n - 1);
                int y = (n - 1) - 2 * r;
                int newX = y;
                int newY = -x;
                out[((n - 1) - newY) / 2][(newX + (n - 1)) / 2] = a[r][c];
            }
        }
        return out;
    }

    static void check(int[][] matrix, int[][] stated) {
        int n = matrix.length;
        String label = "n=" + n;
        // Guard against a wrong test: 1 <= n <= 20, square, values between -1000 and 1000.
        if (n < 1 || n > 20) {
            throw new IllegalStateException(label + ": bad test case, n out of range");
        }
        for (int[] row : matrix) {
            if (row.length != n) {
                throw new IllegalStateException(label + ": bad test case, not square");
            }
            for (int v : row) {
                if (v < -1000 || v > 1000) {
                    throw new IllegalStateException(label + ": bad test case, value out of range");
                }
            }
        }
        int[][] expected = columnReference(matrix);
        if (!Arrays.deepEquals(expected, centreReference(matrix))) {
            throw new IllegalStateException(label + ": the two references disagree");
        }
        if (stated != null && !Arrays.deepEquals(expected, stated)) {
            throw new IllegalStateException(label + ": the answer written on the page is wrong");
        }
        int[][] given = copy(matrix);
        new Solution().rotate(given);                        // must change this very matrix
        if (!Arrays.deepEquals(expected, given)) {
            throw new AssertionError(label + ": input " + Arrays.deepToString(matrix) + " got " + Arrays.deepToString(given));
        }
        for (int turn = 0; turn < 3; turn++) {
            new Solution().rotate(given);
        }
        if (!Arrays.deepEquals(matrix, given)) {
            throw new AssertionError(label + ": four rotations do not give the input back");
        }
        cases++;
    }
}
