import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Nearest Campsites II page (run by `npm run problems:verify`).
 * Expected values: all pairs for small inputs, a flood over the grid when all coordinates are at most 1,000,
 * a formula for the built inputs, and a scan in the order of y for large random ones.
 * Slow rungs: the program with the method "nearest" gets inputs with at most 25 million pairs. The ones with
 * "searchRings" (cells) and "search" (k-d tree) have the same limit only on the inputs that are built against them.
 */
class Tests {
    static final int MAX = 1_000_000;
    static int cases = 0;
    static boolean allPairs = false, weak = false;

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

    static int distance(int[] a, int[] b) {
        return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]);
    }

    static int[] brute(int[][] reserved, int[][] free) {
        int[] want = new int[free.length];
        for (int k = 0; k < free.length; k++) {
            want[k] = Integer.MAX_VALUE;
            for (int[] r : reserved) want[k] = Math.min(want[k], distance(r, free[k]));
        }
        return want;
    }

    /** Starts at all reserved campsites at once and walks over the grid, square by square. */
    static int[] flood(int[][] reserved, int[][] free, int side) {
        int[][] d = new int[side + 2][side + 2];
        for (int[] row : d) Arrays.fill(row, -1);
        int[] queue = new int[side * side];
        int head = 0, tail = 0;
        for (int[] r : reserved) {
            d[r[0]][r[1]] = 0;
            queue[tail++] = r[0] * 2000 + r[1];
        }
        while (head < tail) {
            int a = queue[head] / 2000, b = queue[head++] % 2000;
            for (int[] s : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int c = a + s[0], e = b + s[1];
                if (c < 1 || e < 1 || c > side || e > side || d[c][e] >= 0) continue;
                d[c][e] = d[a][b] + 1;
                queue[tail++] = c * 2000 + e;
            }
        }
        int[] want = new int[free.length];
        for (int k = 0; k < free.length; k++) want[k] = d[free[k][0]][free[k][1]];
        return want;
    }

    static int[] scanByY(int[][] reserved, int[][] free) {
        int[][] r = reserved.clone();
        Arrays.sort(r, Comparator.comparingInt(a -> a[1]));
        int[] want = new int[free.length];
        for (int k = 0; k < free.length; k++) {
            int lo = 0, hi = r.length, best = Integer.MAX_VALUE;
            while (lo < hi) {
                int mid = (lo + hi) / 2;
                if (r[mid][1] < free[k][1]) lo = mid + 1;
                else hi = mid;
            }
            for (int i = lo; i < r.length && r[i][1] - free[k][1] < best; i++) best = Math.min(best, distance(r[i], free[k]));
            for (int i = lo - 1; i >= 0 && free[k][1] - r[i][1] < best; i--) best = Math.min(best, distance(r[i], free[k]));
            want[k] = best;
        }
        return want;
    }

    /** known: the expected distances, or empty. hard: a bad case for the programs without a guarantee. */
    static void check(int[][] reserved, int[][] free, boolean hard, int... known) throws Exception {
        int n = reserved.length, m = free.length, side = 0;
        if (n < 1 || m < 1 || n > 100_000 || m > 100_000) throw new IllegalStateException("bad size: " + n + " " + m);
        HashSet<Long> seen = new HashSet<>();
        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int[][] list : new int[][][] {reserved, free}) {
            for (int[] s : list) {
                if (s.length != 2 || Math.min(s[0], s[1]) < 1 || Math.max(s[0], s[1]) > MAX) {
                    throw new IllegalStateException("bad campsite: " + Arrays.toString(s));
                }
                if (!seen.add(s[0] * 10_000_000L + s[1])) {
                    throw new IllegalStateException("square used twice: " + Arrays.toString(s));
                }
                side = Math.max(side, Math.max(s[0], s[1]));
                in.append(s[0]).append(' ').append(s[1]).append('\n');
            }
        }
        long pairs = (long) n * m;
        int[] want = pairs <= 1_000_000 ? brute(reserved, free) : side <= 1000 ? flood(reserved, free, side)
                : known.length > 0 ? known : scanByY(reserved, free);
        if (known.length > 0 && !Arrays.equals(want, known)) throw new IllegalStateException("bad expected values");
        if (pairs <= 1_000_000 && !Arrays.equals(want, scanByY(reserved, free))) throw new IllegalStateException("the reference is wrong");
        if (pairs > 25_000_000 && (allPairs || weak && hard)) return;
        compare(run(in.toString()).trim().split("\\s+"), want, n < 20 ? " for " + in : " for n = " + n);
        cases++;
    }

    static void compare(String[] got, int[] want, String where) {
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int k = 0; k < want.length; k++) {
            if (!got[k].equals("" + want[k])) {
                throw new AssertionError("answer " + (k + 1) + ": expected " + want[k] + " but got " + got[k] + where);
            }
        }
    }

    static void refuse(int[][] reserved, int[][] free) throws Exception {
        try {
            check(reserved, free, false);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void random(Random random, int n, int m, int width, int height) throws Exception {
        HashSet<Long> seen = new HashSet<>();
        int[][] all = new int[n + m][];
        for (int i = 0; i < n + m; ) {
            int x = 1 + random.nextInt(width), y = 1 + random.nextInt(height);
            if (seen.add(x * 10_000_000L + y)) all[i++] = new int[] {x, y};
        }
        check(Arrays.copyOf(all, n), Arrays.copyOfRange(all, n, n + m), false);
    }

    /** Free campsites near one corner, sorted so that their distances to the far side grow. */
    static int[][] corner(int m) {
        int[][] free = new int[m][];
        for (int k = 0; k < m; k++) free[k] = new int[] {1 + k % 317, 1 + k / 317};
        Arrays.sort(free, Comparator.comparingInt(a -> -a[0] - a[1]));
        return free;
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            String name = method.getName();
            if (name.equals("nearest")) allPairs = true;
            if (name.equals("searchRings") || name.equals("search")) weak = true;
        }
        refuse(new int[0][], new int[][] {{1, 1}});
        refuse(new int[][] {{1, 1}}, new int[][] {{1, 1}});
        refuse(new int[][] {{0, 1}}, new int[][] {{1, 1}});
        refuse(new int[][] {{MAX + 1, 1}}, new int[][] {{1, 1}});

        // Examples and edge cases of the page
        check(new int[][] {{1, 1}, {5, 2}, {2, 6}, {4, 7}}, new int[][] {{1, 3}, {7, 5}}, false, 2, 5);
        check(new int[][] {{4, 4}, {9, 8}}, new int[][] {{8, 9}, {2, 1}, {9, 2}, {3, 7}}, false, 2, 5, 6, 4);
        check(new int[][] {{3, 3}}, new int[][] {{3, 4}}, false, 1);
        check(new int[][] {{1, 1}}, new int[][] {{MAX, MAX}}, false, 2 * MAX - 2);
        check(new int[][] {{1, MAX}}, new int[][] {{MAX, 1}}, false, 2 * MAX - 2);
        check(new int[][] {{4, 9}, {4, 2}}, new int[][] {{4, 10}, {4, 5}, {4, 1}}, false, 1, 3, 1);
        check(new int[][] {{9, 6}, {2, 6}}, new int[][] {{5, 6}, {10, 6}, {1, 6}}, false, 3, 1, 1);
        check(new int[][] {{5, 5}}, new int[][] {{7, 7}, {5, 1}, {1, 5}, {5, 4}}, false, 4, 4, 4, 1);

        Random random = new Random(3307);
        for (int round = 0; round < 1500; round++) {
            int[] sizes = {5, 8, 30, 2000, round % 10 == 0 ? MAX : 100};
            random(random, 1 + random.nextInt(12), 1 + random.nextInt(12), sizes[random.nextInt(5)], sizes[random.nextInt(5)]);
        }
        for (int width : new int[] {40, 1000, MAX}) random(random, 700, 700, width, width);
        random(random, 800, 100, 1, 1000);
        random(random, 100, 800, 1000, 1);

        // Large inputs: a full grid, random, one reserved or one free campsite, and the bad cases of weak programs
        random(random, 100_000, 99_809, 447, 447);
        random(random, 100_000, 100_000, MAX, MAX);
        random(random, 1, 100_000, MAX, MAX);
        random(random, 100_000, 1, MAX, MAX);
        for (int n : new int[] {3000, 99_900}) {
            int[][] free = corner(n), slope = new int[n][], block = new int[n][], column = new int[n][], far = new int[n][];
            int[] slopeWant = new int[n], blockWant = new int[n], columnWant = new int[n];
            for (int i = 0; i < n; i++) {
                slope[i] = new int[] {500_001 + i, 900_000 - 2 * i};
                block[i] = new int[] {MAX - i % 300, MAX - i / 300};
                column[i] = new int[] {1, 1 + i};
                far[i] = new int[] {MAX - i % 10, 1 + i * 9};
                int start = free[i][0] + free[i][1];
                slopeWant[i] = 500_001 + 900_000 - (n - 1) - start;
                blockWant[i] = 2 * MAX - 299 - (n - 1) / 300 - start;
                columnWant[i] = far[i][0] - 1 + Math.max(0, far[i][1] - n);
            }
            check(slope, free, true, slopeWant);
            check(block, free, true, blockWant);
            check(column, far, true, columnWant);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
