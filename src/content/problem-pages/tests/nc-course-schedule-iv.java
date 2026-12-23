import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Course Schedule IV page (run by `npm run problems:verify`).
 * The expected answers come from repeated squaring of the reachability matrix (path lengths 1, 2, 4, ...).
 * No rung needs smaller cases: even one search per query is about 5 * 10^7 steps at the largest size.
 */
class Tests {
    static int cases = 0;

    /** reach[a][b]: a comes before b. Joins two ways of any length until nothing new appears. */
    static boolean[][] brute(int n, int[][] pairs) {
        boolean[][] reach = new boolean[n][n];
        for (int[] p : pairs) reach[p[0]][p[1]] = true;
        boolean changed = true;
        while (changed) {
            changed = false;
            boolean[][] longer = new boolean[n][];
            for (int i = 0; i < n; i++) longer[i] = reach[i].clone();
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    for (int k = 0; k < n && !longer[i][j]; k++) {
                        if (reach[i][k] && reach[k][j]) longer[i][j] = changed = true;
                    }
                }
            }
            reach = longer;
        }
        return reach;
    }

    static void validate(int n, int[][] pairs, int[][] queries) {
        if (n < 2 || n > 100) throw new IllegalStateException("bad n: " + n);
        if (pairs.length > n * (n - 1) / 2) throw new IllegalStateException("too many pairs");
        if (queries.length < 1 || queries.length > 10_000) throw new IllegalStateException("bad number of queries");
        boolean[][] given = new boolean[n][n];
        for (int[] p : pairs) {
            range(n, p);
            if (given[p[0]][p[1]]) throw new IllegalStateException("pair given twice");
            given[p[0]][p[1]] = true;
        }
        for (int[] q : queries) range(n, q);
        boolean[][] reach = brute(n, pairs);
        for (int v = 0; v < n; v++) if (reach[v][v]) throw new IllegalStateException("the prerequisites have a cycle");
    }

    static void range(int n, int[] p) {
        if (p.length != 2 || p[0] < 0 || p[0] >= n || p[1] < 0 || p[1] >= n || p[0] == p[1]) throw new IllegalStateException("bad pair");
    }

    static int[][] copy(int[][] a) {
        int[][] c = new int[a.length][];
        for (int i = 0; i < a.length; i++) c[i] = a[i].clone();
        return c;
    }

    static void check(int n, int[][] pairs, int[][] queries) {
        validate(n, pairs, queries);
        boolean[][] reach = brute(n, pairs);
        List<Boolean> want = new ArrayList<>();
        for (int[] q : queries) want.add(reach[q[0]][q[1]]);
        int[][] p = copy(pairs), q = copy(queries);
        List<Boolean> got = new Solution().checkIfPrerequisite(n, p, q);
        if (!want.equals(got)) {
            if (pairs.length > 60) throw new AssertionError("wrong answer for n = " + n + " with " + pairs.length + " pairs");
            throw new AssertionError(n + " " + Arrays.deepToString(pairs) + " " + Arrays.deepToString(queries) + ": expected " + want + " but got " + got);
        }
        if (!Arrays.deepEquals(p, pairs) || !Arrays.deepEquals(q, queries)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void refuse(int n, int[][] pairs, int[][] queries) {
        try {
            check(n, pairs, queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] allQueries(int n) {
        List<int[]> queries = new ArrayList<>();
        for (int a = 0; a < n; a++) {
            for (int b = 0; b < n; b++) if (a != b) queries.add(new int[] {a, b});
        }
        return queries.toArray(new int[0][]);
    }

    public static void main(String[] args) {
        int[][] ask = {{0, 1}};
        refuse(1, new int[0][], ask);
        refuse(3, new int[][] {{0, 1}, {1, 2}, {2, 0}}, ask);
        refuse(3, new int[][] {{0, 1}, {0, 1}}, ask);
        refuse(2, new int[][] {{0, 1}}, new int[0][]);
        refuse(2, new int[][] {{0, 1}}, new int[][] {{1, 1}});

        // Examples, dry runs and edge cases on the page
        check(2, new int[][] {{1, 0}}, new int[][] {{0, 1}, {1, 0}});
        check(2, new int[0][], new int[][] {{1, 0}, {0, 1}});
        check(3, new int[][] {{1, 2}, {1, 0}, {2, 0}}, new int[][] {{1, 0}, {1, 2}});
        check(6, new int[][] {{4, 1}, {4, 2}, {1, 0}, {2, 0}, {0, 3}}, new int[][] {{4, 3}, {1, 2}, {3, 4}, {2, 3}, {5, 0}});
        check(6, new int[][] {{4, 1}, {4, 2}, {1, 0}, {2, 0}, {0, 3}}, allQueries(6));
        check(4, new int[][] {{3, 2}, {2, 1}, {1, 0}}, new int[][] {{3, 0}, {0, 3}});
        check(4, new int[][] {{0, 1}, {2, 3}}, new int[][] {{0, 3}, {0, 1}, {2, 1}});
        check(3, new int[][] {{0, 1}, {1, 2}}, new int[][] {{0, 2}, {0, 2}, {2, 0}});

        Random random = new Random(35);
        for (int t = 0; t < 1200; t++) {
            int n = 2 + random.nextInt(t % 100 == 0 ? 99 : 8);
            int[] label = shuffled(n, random);
            List<int[]> all = new ArrayList<>();
            for (int a = 0; a < n; a++) {
                for (int b = a + 1; b < n; b++) all.add(new int[] {label[a], label[b]});
            }
            Collections.shuffle(all, random);
            int m = random.nextInt(Math.min(all.size(), t % 3 == 0 ? all.size() : 2 * n) + 1);
            check(n, all.subList(0, m).toArray(new int[0][]), allQueries(n));
        }

        // 100 courses: sizes around one 64-bit word, a chain in both directions, and every possible pair
        for (int n : new int[] {63, 64, 65, 100}) {
            int[][] line = new int[n - 1][], back = new int[n - 1][], full = new int[n * (n - 1) / 2][];
            int k = 0;
            for (int i = 1; i < n; i++) {
                line[i - 1] = new int[] {i - 1, i};
                back[i - 1] = new int[] {i, i - 1};
                for (int j = 0; j < i; j++) full[k++] = new int[] {i, j};
            }
            check(n, line, allQueries(n));
            check(n, back, allQueries(n));
            check(n, full, allQueries(n));
        }
        // 10,000 queries
        int[][] line = new int[99][], queries = new int[10_000][];
        for (int i = 0; i < 99; i++) line[i] = new int[] {i, i + 1};
        for (int i = 0; i < queries.length; i++) queries[i] = i % 2 == 0 ? new int[] {0, 99} : new int[] {99, 0};
        check(100, line, queries);
        System.out.println("PASS " + cases + " cases");
    }

    static int[] shuffled(int n, Random random) {
        int[] label = new int[n];
        for (int i = 0; i < n; i++) {
            int j = random.nextInt(i + 1);
            label[i] = label[j];
            label[j] = i;
        }
        return label;
    }
}
