import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Course Schedule page (run by `npm run problems:verify`).
 * The expected answer comes from Floyd-Warshall for small inputs and from the construction for large ones.
 * Slow rung: following every chain (method "followChains") skips the inputs marked as having very many chains.
 */
class Tests {
    static int cases = 0;
    static boolean slow;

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
        if (pairs.length > 5_000) throw new IllegalStateException("too many pairs");
        List<Integer> keys = new ArrayList<>();
        for (int[] p : pairs) {
            if (p.length != 2 || p[0] < 0 || p[0] >= n || p[1] < 0 || p[1] >= n) throw new IllegalStateException("bad pair");
            keys.add(p[0] * n + p[1]);
        }
        Collections.sort(keys);
        for (int i = 1; i < keys.size(); i++) if (keys.get(i).equals(keys.get(i - 1))) throw new IllegalStateException("pair given twice");
    }

    static void check(int n, int[][] pairs, boolean want, boolean manyChains) {
        validate(n, pairs);
        if (n <= 60 && cyclic(n, pairs) == want) throw new IllegalStateException("the test is wrong");
        if (slow && manyChains) return;
        int[][] given = new int[pairs.length][];
        for (int i = 0; i < given.length; i++) given[i] = pairs[i].clone();
        boolean got = new Solution().canFinish(n, given);
        if (got != want) throw new AssertionError(text(n, pairs) + "expected " + want + " but got " + got);
        if (!Arrays.deepEquals(given, pairs)) throw new AssertionError("the pairs were changed");
        cases++;
    }

    static void check(int n, boolean want, int[]... pairs) {
        check(n, pairs, want, false);
    }

    static void refuse(int n, boolean want, int[]... pairs) {
        try {
            check(n, want, pairs);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("followChains")) slow = true;
        refuse(0, true);
        refuse(2, true, p(0, 2));
        refuse(2, true, p(0, 1), p(0, 1));
        refuse(2, true, p(0, 1), p(1, 0));       // impossible, but the test would claim it is possible

        // Examples, dry runs and edge cases on the page
        check(2, true, p(1, 0));
        check(2, false, p(1, 0), p(0, 1));
        check(5, true, p(0, 1), p(0, 2), p(1, 3), p(2, 3), p(3, 4));
        check(5, false, p(0, 1), p(0, 2), p(1, 3), p(2, 3), p(3, 4), p(4, 2));
        check(1, true);
        check(3, true);
        check(1, false, p(0, 0));
        check(3, true, p(0, 1), p(0, 2), p(1, 2));
        check(4, false, p(0, 1), p(2, 3), p(3, 2));
        check(4, true, p(0, 1), p(2, 3));

        Random random = new Random(33);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(8);
            int[] label = shuffled(n, random);
            List<int[]> all = new ArrayList<>();
            for (int a = 0; a < n; a++) {
                for (int b = 0; b < n; b++) {
                    if (t % 2 == 0 || a < b) all.add(p(label[a], label[b]));
                }
            }
            Collections.shuffle(all, random);
            int m = random.nextInt(Math.min(all.size(), t % 2 == 0 ? n + 2 : 40) + 1);
            int[][] pairs = all.subList(0, m).toArray(new int[0][]);
            check(n, pairs, !cyclic(n, pairs), false);
        }

        // The deepest chain: 2,000 courses in a line, in both directions, and closed to a ring
        int n = 2_000;
        int[][] line = new int[n - 1][], back = new int[n - 1][], ring = new int[n][];
        for (int i = 1; i < n; i++) {
            line[i - 1] = ring[i - 1] = p(i - 1, i);
            back[i - 1] = p(i, i - 1);
        }
        ring[n - 1] = p(n - 1, 0);
        check(n, line, true, false);
        check(n, back, true, false);
        check(n, ring, false, false);
        // Diamonds in a row: 2^k chains. 10 of them for everybody, 666 of them for the fast solutions
        for (int k : new int[] {10, 666}) {
            int[][] pairs = new int[4 * k][];
            for (int i = 0; i < k; i++) {
                pairs[4 * i] = p(3 * i, 3 * i + 1);
                pairs[4 * i + 1] = p(3 * i, 3 * i + 2);
                pairs[4 * i + 2] = p(3 * i + 1, 3 * i + 3);
                pairs[4 * i + 3] = p(3 * i + 2, 3 * i + 3);
            }
            check(3 * k + 1, pairs, true, k > 10);
        }
        // 5,000 pairs without and with one that closes a circle
        int[] label = shuffled(n, random);
        int[][] many = new int[5_000][];
        int k = 0;
        for (int gap = 1; k < many.length; gap++) {
            for (int a = 0; a + gap < n && k < many.length; a++) many[k++] = p(label[a], label[a + gap]);
        }
        check(n, many, true, true);
        many[4_999] = p(label[n - 1], label[0]);
        check(n, many, false, true);
        System.out.println("PASS " + cases + " cases");
    }
}
