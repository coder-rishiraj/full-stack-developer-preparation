import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Area of Rectangles page (run by `npm run problems:verify`).
 * Small inputs are painted on a grid of unit squares, square by square: for each square, all rectangles are asked.
 * Large inputs have an area known by a formula.
 * Slow rungs: the program that paints unit squares (method "paint") only gets inputs whose bounding box has at
 * most 2 million squares. The one with compressed fields (method "paintFields") only gets n of at most 100, and
 * the one that changes all pieces one by one (method "changePieces") only n of at most 2,000.
 */
class Tests {
    static int cases = 0, mostRectangles = 100_000;
    static long mostSquares = Long.MAX_VALUE;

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

    static void guard(int[][] r) {
        if (r.length < 1 || r.length > 100_000) throw new IllegalStateException("bad n");
        for (int[] a : r) {
            for (int v : a) if (Math.abs(v) > 1_000_000) throw new IllegalStateException("bad coordinate " + v);
            if (a[0] >= a[2] || a[1] >= a[3]) throw new IllegalStateException("empty or reversed rectangle");
        }
    }

    static long plain(int[][] r) {
        long area = 0;
        for (int x = -30; x < 30; x++) {
            for (int y = -30; y < 30; y++) {
                boolean inside = false;
                for (int[] a : r) inside |= a[0] <= x && x < a[2] && a[1] <= y && y < a[3];
                if (inside) area++;
            }
        }
        return area;
    }

    static void compare(int[][] r, long expected) throws Exception {
        guard(r);
        int left = Integer.MAX_VALUE, bottom = left, right = -left, top = -left;
        for (int[] a : r) {
            left = Math.min(left, a[0]);
            bottom = Math.min(bottom, a[1]);
            right = Math.max(right, a[2]);
            top = Math.max(top, a[3]);
        }
        if (r.length > mostRectangles || (long) (right - left) * (top - bottom) > mostSquares) return;
        StringBuilder in = new StringBuilder().append(r.length).append('\n');
        for (int[] a : r) in.append(a[0]).append(' ').append(a[1]).append(' ').append(a[2]).append(' ').append(a[3]).append('\n');
        String got = run(in.toString()).trim();
        if (!got.equals("" + expected)) throw new AssertionError("n = " + r.length + ": expected " + expected + " but got " + got);
        cases++;
    }

    static int[][] rectangles(int... c) {
        int[][] r = new int[c.length / 4][];
        for (int i = 0; i < r.length; i++) r[i] = new int[] {c[4 * i], c[4 * i + 1], c[4 * i + 2], c[4 * i + 3]};
        return r;
    }

    static void check(long expected, int... c) throws Exception {
        int[][] r = rectangles(c);
        boolean small = true;
        for (int v : c) small &= Math.abs(v) <= 30;
        guard(r);
        if (small && plain(r) != expected) throw new IllegalStateException("bad expected value " + expected);
        compare(r, expected);
    }

    static void refuse(int... c) throws Exception {
        try {
            guard(rectangles(c));
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("paint")) mostSquares = 2_000_000;
            if (m.getName().equals("paintFields")) mostRectangles = 100;
            if (m.getName().equals("changePieces")) mostRectangles = 2000;
        }
        refuse(1, 1, 1, 5);
        refuse(1, 5, 4, 5);
        refuse(4, 1, 1, 5);
        refuse(0, 0, 1_000_001, 1);

