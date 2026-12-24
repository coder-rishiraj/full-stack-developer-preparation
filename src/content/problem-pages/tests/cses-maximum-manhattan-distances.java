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
 * Tests for every "public class Main" on the Maximum Manhattan Distances page (run by `npm run problems:verify`).
 * Up to 2,000 points the expected values come from all pairs. Larger inputs are built so that the answers are
 * known: a growing diamond, a growing line, or random points after two opposite corners.
 * Slow rung: the program with the method "farthest" gets at most 10,000 points, the others also 200,000.
 */
class Tests {
    static final int MAX = 1_000_000_000;
    static int cases = 0;
    static boolean slow = false;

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

    static long[] brute(int[][] p) {
        long[] want = new long[p.length];
        for (int i = 1; i < p.length; i++) {
            want[i] = want[i - 1];
            for (int j = 0; j < i; j++) {
                want[i] = Math.max(want[i], Math.abs((long) p[i][0] - p[j][0]) + Math.abs((long) p[i][1] - p[j][1]));
            }
        }
        return want;
    }

    /** known may be empty for at most 2,000 points. */
    static void check(int[][] p, long... known) throws Exception {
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
        long[] want = p.length <= 2000 ? brute(p) : known;
        if (known.length > 0 && !Arrays.equals(want, known)) throw new IllegalStateException("bad expected values");
        if (want.length != p.length) throw new IllegalStateException("no expected values");
        if (slow && p.length > 10_000) return;
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("line " + (i + 1) + ": expected " + want[i] + " but got " + got[i]
                        + (p.length < 20 ? " for " + in : " for n = " + p.length));
            }
        }
        cases++;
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

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("farthest")) slow = true;
        refuse(new int[0][]);
        refuse(new int[][] {{1, 1}, {2, 2}, {1, 1}});
        refuse(new int[][] {{1, 1}, {MAX + 1, 1}});

        // Examples, dry runs and edge cases of the page
        check(new int[][] {{1, 1}, {3, 2}, {2, 4}, {2, 1}, {4, 5}}, 0, 3, 4, 4, 7);
        check(new int[][] {{3, 3}, {1, 5}, {4, 1}, {5, 5}, {0, 2}}, 0, 4, 7, 7, 8);
        check(new int[][] {{-4, -9}}, 0);
        check(new int[][] {{-MAX, -MAX}, {MAX, MAX}}, 0, 4_000_000_000L);
        check(new int[][] {{-MAX, MAX}, {MAX, -MAX}}, 0, 4_000_000_000L);
        check(new int[][] {{-5, -5}, {-7, -1}, {-6, -6}}, 0, 6, 6);
        check(new int[][] {{2, 7}, {2, -3}, {2, 0}}, 0, 10, 10);
        check(new int[][] {{0, 3}, {3, 0}, {0, 0}, {1, 1}}, 0, 6, 6, 6);

        Random random = new Random(3410);
        for (int round = 0; round < 3000; round++) {
            int[] sizes = {2, 4, 10, 1000, MAX};
            check(random(random, 1 + random.nextInt(12), sizes[random.nextInt(5)], sizes[random.nextInt(5)]));
        }
        for (int[] size : new int[][] {{0, MAX}, {MAX, 0}, {25, 25}, {MAX, MAX}}) check(random(random, 2000, size[0], size[1]));

        for (int n : new int[] {10_000, 200_000}) {
            int[][] diamond = new int[n][], line = new int[n][], late = random(random, n, 100_000_000, 100_000_000);
            long[] diamondWant = new long[n], lineWant = new long[n], lateWant = new long[n];
            for (int i = 0; i < n; i++) {
                int r = (i / 4 + 1) * 1000;                 // rings of a diamond: east, west, north, south
                diamond[i] = new int[][] {{r, 0}, {-r, 0}, {0, r}, {0, -r}}[i % 4];
                diamondWant[i] = i == 0 ? 0 : i % 4 == 0 ? 2L * r - 1000 : 2L * r;
                line[i] = new int[] {-MAX + i * 5000, MAX - i * 5000};
                lineWant[i] = i * 10_000L;
                lateWant[i] = i == 0 ? 0 : 4_000_000_000L;
            }
            late[0] = new int[] {MAX, -MAX};
            late[1] = new int[] {-MAX, MAX};
            check(diamond, diamondWant);
            check(line, lineWant);
            check(late, lateWant);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
