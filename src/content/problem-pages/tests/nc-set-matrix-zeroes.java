import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Set Matrix Zeroes page (run by `npm run problems:verify`).
 * setZeroes returns nothing, so each check inspects the matrix the method was given.
 * The reference decides each cell from the definition: scan its row and its column in the input.
 * The slow rungs meet their worst cases at the full 200 x 200 size: all zeros for the full copy
 * (16 million writes), and 1, 2, 3, ... for the marker search (about 800 million comparisons,
 * about 0.15 s when measured). Only three matrices are of that kind, so every block finishes quickly.
 */
class Tests {
    static final int MIN = Integer.MIN_VALUE;
    static final int MAX = Integer.MAX_VALUE;
    static int cases = 0;

    public static void main(String[] args) {
        // Examples and dry-run inputs used on the page
        check(new int[][] {{1, 1, 1}, {1, 0, 1}, {1, 1, 1}}, new int[][] {{1, 0, 1}, {0, 0, 0}, {1, 0, 1}});
        check(new int[][] {{0, 1, 2, 0}, {3, 4, 5, 2}, {1, 3, 1, 5}},
              new int[][] {{0, 0, 0, 0}, {0, 4, 5, 0}, {0, 3, 1, 0}});
        check(new int[][] {{1, 2, 0, 4}, {5, 6, 7, 8}, {9, 0, 11, 12}},
              new int[][] {{0, 0, 0, 0}, {5, 0, 0, 8}, {0, 0, 0, 0}});

        // Edge cases listed in section 3 and traced in section 7
        check(new int[][] {{0}}, new int[][] {{0}});
        check(new int[][] {{5}}, new int[][] {{5}});
        check(new int[][] {{1, 0, 3}}, new int[][] {{0, 0, 0}});
        check(new int[][] {{1}, {0}, {3}}, new int[][] {{0}, {0}, {0}});
        check(new int[][] {{1, 0}, {1, 1}}, new int[][] {{0, 0}, {1, 0}});
        check(new int[][] {{1, 1}, {0, 1}}, new int[][] {{0, 1}, {0, 0}});
        check(new int[][] {{0, 1}, {1, 1}}, new int[][] {{0, 0}, {0, 1}});
        check(new int[][] {{1, 2}, {3, 4}}, new int[][] {{1, 2}, {3, 4}});
        check(new int[][] {{0, 0}, {0, 0}}, new int[][] {{0, 0}, {0, 0}});
        check(new int[][] {{MIN, 1}, {MAX, 0}}, new int[][] {{MIN, 0}, {0, 0}});

        // Inputs that break a fixed marker value
        check(new int[][] {{-1, 5}, {7, 8}}, new int[][] {{-1, 5}, {7, 8}});
        check(new int[][] {{MIN, 1}, {1, 1}}, new int[][] {{MIN, 1}, {1, 1}});
        check(new int[][] {{MAX, MIN, -1}, {1, 2, 3}}, new int[][] {{MAX, MIN, -1}, {1, 2, 3}});

        // Every 0/1 matrix of every shape up to 3 x 4: all placements of zeros
        for (int m = 1; m <= 3; m++) {
            for (int n = 1; n <= 4; n++) {
                for (int mask = 0; mask < 1 << (m * n); mask++) {
                    int[][] a = new int[m][n];
                    for (int i = 0; i < m * n; i++) {
                        a[i / n][i % n] = mask >> i & 1;
                    }
                    check(a, null);
                }
            }
        }

        // Constraint extremes: 200 x 200, 1 x 200, 200 x 1
        check(new int[200][200], null);                          // all zeros
        int[][] counting = filled(200, 200);                     // 1..40000: no value is free below 40001
        check(counting, null);
        counting[199][199] = 0;
        check(counting, null);
        int[][] firstRow = filled(200, 200);
        firstRow[0][199] = 0;
        check(firstRow, null);
        int[][] wide = filled(1, 200);
        check(wide, null);
        wide[0][199] = 0;
        check(wide, null);
        int[][] tall = filled(200, 1);
        check(tall, null);
        tall[199][0] = 0;
        check(tall, null);

        // Random matrices: few or many zeros, small values, any int, and the extremes
        Random random = new Random(20261212L);
        for (int t = 0; t < 3000; t++) {
            int limit = t < 2900 ? 8 : 60;
            int[][] a = new int[1 + random.nextInt(limit)][1 + random.nextInt(limit)];
            int zeroOneIn = 2 + random.nextInt(40);
            for (int[] row : a) {
                for (int c = 0; c < row.length; c++) {
                    if (random.nextInt(zeroOneIn) == 0) {
                        row[c] = 0;
                    } else {
                        switch (random.nextInt(4)) {
                            case 0: row[c] = random.nextInt(); break;
                            case 1: row[c] = random.nextBoolean() ? MIN : MAX; break;
                            case 2: row[c] = -1 - random.nextInt(3); break;
                            default: row[c] = 1 + random.nextInt(10); break;
                        }
                    }
                }
            }
            check(a, null);
        }

        System.out.println("PASS " + cases + " cases");
    }

    /** 1, 2, 3, ... in reading order. */
    static int[][] filled(int m, int n) {
        int[][] a = new int[m][n];
        for (int i = 0; i < m * n; i++) {
            a[i / n][i % n] = i + 1;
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

    /** Straight from the definition: a cell is cleared when its row or its column holds a 0. */
    static int[][] reference(int[][] a) {
        int[][] out = copy(a);
        for (int r = 0; r < a.length; r++) {
            for (int c = 0; c < a[0].length; c++) {
                for (int j = 0; j < a[0].length; j++) {
                    if (a[r][j] == 0) out[r][c] = 0;
                }
                for (int[] row : a) {
                    if (row[c] == 0) out[r][c] = 0;
                }
            }
        }
        return out;
    }

    static void check(int[][] matrix, int[][] stated) {
        // Guard against a wrong test: 1 <= m, n <= 200 and equal row lengths.
        if (matrix.length < 1 || matrix.length > 200) {
            throw new IllegalStateException("bad test case, m = " + matrix.length);
        }
        for (int[] row : matrix) {
            if (row.length < 1 || row.length > 200 || row.length != matrix[0].length) {
                throw new IllegalStateException("bad test case, row length " + row.length);
            }
        }
        String label = matrix.length + " x " + matrix[0].length
                + (matrix.length * matrix[0].length <= 40 ? " " + Arrays.deepToString(matrix) : "");
        int[][] expected = reference(matrix);
        if (stated != null && !Arrays.deepEquals(expected, stated)) {
            throw new IllegalStateException(label + ": the answer written on the page is wrong");
        }
        int[][] given = copy(matrix);
        new Solution().setZeroes(given);                         // must change this very matrix
        if (!Arrays.deepEquals(expected, given)) {
            throw new AssertionError(label + ": wrong result"
                    + (matrix.length * matrix[0].length <= 40 ? " " + Arrays.deepToString(given) : ""));
        }
        cases++;
    }
}
