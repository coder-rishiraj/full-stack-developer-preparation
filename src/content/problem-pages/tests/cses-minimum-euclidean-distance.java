import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Minimum Euclidean Distance page (run by `npm run problems:verify`).
 * Small and medium inputs are compared with a check of all pairs. Large inputs are built so that the answer is
 * known (lattices, lines) or are compared with a separate sort-by-y scan.
 * Slow rungs: the program with the method "allPairs" gets at most 5,000 points. The one with "lookBack" gets
 * every random input, but the large ones with many equal x (its worst case) only up to 5,000 points.
 */
class Tests {
    static final int MAX = 1_000_000_000;
    static int cases = 0;
    static boolean pairs = false, back = false;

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

    static long brute(int[][] p) {
        long best = Long.MAX_VALUE;
        for (int i = 0; i < p.length; i++) {
            for (int j = i + 1; j < p.length; j++) {
                best = Math.min(best, square(p[i][0], p[j][0]) + square(p[i][1], p[j][1]));
            }
        }
        return best;
    }

    /** Sorted by y, stops when the gap in y is too large: quick for random points and for equal x. */
    static long byY(int[][] points) {
        int[][] p = points.clone();
        Arrays.sort(p, (a, b) -> Integer.compare(a[1], b[1]));
        long best = Long.MAX_VALUE;
        for (int i = 0; i < p.length; i++) {
            for (int j = i + 1; j < p.length && square(p[i][1], p[j][1]) < best; j++) {
                best = Math.min(best, square(p[i][0], p[j][0]) + square(p[i][1], p[j][1]));
            }
        }
        return best;
    }

    static long square(int a, int b) {
        long d = (long) a - b;
        return d * d;
    }

    /** want < 0: no value known in advance. manyEqualX marks the worst case of "lookBack". */
    static void check(int[][] p, long want, boolean manyEqualX) throws Exception {
        if (p.length < 2 || p.length > 200_000) throw new IllegalStateException("bad n: " + p.length);
        HashSet<Long> seen = new HashSet<>();
        StringBuilder in = new StringBuilder().append(p.length).append('\n');
        for (int[] q : p) {
            if (q.length != 2 || Math.abs((long) q[0]) > MAX || Math.abs((long) q[1]) > MAX) {
                throw new IllegalStateException("bad point: " + Arrays.toString(q));
            }
            if (!seen.add(q[0] * 4_000_000_000L + q[1])) throw new IllegalStateException("point twice: " + Arrays.toString(q));
            in.append(q[0]).append(' ').append(q[1]).append('\n');
        }
        long truth = p.length <= 5000 ? brute(p) : want >= 0 ? want : byY(p);
        if (want >= 0 && want != truth) throw new IllegalStateException("bad expected value " + want + ", it is " + truth);
        if (p.length > 5000 && (pairs || back && manyEqualX)) return;
        String got = run(in.toString()).trim();
        if (!got.equals("" + truth)) {
            throw new AssertionError("expected " + truth + " but got " + got + (p.length < 20 ? " for " + in : " for n = " + p.length));
        }
        cases++;
    }

    static void check(long want, int[][] p) throws Exception {
        check(p, want, false);
    }

    static void refuse(int[][] p) throws Exception {
        try {
            check(p, -1, false);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] random(Random random, int n, int width, int height) {
        HashSet<Long> seen = new HashSet<>();
        int[][] p = new int[n][];
        for (int i = 0; i < n; ) {
            int x = random.nextInt(2 * width + 1) - width, y = random.nextInt(2 * height + 1) - height;
            if (seen.add(x * 4_000_000_000L + y)) p[i++] = new int[] {x, y};
        }
        return p;
    }

    static void shuffle(int[][] p, Random random) {
        for (int i = p.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int[] t = p[i];
            p[i] = p[j];
            p[j] = t;
        }
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("allPairs")) pairs = true;
            if (m.getName().equals("lookBack")) back = true;
        }
        refuse(new int[][] {{1, 1}});
        refuse(new int[][] {{1, 1}, {2, 2}, {1, 1}});
        refuse(new int[][] {{1, 1}, {MAX + 1, 2}});

        // Examples and edge cases of the page
        check(2, new int[][] {{2, 1}, {4, 4}, {1, 2}, {6, 3}});
        check(5, new int[][] {{6, 5}, {1, 7}, {11, 4}, {4, 4}, {8, 1}, {2, 1}, {9, 8}, {5, 9}});
        check(25, new int[][] {{0, 0}, {3, 4}});
        check(8_000_000_000_000_000_000L, new int[][] {{-MAX, -MAX}, {MAX, MAX}});
        check(9, new int[][] {{5, 10}, {5, 1}, {5, -7}, {5, 4}});
        check(4, new int[][] {{8, 3}, {1, 3}, {-4, 3}, {6, 3}});
        check(1, new int[][] {{0, 0}, {0, 1}, {1, 0}, {1, 1}});
        check(1, new int[][] {{-MAX, 0}, {MAX, 0}, {MAX, 1}, {-MAX, 5}});

        Random random = new Random(2194);
        for (int round = 0; round < 3000; round++) {
            int n = 2 + random.nextInt(14);
            int[] sizes = {2, 4, 10, 40, 1000, MAX};
            int w = sizes[random.nextInt(6)], h = sizes[random.nextInt(6)];
            check(random(random, n, Math.max(w, 2), Math.max(h, 2)), -1, false);
        }
        for (int[] size : new int[][] {{0, MAX}, {MAX, 0}, {1, 5000}, {40, 40}, {MAX, MAX}, {3000, 3000}}) {
            check(random(random, 3000, size[0], size[1]), -1, true);
        }

        // Largest inputs: random, dense, one or two vertical lines, one horizontal line, a lattice
        int n = 200_000;
        check(random(random, n, MAX, MAX), -1, false);
        check(random(random, n, 1000, 1000), 1, false);
        int[][] vertical = new int[n][], horizontal = new int[n][], two = new int[n][], lattice = new int[n][];
        for (int i = 0; i < n; i++) {
            vertical[i] = new int[] {7, -MAX + i * 10_000};
            horizontal[i] = new int[] {-MAX + i * 10_000, 7};
            two[i] = new int[] {i % 2 == 0 ? 0 : 3000, -MAX + i * 5000};
            lattice[i] = new int[] {-MAX + i % 447 * 4_000_000, -MAX + i / 447 * 4_000_000};
        }
        for (int[][] p : new int[][][] {vertical, horizontal, two, lattice}) shuffle(p, random);
        check(vertical, 100_000_000L, true);
        check(horizontal, 100_000_000L, false);
        check(two, 34_000_000L, true);
        check(lattice, 16_000_000_000_000L, true);
        System.out.println("PASS " + cases + " cases");
    }
}
