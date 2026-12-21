import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Spiral Matrix page (run by `npm run problems:verify`).
 * The reference does not walk the spiral: it gives every cell a sort key (its ring, then its
 * clockwise position inside that ring, from a formula) and sorts the cells by that key.
 * The largest input is 10 x 10, so the slowest rung (peel and rotate) needs no special handling.
 */
class Tests {
    static int cases = 0;

    public static void main(String[] args) {
        // Examples and dry-run inputs used on the page
        check(new int[][] {{1, 2, 3}, {4, 5, 6}, {7, 8, 9}}, 1, 2, 3, 6, 9, 8, 7, 4, 5);
        check(new int[][] {{1, 2, 3, 4}, {5, 6, 7, 8}, {9, 10, 11, 12}}, 1, 2, 3, 4, 8, 12, 11, 10, 9, 5, 6, 7);

        // Edge cases listed in section 3 and traced in section 7
        check(new int[][] {{7}}, 7);
        check(new int[][] {{1, 2, 3}}, 1, 2, 3);
        check(new int[][] {{1}, {2}, {3}}, 1, 2, 3);
        check(new int[][] {{1, 2, 3}, {4, 5, 6}, {7, 8, 9}, {10, 11, 12}}, 1, 2, 3, 6, 9, 12, 11, 10, 7, 4, 5, 8);
        check(new int[][] {{1, 2}, {3, 4}}, 1, 2, 4, 3);
        check(new int[][] {{-100, 100}, {100, -100}}, -100, 100, -100, 100);   // value limits, repeats

        // Every shape the constraints allow, with distinct values so any misplaced cell shows
        for (int m = 1; m <= 10; m++) {
            for (int n = 1; n <= 10; n++) {
                int[][] a = new int[m][n];
                for (int i = 0; i < m * n; i++) {
                    a[i / n][i % n] = i - 50;
                }
                check(a);
            }
        }

        // Random shapes and values, repeats included
        Random random = new Random(20261211L);
        for (int t = 0; t < 2000; t++) {
            int[][] a = new int[1 + random.nextInt(10)][1 + random.nextInt(10)];
            int spread = random.nextBoolean() ? 100 : 2;
            for (int[] row : a) {
                for (int c = 0; c < row.length; c++) {
                    row[c] = random.nextInt(2 * spread + 1) - spread;
                }
            }
            check(a);
        }

        System.out.println("PASS " + cases + " cases");
    }

    static List<Integer> reference(int[][] a) {
        int m = a.length;
        int n = a[0].length;
        List<int[]> cells = new ArrayList<>();                    // {ring, place in ring, value}
        for (int r = 0; r < m; r++) {
            for (int c = 0; c < n; c++) {
                int ring = Math.min(Math.min(r, c), Math.min(m - 1 - r, n - 1 - c));
                int height = m - 1 - 2 * ring;
                int width = n - 1 - 2 * ring;
                int y = r - ring;
                int x = c - ring;
                int place;
                if (y == 0) {
                    place = x;
                } else if (x == width) {
                    place = width + y;
                } else if (y == height) {
                    place = width + height + (width - x);
                } else {
                    place = 2 * width + height + (height - y);
                }
                cells.add(new int[] {ring, place, a[r][c]});
            }
        }
        cells.sort(Comparator.<int[]>comparingInt(cell -> cell[0]).thenComparingInt(cell -> cell[1]));
        List<Integer> out = new ArrayList<>();
        for (int[] cell : cells) {
            out.add(cell[2]);
        }
        return out;
    }

    static void check(int[][] matrix, Integer... stated) {
        String label = Arrays.deepToString(matrix);
        // Guard against a wrong test: 1 <= m, n <= 10, equal row lengths, values in [-100, 100].
        if (matrix.length < 1 || matrix.length > 10) {
            throw new IllegalStateException(label + ": bad test case, m out of range");
        }
        for (int[] row : matrix) {
            if (row.length < 1 || row.length > 10 || row.length != matrix[0].length) {
                throw new IllegalStateException(label + ": bad test case, row length");
            }
            for (int v : row) {
                if (v < -100 || v > 100) {
                    throw new IllegalStateException(label + ": bad test case, value out of range");
                }
            }
        }
        List<Integer> expected = reference(matrix);
        if (stated.length > 0 && !expected.equals(Arrays.asList(stated))) {
            throw new IllegalStateException(label + ": the answer written on the page is wrong");
        }
        List<Integer> got = new Solution().spiralOrder(matrix);
        if (!expected.equals(got)) {
            throw new AssertionError(label + ": expected " + expected + ", got " + got);
        }
        if (!label.equals(Arrays.deepToString(matrix))) {
            throw new AssertionError(label + ": the input was modified");
        }
        cases++;
    }
}