        // Examples, edge cases and the short official tests
        check(24, 1, 3, 4, 5, 3, 1, 7, 4, 5, 3, 8, 6);
        check(27, 1, 3, 4, 6, 3, 1, 7, 4, 5, 3, 8, 6);
        check(36, 1, 1, 6, 4, 4, 3, 9, 7, 2, 2, 3, 3, 7, 1, 10, 2);
        check(6, 2, 3, 5, 5);
        check(4, 1, 1, 3, 3, 1, 1, 3, 3, 1, 1, 3, 3);
        check(16, 0, 0, 4, 4, 1, 1, 3, 3);
        check(8, 0, 0, 2, 2, 2, 0, 4, 2);
        check(8, 0, 0, 2, 2, 5, 5, 7, 7);
        check(8, 0, 0, 2, 2, 2, 2, 4, 4);
        check(5, 0, 1, 3, 2, 1, 0, 2, 3);
        check(12, 0, 0, 4, 1, 0, 3, 4, 4, 0, 0, 1, 4, 3, 0, 4, 4);
        check(16, -3, -3, 1, 1);
        check(4_000_000_000_000L, -1_000_000, -1_000_000, 1_000_000, 1_000_000);
        check(4_000_000_000_000L, -1_000_000, -1_000_000, 1_000_000, 1_000_000, 0, 0, 5, 5);
        check(471637932009L,
            717953, 108415, 943176, 399498, 939317, 179168, 982682, 683237, 337272, 852492,
            590296, 880517, 656688, 361804, 894824, 923392, 591348, 206054, 680255, 374204,
            282593, 41304, 385413, 603161, 320651, 26297, 511553, 730263, 261673, 523674,
            701745, 756147, 521225, 686340, 576241, 824902, 8817, 965240, 886243, 996392);

        // Random small drawings
        Random random = new Random(1741);
        for (int round = 0; round < 1500; round++) {
            int size = 2 + random.nextInt(round % 5 == 0 ? 29 : 7), n = 1 + random.nextInt(round % 10 == 0 ? 60 : 8);
            int[][] r = new int[n][];
            for (int i = 0; i < n; i++) {
                int x1 = random.nextInt(2 * size) - size, y1 = random.nextInt(2 * size) - size;
                r[i] = new int[] {x1, y1, x1 + 1 + random.nextInt(size - x1), y1 + 1 + random.nextInt(size - y1)};
            }
            compare(r, plain(r));
        }
        // Large inputs: a cross pattern of thin strips. h strips of height 1 and v strips of width 1.
        for (int half : new int[] {40, 900, 50_000}) {
            int[][] r = new int[2 * half][];
            for (int i = 0; i < half; i++) {
                r[2 * i] = new int[] {-1_000_000, 2 * i, 1_000_000, 2 * i + 1};
                r[2 * i + 1] = new int[] {2 * i, -1_000_000, 2 * i + 1, 1_000_000};
            }
            compare(r, 2L * half * 2_000_000 - (long) half * half);
        }
        // Rectangles inside each other, and a staircase from corner to corner
        for (int n : new int[] {90, 1500, 100_000}) {
            int[][] nested = new int[n][], stairs = new int[n][];
            for (int i = 0; i < n; i++) {
                nested[i] = new int[] {-1_000_000 + 9 * i, -1_000_000 + 9 * i, 1_000_000 - 9 * i, 1_000_000 - 9 * i};
                stairs[i] = new int[] {9 * i, -7 * i, 9 * i + 500, -7 * i + 300};
            }
            compare(nested, 4_000_000_000_000L);
            // each further step adds 500 * 300 minus the overlap 491 * 293
            compare(stairs, 150_000L + (n - 1) * (150_000L - 491 * 293));
        }
        // Random large rectangles with many different borders; the answer comes from a grid of 1,000 x 1,000 fields
        for (int n : new int[] {100, 2000, 100_000}) {
            int[][] r = new int[n][];
            int[][] change = new int[1002][1002];
            for (int i = 0; i < n; i++) {
                int w = n == 100_000 ? 12 : 200;
                int a = random.nextInt(1000), b = random.nextInt(1000);
                int c = Math.min(1000, a + 1 + random.nextInt(w)), d = Math.min(1000, b + 1 + random.nextInt(w));
                r[i] = new int[] {a * 1999 - 999_000, b * 1999 - 999_000, c * 1999 - 999_000, d * 1999 - 999_000};
                change[a][b]++;
                change[c][b]--;
                change[a][d]--;
                change[c][d]++;
            }
            long fields = 0;
            for (int x = 0; x <= 1000; x++) {
                for (int y = 0; y <= 1000; y++) {
                    if (x > 0) change[x][y] += change[x - 1][y];
                    if (y > 0) change[x][y] += change[x][y - 1];
                    if (x > 0 && y > 0) change[x][y] -= change[x - 1][y - 1];
                    if (change[x][y] > 0) fields++;
                }
            }
            compare(r, fields * 1999 * 1999);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
