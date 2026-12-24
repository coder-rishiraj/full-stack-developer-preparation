import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Line Segments Trace I page (run by `npm run problems:verify`).
 * The reference is the definition: for a place x, look at every segment. In large inputs this is done for about
 * 400 places spread over 0..m and for both ends; for the other places only the number of heights is checked.
 * Slow rungs: programs with a method "tryAll" only get inputs with at most 100 million pairs of segment and
 * place. All other programs get everything, also n = m = 100,000.
 */
class Tests {
    static final int MAX = 1_000_000_000;
    static int cases = 0;
    static long mostPairs = Long.MAX_VALUE;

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

    static boolean has(String... helpers) {
        for (Method m : Main.class.getDeclaredMethods()) if (Arrays.asList(helpers).contains(m.getName())) return true;
        return false;
    }

    static void check(int m, int[][] seg, int... expected) throws Exception {
        int n = seg.length;
        if (n < 1 || n > 100_000 || m < 1 || m > 100_000) throw new IllegalStateException("bad size: " + n + " " + m);
        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append('\n');
        long pairs = 0;
        for (int[] s : seg) {
            boolean good = s.length == 2 && 0 <= s[0] && s[0] <= MAX && 0 <= s[1] && s[1] <= MAX && (s[1] - s[0]) % m == 0;
            if (!good) throw new IllegalStateException("bad segment: " + Arrays.toString(s));
            pairs += m + 1;
            for (int i = 0; i < s.length; i++) in.append(s[i]).append(i + 1 < s.length ? ' ' : '\n');
        }
        if (expected.length > 0) {
            if (expected.length != m + 1) throw new IllegalStateException("wrong number of expected heights");
            for (int x = 0; x <= m; x++) {
                if (expected[x] != plain(m, seg, x)) throw new IllegalStateException("bad expected height at " + x);
            }
        }
        if (pairs > mostPairs) return;
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != m + 1) throw new AssertionError("expected " + (m + 1) + " heights, got " + got.length);
        int step = (long) n * m <= 20_000_000 ? 1 : Math.max(1, m / 400);
        for (int x = 0; x <= m; x += x == m || x + step <= m ? step : m - x) {
            if (!got[x].equals("" + plain(m, seg, x))) {
                throw new AssertionError("x = " + x + ": expected " + plain(m, seg, x) + " but got " + got[x]
                        + (n < 30 ? " for\n" + in : ""));
            }
        }
        cases++;
    }

    static long plain(int m, int[][] seg, int x) {
        long best = -1;
        for (int[] s : seg) {
            best = Math.max(best, s[0] + (long) x * (s[1] - s[0]) / m);
        }
        return best;
    }

    static void refuse(int m, int[]... seg) throws Exception {
        try {
            check(m, seg);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] random(Random random, int n, int m, int most) {
        int[][] seg = new int[n][];
        for (int i = 0; i < n; i++) {
            int y = random.nextInt(most + 1), low = -(y / m), high = (most - y) / m;
            seg[i] = new int[] {y, y + m * (low + random.nextInt(high - low + 1))};
        }
        return seg;
    }

    public static void main(String[] args) throws Exception {
        if (has("tryAll")) mostPairs = 100_000_000;
        refuse(5);
        refuse(0, new int[] {1, 1});
        refuse(5, new int[] {1, 3});
        refuse(5, new int[] {-1, 4});
        refuse(5, new int[] {0, MAX + 5});

        // Examples, dry runs and edge cases of the page
        check(5, new int[][] {{1, 6}, {7, 2}, {5, 5}, {10, 0}}, 10, 8, 6, 5, 5, 6);
        check(6, new int[][] {{12, 0}, {8, 2}, {5, 5}, {0, 12}, {4, 10}}, 12, 10, 8, 7, 8, 10, 12);
        check(1, new int[][] {{0, MAX}, {MAX, 0}}, MAX, MAX);
        check(1, new int[][] {{0, MAX}, {MAX, 0}, {MAX - 1, MAX - 1}}, MAX, MAX);
        check(3, new int[][] {{4, 7}}, 4, 5, 6, 7);
        check(4, new int[][] {{2, 6}, {3, 7}, {1, 5}, {3, 7}}, 3, 4, 5, 6, 7);
        check(4, new int[][] {{0, 4}, {2, 2}, {4, 0}}, 4, 3, 2, 3, 4);
        check(4, new int[][] {{0, 4}, {1, 1}, {4, 0}}, 4, 3, 2, 3, 4);
        check(2, new int[][] {{0, 0}, {0, 0}}, 0, 0, 0);
        check(2, new int[][] {{6, 4}, {1, 1}, {2, 8}, {12, 6}}, 12, 9, 8);
        check(1, new int[][] {{10, 2}, {1, 7}, {6, 6}}, 10, 7);
        check(5, new int[][] {{5, 5}, {11, 1}, {0, 5}}, 11, 9, 7, 5, 5, 5);
        check(3, new int[][] {{12, 3}, {10, 1}}, 12, 9, 6, 3);
        check(3, new int[][] {{56574377, 14746061}, {98032558, 8906773}, {19989613, 73503277}},
                98032558, 68323963, 55665389, 73503277);

        Random random = new Random(3427);
        for (int round = 0; round < 1500; round++) {
            int m = 1 + random.nextInt(round % 2 == 0 ? 8 : 30), most = round % 5 == 0 ? MAX : m * (1 + random.nextInt(12));
            check(m, random(random, 1 + random.nextInt(12), m, most));
        }
        check(1000, random(random, 1000, 1000, MAX));
        check(1, random(random, 100_000, 1, MAX));
        check(100_000, random(random, 1, 100_000, MAX));
        for (int round = 0; round < 2; round++) check(100_000, random(random, 100_000, 100_000, MAX));

        // Largest inputs: 9,999 different slopes, and the line with slope a touches a curve at x = 50000 + 10 * a
        int m = 100_000, n = 100_000;
        int[][] seg = new int[n][];
        for (int i = 0; i < n; i++) {
            long a = i * 7919L % 9_999 - 4_999, atMiddle = 500_000_000 - 5 * a * a - i / 10_000;
            seg[i] = new int[] {(int) (atMiddle - a * (m / 2)), (int) (atMiddle + a * (m / 2))};
        }
        check(m, seg);
        for (int i = 0; i < n; i++) seg[i] = new int[] {i, 200_000 - i % 2 * 100_000 + i};
        check(m, seg);
        System.out.println("PASS " + cases + " cases");
    }
}
