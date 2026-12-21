import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Transpose Matrix page (run by `npm run problems:verify`).
 * Reference: number the cells of the answer 0, 1, 2, ... in reading order; cell k of an n x m answer
 * is (k / m, k % m) and must hold matrix[k % m][k / m]. Every case is also transposed twice, which
 * must give the original back. Each call gets its own copy of the input, because the in-place
 * approach overwrites a square input (the statement does not forbid that).
 * Every approach is O(m * n) with m * n <= 10^5, so no case needs to be made smaller for a slow one.
 */
class Tests {
    static int cases = 0;

    public static void main(String[] args) {
        // Examples and dry-run inputs used on the page
        check(new int[][] {{4, 1, 7}, {2, 9, 5}}, new int[][] {{4, 2}, {1, 9}, {7, 5}});
        check(new int[][] {{3, 8}, {6, 1}}, new int[][] {{3, 6}, {8, 1}});
        check(new int[][] {{1, 2, 3}, {4, 5, 6}, {7, 8, 9}}, new int[][] {{1, 4, 7}, {2, 5, 8}, {3, 6, 9}});
        check(new int[][] {{1, 2, 3}, {4, 5, 6}}, new int[][] {{1, 4}, {2, 5}, {3, 6}});

        // Edge cases listed in section 3 and traced in section 7
        check(new int[][] {{5}}, new int[][] {{5}});
        check(new int[][] {{1, 2, 3}}, new int[][] {{1}, {2}, {3}});
        check(new int[][] {{1}, {2}, {3}}, new int[][] {{1, 2, 3}});
        check(new int[][] {{1, 2}, {3, 4}, {5, 6}}, new int[][] {{1, 3, 5}, {2, 4, 6}});
        check(new int[][] {{-1000000000, 1000000000}}, new int[][] {{-1000000000}, {1000000000}});

        // Every shape from 1 x 1 to 9 x 9, distinct values so that any misplacement shows
        for (int m = 1; m <= 9; m++) {
            for (int n = 1; n <= 9; n++) {
                check(numbered(m, n), null);
            }
        }

        // Shapes around the block size of the blocked approach (32)
        for (int m : new int[] {31, 32, 33, 64, 65}) {
            for (int n : new int[] {1, 31, 32, 33, 64, 65}) {
                check(numbered(m, n), null);
            }
        }

        // Constraint extremes: m or n = 1000, m * n = 10^5, and the largest square (316 x 316)
        check(numbered(1000, 100), null);
        check(numbered(100, 1000), null);
        check(numbered(1000, 1), null);
        check(numbered(1, 1000), null);
        check(numbered(316, 316), null);

        // Random shapes and values
        Random random = new Random(20261222L);
        for (int t = 0; t < 500; t++) {
            int m = 1 + random.nextInt(60);
            int n = random.nextInt(4) == 0 ? m : 1 + random.nextInt(60);
            int[][] matrix = new int[m][n];
            for (int[] row : matrix) {
                for (int c = 0; c < n; c++) {
                    row[c] = random.nextInt(2_000_000_001) - 1_000_000_000;
                }
            }
            check(matrix, null);
        }

        System.out.println("PASS " + cases + " cases");
    }

    static int[][] numbered(int m, int n) {
        int[][] a = new int[m][n];
        for (int k = 0; k < m * n; k++) {
            a[k / n][k % n] = k - 7;
        }
        return a;
    }

    static int[][] copy(int[][] a) {
        int[][] b = new int[a.length][];
        for (int r = 0; r < a.length; r++) {
            b[r] = a[r].clone();
        }
        return b;
    }

    static int[][] reference(int[][] matrix) {
        int m = matrix.length;
        int n = matrix[0].length;
        int[][] out = new int[n][m];
        for (int k = 0; k < m * n; k++) {
            out[k / m][k % m] = matrix[k % m][k / m];
        }
        return out;
    }

    static void check(int[][] matrix, int[][] stated) {
        int m = matrix.length;
        String label = m + "x" + (m == 0 ? 0 : matrix[0].length);
        // Guard against a wrong test: the statement's limits, and a rectangular input.
        if (m < 1 || m > 1000 || matrix[0].length < 1 || matrix[0].length > 1000 || m * matrix[0].length > 100000) {
            throw new IllegalStateException(label + ": bad test case, size out of range");
        }
        for (int[] row : matrix) {
            if (row.length != matrix[0].length) {
                throw new IllegalStateException(label + ": bad test case, not rectangular");
            }
            for (int v : row) {
                if (v < -1000000000 || v > 1000000000) {
                    throw new IllegalStateException(label + ": bad test case, value out of range");
                }
            }
        }
        int[][] expected = reference(matrix);
        if (stated != null && !Arrays.deepEquals(expected, stated)) {
            throw new IllegalStateException(label + ": the answer written on the page is wrong");
        }
        int[][] got = new Solution().transpose(copy(matrix));
        if (!Arrays.deepEquals(expected, got)) {
            String shown = Arrays.deepToString(got);
            throw new AssertionError(label + ": got " + (shown.length() > 200 ? shown.substring(0, 200) + "..." : shown));
        }
        int[][] back = new Solution().transpose(copy(got));
        if (!Arrays.deepEquals(matrix, back)) {
            throw new AssertionError(label + ": transposing twice does not give the input back");
        }
        cases++;
    }
}
