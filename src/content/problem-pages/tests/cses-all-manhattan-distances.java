import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;

/**
 * Tests for every "public class Main" on the All Manhattan Distances page (run by `npm run problems:verify`).
 * Up to 2,000 points the expected value comes from a loop over all pairs. Above that it comes from a formula
 * with coefficients (the i-th smallest value counts 2i - n + 1 times), checked against the loop on small inputs.
 * Slow rung: the program with the method "allPairs" gets at most 20,000 points. The others also get 200,000
 * points, with answers far above the largest long.
 */
class Tests {
    static final int MAX = 1_000_000_000;
    static int cases = 0;
    static boolean pairs = false;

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

    static BigInteger brute(int[][] p) {
        BigInteger sum = BigInteger.ZERO;
        for (int i = 0; i < p.length; i++) {
            long part = 0;
            for (int j = i + 1; j < p.length; j++) {
                part += Math.abs((long) p[i][0] - p[j][0]) + Math.abs((long) p[i][1] - p[j][1]);
            }
            sum = sum.add(BigInteger.valueOf(part));
        }
        return sum;
    }

    static BigInteger coefficients(int[][] p) {
        int n = p.length;
        BigInteger sum = BigInteger.ZERO;
        for (int axis = 0; axis < 2; axis++) {
            long[] v = new long[n];
            for (int i = 0; i < n; i++) v[i] = p[i][axis];
            Arrays.sort(v);
            for (int i = 0; i < n; i++) sum = sum.add(BigInteger.valueOf((2L * i - n + 1) * v[i]));
        }
        return sum;
    }

    static BigInteger check(int[][] p) throws Exception {
        if (p.length < 1 || p.length > 200_000) throw new IllegalStateException("bad n: " + p.length);
        HashSet<Long> seen = new HashSet<>();
        StringBuilder in = new StringBuilder().append(p.length).append('\n');
        for (int[] q : p) {
            if (q.length != 2 || Math.abs((long) q[0]) > MAX || Math.abs((long) q[1]) > MAX) {
                throw new IllegalStateException("bad point: " + Arrays.toString(q));
            }
            if (!seen.add(q[0] * 4_000_000_000L + q[1])) throw new IllegalStateException("point twice: " + Arrays.toString(q));
            in.append(q[0]).append(' ').append(q[1]).append('\n');
        }
        BigInteger want = coefficients(p);
        if (p.length <= 2000 && !want.equals(brute(p))) throw new IllegalStateException("the reference is wrong");
        if (pairs && p.length > 20_000) return want;
        String got = run(in.toString()).trim();
        if (!got.equals(want.toString())) {
            throw new AssertionError("expected " + want + " but got " + got + (p.length < 20 ? " for " + in : " for n = " + p.length));
        }
        cases++;
        return want;
    }

    static void check(String want, int[][] p) throws Exception {
        if (!coefficients(p).toString().equals(want)) throw new IllegalStateException("bad expected value " + want + ", it is " + coefficients(p));
        check(p);
    }

    static void refuse(int[][] p) throws Exception {
        try {
            check(p);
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

    /** n points as close as possible to the four corners of the area. */
    static int[][] corners(int n) {
        int[][] p = new int[n][];
        for (int i = 0; i < n; i++) {
            int k = i / 4, a = k % 224, b = k / 224;
            p[i] = new int[] {i % 2 == 0 ? -MAX + a : MAX - a, i % 4 < 2 ? -MAX + b : MAX - b};
        }
        return p;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("allPairs")) pairs = true;
        refuse(new int[0][]);
        refuse(new int[][] {{1, 1}, {2, 2}, {1, 1}});
        refuse(new int[][] {{1, 1}, {1, -MAX - 1}});

        // Examples and edge cases of the page
        check("36", new int[][] {{1, 1}, {3, 2}, {2, 4}, {2, 1}, {4, 5}});
        check("48", new int[][] {{-3, 0}, {4, 6}, {-3, 5}, {1, 0}});
        check("0", new int[][] {{7, -7}});
        check("4000000000", new int[][] {{-MAX, -MAX}, {MAX, MAX}});
        check("20", new int[][] {{5, 2}, {5, 9}, {5, -1}});
        check("20", new int[][] {{-5, -5}, {-2, -9}, {-8, -6}});

        Random random = new Random(3411);
        for (int round = 0; round < 3000; round++) {
            int[] sizes = {2, 4, 10, 1000, MAX};
            check(random(random, 1 + random.nextInt(12), sizes[random.nextInt(5)], sizes[random.nextInt(5)]));
        }
        for (int[] size : new int[][] {{0, MAX}, {MAX, 0}, {25, 25}, {MAX, MAX}}) check(random(random, 2000, size[0], size[1]));
        check(corners(2000));

        // Around the largest long, and the largest inputs
        BigInteger longLimit = BigInteger.valueOf(Long.MAX_VALUE);
        if (check(corners(96_030)).compareTo(longLimit) > 0) throw new IllegalStateException("should fit into a long");
        if (check(corners(96_040)).compareTo(longLimit) <= 0) throw new IllegalStateException("should not fit into a long");
        check(random(random, 200_000, MAX, MAX));
        check(random(random, 200_000, 300, 300));
        check(random(random, 200_000, 0, MAX));
        check("39999997040552199616", corners(200_000));
        System.out.println("PASS " + cases + " cases");
    }
}
