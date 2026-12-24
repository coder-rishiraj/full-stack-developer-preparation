import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Line Segments Trace II page (run by `npm run problems:verify`).
 * The reference is the definition: for a place x, look at every segment. In large inputs this is done for about
 * 400 places spread over 0..m and for both ends; for the other places only the number of heights is checked.
 * Slow rungs: programs with a method "writeSegment" only get inputs with at most 100 million pairs of segment and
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
            boolean good = s.length == 4 && 0 <= s[0] && s[0] < s[2] && s[2] <= m && 0 <= s[1] && s[1] <= MAX
                    && 0 <= s[3] && s[3] <= MAX && (s[3] - s[1]) % (s[2] - s[0]) == 0;
            if (!good) throw new IllegalStateException("bad segment: " + Arrays.toString(s));
            pairs += s[2] - s[0] + 1;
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
            if (s[0] <= x && x <= s[2]) {
                best = Math.max(best, s[1] + (long) (x - s[0]) * (s[3] - s[1]) / (s[2] - s[0]));
            }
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

    /** Segments with a length up to longest. */
    static int[][] random(Random random, int n, int m, int longest, int most) {
        int[][] seg = new int[n][];
        for (int i = 0; i < n; i++) {
            int x = random.nextInt(m), length = 1 + random.nextInt(Math.min(longest, m - x));
            int y = random.nextInt(most + 1), low = -(y / length), high = (most - y) / length;
            seg[i] = new int[] {x, y, x + length, y + length * (low + random.nextInt(high - low + 1))};
        }
        return seg;
    }

    public static void main(String[] args) throws Exception {
        if (has("writeSegment")) mostPairs = 100_000_000;
        refuse(5);
        refuse(5, new int[] {1, 1, 1, 1});
        refuse(5, new int[] {3, 1, 1, 1});
        refuse(5, new int[] {0, 1, 6, 1});
        refuse(5, new int[] {0, 1, 2, 2});
        refuse(5, new int[] {0, -1, 1, 2});
        refuse(5, new int[] {0, 0, 1, MAX + 1});

        // Examples, dry runs and edge cases of the page
        check(5, new int[][] {{1, 1, 3, 3}, {1, 2, 4, 2}, {2, 4, 5, 7}, {2, 8, 5, 2}}, -1, 2, 8, 6, 6, 7);
        check(8, new int[][] {{1, 1, 3, 3}, {1, 2, 4, 2}, {2, 4, 5, 7}, {2, 8, 8, 2}}, -1, 2, 8, 7, 6, 7, 4, 3, 2);
        check(7, new int[][] {{0, 5, 7, 5}, {1, 9, 6, 4}, {2, 0, 7, 10}}, 5, 9, 8, 7, 6, 6, 8, 10);
        check(1, new int[][] {{0, 0, 1, MAX}, {0, MAX, 1, 0}}, MAX, MAX);
        check(4, new int[][] {{1, 0, 2, 0}}, -1, 0, 0, -1, -1);
        check(6, new int[][] {{0, 3, 2, 5}, {2, 4, 3, 1}, {5, 6, 6, 6}}, 3, 4, 5, 1, -1, 6, 6);
        check(3, new int[][] {{0, 2, 3, 5}, {0, 3, 3, 6}, {0, 3, 3, 6}}, 3, 4, 5, 6);
        check(5, new int[][] {{4, 0, 5, MAX}}, -1, -1, -1, -1, 0, MAX);
        check(7, new int[][] {{6, MAX, 7, 100_000_000}, {6, 0, 7, 300_000_000}, {6, 250_000_000, 7, 500_000_000}},
                -1, -1, -1, -1, -1, -1, MAX, 500_000_000);
        check(100_000, new int[][] {{99_999, 0, 100_000, MAX}, {99_999, MAX, 100_000, 0}, {0, 7, 100_000, 7}});

        Random random = new Random(3428);
        for (int round = 0; round < 2000; round++) {
            int m = 1 + random.nextInt(round % 2 == 0 ? 8 : 40), most = round % 5 == 0 ? MAX : 1 + random.nextInt(30);
            check(m, random(random, 1 + random.nextInt(12), m, 1 + random.nextInt(m), most));
        }
        // Many steep segments between neighbouring places at the right end: large slopes and large starts
        for (int round = 0; round < 20; round++) {
            int[][] seg = random(random, 40, 2, 2, MAX);
            for (int[] s : seg) {
                s[0] += 99_998;
                s[2] += 99_998;
            }
            check(100_000, seg);
        }
        check(1000, random(random, 1000, 1000, 1000, MAX));
        check(1, random(random, 100_000, 1, 1, MAX));
        check(100_000, random(random, 1, 100_000, 100_000, MAX));

        // Largest inputs: all lengths, short ones, and segments that cover nearly everything
        for (int longest : new int[] {100_000, 1000}) check(100_000, random(random, 100_000, 100_000, longest, MAX));
        int m = 100_000, n = 100_000;
        int[][] seg = new int[n][];
        for (int i = 0; i < n; i++) {                       // the line with slope a touches a curve at x = 50000 + 10 * a
            long a = i * 7919L % 9_999 - 4_999, atMiddle = 500_000_000 - 5 * a * a - i / 10_000;
            int x1 = 1 + i % 60, x2 = m - 1 - i % 61;
            seg[i] = new int[] {x1, (int) (atMiddle + a * (x1 - m / 2)), x2, (int) (atMiddle + a * (x2 - m / 2))};
        }
        check(m, seg);
        System.out.println("PASS " + cases + " cases");
    }
}
