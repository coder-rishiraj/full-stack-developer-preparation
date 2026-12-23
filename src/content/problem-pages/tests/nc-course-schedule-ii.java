import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Course Schedule II page (run by `npm run problems:verify`).
 * Any valid order is accepted: the checker wants every course once, and b before a for each pair [a, b].
 * If no order exists, the answer must be an empty array (not null, and not half an order).
 * Whether an order exists comes from Floyd-Warshall for small inputs, and from the construction for large ones.
 * Slow rung: term by term reads all pairs once per term. The long chain has 2,000 terms but only 1,999
 * pairs, and the inputs with millions of pairs have few terms, so it needs no smaller cases.
 */
class Tests {
    static int cases = 0;

    /** reach[a][b]: a comes somewhere before b, if pair {x, y} means "y comes before x". Floyd-Warshall. */
    static boolean[][] closure(int n, int[][] pairs) {
        boolean[][] reach = new boolean[n][n];
        for (int[] p : pairs) reach[p[1]][p[0]] = true;
        for (int k = 0; k < n; k++) {
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) reach[i][j] |= reach[i][k] && reach[k][j];
            }
        }
        return reach;
    }

    static boolean cyclic(int n, int[][] pairs) {
        boolean[][] reach = closure(n, pairs);
        for (int v = 0; v < n; v++) if (reach[v][v]) return true;
        return false;
    }

    static int[] p(int a, int b) {
        return new int[] {a, b};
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

    static String text(int n, int[][] pairs) {
        String s = Arrays.deepToString(pairs);
        return n + " " + (s.length() > 300 ? s.substring(0, 300) + "..." : s) + ": ";
    }

    static void validate(int n, int[][] pairs) {
        if (n < 1 || n > 2_000) throw new IllegalStateException("bad n: " + n);
        if (pairs.length > n * (n - 1)) throw new IllegalStateException("too many pairs");
        boolean[][] given = new boolean[n][n];
        for (int[] p : pairs) {
            if (p.length != 2 || p[0] < 0 || p[0] >= n || p[1] < 0 || p[1] >= n) throw new IllegalStateException("bad pair");
            if (p[0] == p[1]) throw new IllegalStateException("a course that needs itself");
            if (given[p[0]][p[1]]) throw new IllegalStateException("pair given twice");
            given[p[0]][p[1]] = true;
        }
    }

    static void check(int n, int[][] pairs, boolean possible) {
        validate(n, pairs);
        if (n <= 60 && cyclic(n, pairs) == possible) throw new IllegalStateException("the test is wrong");
        long before = sum(pairs);
        int[] got = new Solution().findOrder(n, pairs);
        if (sum(pairs) != before) throw new AssertionError("the pairs were changed");
        if (got == null) throw new AssertionError(text(n, pairs) + "null");
        String shown = text(n, pairs) + (n <= 60 ? Arrays.toString(got) : "") + " ";
        if (!possible) {
            if (got.length != 0) throw new AssertionError(shown + "expected an empty array");
        } else {
            if (got.length != n) throw new AssertionError(shown + "expected " + n + " courses");
            int[] place = new int[n];
            Arrays.fill(place, -1);
            for (int i = 0; i < n; i++) {
                if (got[i] < 0 || got[i] >= n || place[got[i]] != -1) throw new AssertionError(shown + "bad or repeated course");
                place[got[i]] = i;
            }
            for (int[] p : pairs) if (place[p[1]] >= place[p[0]]) throw new AssertionError(shown + p[1] + " is not before " + p[0]);
        }
        cases++;
    }

    static long sum(int[][] pairs) {
        long s = 0;
        for (int[] p : pairs) s = s * 31 + p[0] * 2_001L + p[1];
        return s;
    }

    static void check(int n, boolean possible, int[]... pairs) {
        check(n, pairs, possible);
    }

    static void refuse(int n, boolean possible, int[]... pairs) {
        try {
            check(n, possible, pairs);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        refuse(0, true);
        refuse(2, true, p(0, 2));
        refuse(2, false, p(1, 1));
        refuse(3, true, p(0, 1), p(0, 1));
        refuse(2, true, p(0, 1), p(1, 0));       // impossible, but the test would claim it is possible

        // Examples, dry runs and edge cases on the page
        check(2, true, p(1, 0));
        check(4, true, p(1, 0), p(2, 0), p(3, 1), p(3, 2));
        check(1, true);
        check(6, true, p(1, 4), p(2, 4), p(0, 1), p(0, 2), p(3, 0), p(3, 5));
        check(4, false, p(1, 0), p(2, 1), p(1, 2), p(3, 2));
        check(3, true);
        check(2, false, p(1, 0), p(0, 1));
        check(5, true, p(0, 1), p(1, 2), p(2, 3), p(3, 4));
        check(4, true, p(3, 1));

        Random random = new Random(34);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(8);
            int[] label = shuffled(n, random);
            List<int[]> all = new ArrayList<>();
            for (int a = 0; a < n; a++) {
                for (int b = 0; b < n; b++) {
                    if (a < b || t % 2 == 0 && a > b) all.add(p(label[a], label[b]));
                }
            }
            Collections.shuffle(all, random);
            int m = random.nextInt(Math.min(all.size(), t % 2 == 0 ? n + 2 : 40) + 1);
            int[][] pairs = all.subList(0, m).toArray(new int[0][]);
            check(n, pairs, !cyclic(n, pairs));
        }

        int n = 2_000;
        int[][] line = new int[n - 1][], back = new int[n - 1][], ring = new int[n][];
        for (int i = 1; i < n; i++) {
            line[i - 1] = ring[i - 1] = p(i - 1, i);
            back[i - 1] = p(i, i - 1);
        }
        ring[n - 1] = p(n - 1, 0);
        check(n, line, true);
        check(n, back, true);
        check(n, ring, false);
        // The first 1,000 courses are needed for each of the other 1,000: a million pairs, two terms
        int[][] halves = new int[1_000_000][];
        for (int i = 0; i < halves.length; i++) halves[i] = p(1_000 + i / 1_000, i % 1_000);
        check(n, halves, true);
        // The most pairs the statement allows: every course needs every other one
        int[][] all = new int[n * (n - 1)][];
        int k = 0;
        for (int a = 0; a < n; a++) {
            for (int b = 0; b < n; b++) if (a != b) all[k++] = p(a, b);
        }
        check(n, all, false);
        System.out.println("PASS " + cases + " cases");
    }
}
