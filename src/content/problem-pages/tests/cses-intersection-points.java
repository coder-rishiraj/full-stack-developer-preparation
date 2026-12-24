import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Intersection Points page (run by `npm run problems:verify`).
 * Small inputs are drawn on a grid: a point counts if a horizontal and a vertical line both contain it. That
 * shares no code with the page. Large inputs are full grids or shifted combs with a number known by a formula.
 * Slow rungs: the program that checks all pairs (method "cross") and the one that walks over the open lines
 * (method "walk") only get large inputs with at most 30 million pairs or 30 million points.
 */
class Tests {
    static int cases = 0;
    static boolean allPairs = false, walks = false;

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

    /** Limits, and the two promises: parallel lines never meet, and no end point lies on another line. */
    static void guard(int[][] lines, boolean promises) {
        if (lines.length < 1 || lines.length > 100_000) throw new IllegalStateException("bad n");
        for (int[] a : lines) {
            for (int v : a) if (Math.abs(v) > 1_000_000) throw new IllegalStateException("bad coordinate " + v);
            if (a[0] > a[2] || a[1] > a[3]) throw new IllegalStateException("wrong order of the end points");
            if ((a[0] == a[2]) == (a[1] == a[3])) throw new IllegalStateException("a point or a slanted line");
        }
        if (!promises) return;
        for (int i = 0; i < lines.length; i++) if (conflict(lines, lines[i], i)) throw new IllegalStateException("promise broken");
    }

    /** Does the line a break a promise together with one of the first "size" lines? */
    static boolean conflict(int[][] lines, int[] a, int size) {
        for (int i = 0; i < size; i++) {
            int[] b = lines[i];
            if (a[2] < b[0] || b[2] < a[0] || a[3] < b[1] || b[3] < a[1]) continue;
            boolean flatA = a[1] == a[3], flatB = b[1] == b[3];
            if (flatA == flatB) return true;
            int[] h = flatA ? a : b, v = flatA ? b : a;
            if (v[0] == h[0] || v[0] == h[2] || h[1] == v[1] || h[1] == v[3]) return true;
        }
        return false;
    }

    /** Draws the lines on a grid with coordinates from -50 to 50. */
    static long draw(int[][] lines) {
        boolean[][] flat = new boolean[101][101], steep = new boolean[101][101];
        for (int[] a : lines) {
            for (int x = a[0]; x <= a[2]; x++) {
                for (int y = a[1]; y <= a[3]; y++) (a[1] == a[3] ? flat : steep)[x + 50][y + 50] = true;
            }
        }
        long points = 0;
        for (int x = 0; x <= 100; x++) for (int y = 0; y <= 100; y++) if (flat[x][y] && steep[x][y]) points++;
        return points;
    }

    static void compare(int[][] lines, long expected, boolean promises) throws Exception {
        guard(lines, promises);
        long flat = 0;
        for (int[] a : lines) if (a[1] == a[3]) flat++;
        if (allPairs && flat * (lines.length - flat) > 30_000_000 || walks && expected > 30_000_000) return;
        if (allPairs && lines.length > 20_000) return;
        StringBuilder in = new StringBuilder().append(lines.length).append('\n');
        for (int[] a : lines) in.append(a[0]).append(' ').append(a[1]).append(' ').append(a[2]).append(' ').append(a[3]).append('\n');
        String got = run(in.toString()).trim();
        if (!got.equals("" + expected)) throw new AssertionError("n = " + lines.length + ": expected " + expected + " but got " + got);
        cases++;
    }

    static int[][] lines(int... c) {
        int[][] lines = new int[c.length / 4][];
        for (int i = 0; i < lines.length; i++) lines[i] = new int[] {c[4 * i], c[4 * i + 1], c[4 * i + 2], c[4 * i + 3]};
        return lines;
    }

    static void check(long expected, int... c) throws Exception {
        int[][] lines = lines(c);
        boolean small = true;
        for (int v : c) small &= Math.abs(v) <= 50;
        guard(lines, true);
        if (small && draw(lines) != expected) throw new IllegalStateException("bad expected value " + expected);
        compare(lines, expected, true);
    }

    static void refuse(int... c) throws Exception {
        try {
            guard(lines(c), true);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** h horizontal and v vertical lines that all cross each other. */
    static int[][] grid(int h, int v, int step, Random random) {
        int[][] lines = new int[h + v][];
        for (int i = 0; i < h; i++) lines[i] = new int[] {-1_000_000, (i - h / 2) * step, 1_000_000, (i - h / 2) * step};
        for (int i = 0; i < v; i++) lines[h + i] = new int[] {(i - v / 2) * step, -1_000_000, (i - v / 2) * step, 1_000_000};
        for (int i = lines.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int[] t = lines[i];
            lines[i] = lines[j];
            lines[j] = t;
        }
        return lines;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("cross")) allPairs = true;
            if (m.getName().equals("walk")) walks = true;
        }
        refuse(1, 1, 1, 1);
        refuse(1, 1, 3, 3);
        refuse(5, 1, 3, 1);
        refuse(0, 0, 1_000_001, 0);
        refuse(0, 0, 5, 0, 5, 0, 9, 0);
        refuse(0, 0, 5, 0, 5, -2, 5, 2);
        refuse(0, 0, 5, 0, 3, 0, 3, 2);

        // Examples, edge cases and the short official tests
        check(2, 2, 3, 7, 3, 3, 1, 3, 5, 6, 2, 6, 6);
        check(2, 3, 1, 3, 5, 6, 2, 6, 6, 2, 3, 7, 3);
        check(5, 3, 1, 3, 4, 1, 2, 7, 2, 8, 1, 8, 6, 2, 5, 9, 5, 5, 1, 5, 6, 4, 3, 6, 3);
        check(0, 4, 4, 9, 4);
        check(0, 4, 4, 4, 9);
        check(0, 1, 1, 5, 1, 1, 2, 5, 2, 1, 3, 5, 3);
        check(0, 1, 1, 1, 5, 2, 1, 2, 5);
        check(1, 1, 2, 3, 2, 5, 2, 8, 2, 6, 1, 6, 3);
        check(1, 0, 2, 4, 2, 2, 0, 2, 3, 2, 4, 2, 6);
        check(1, -5, -3, -1, -3, -3, -5, -3, -1);
        check(1, -1_000_000, 0, 1_000_000, 0, 0, -1_000_000, 0, 1_000_000);
        check(0, -1_000_000, -1_000_000, 999_999, -1_000_000, 1_000_000, -1_000_000, 1_000_000, 1_000_000);
        check(0, 0, 0, 0, 5, 1, 2, 4, 2, 5, 0, 5, 5);

        // Random small drawings that keep the promises
        Random random = new Random(1740);
        for (int round = 0; round < 1500; round++) {
            int size = 4 + random.nextInt(round % 10 == 0 ? 46 : 8), want = 1 + random.nextInt(round % 10 == 0 ? 60 : 9);
            List<int[]> list = new ArrayList<>();
            for (int tries = 0; tries < 20 * want && list.size() < want; tries++) {
                int x = random.nextInt(2 * size + 1) - size, y = random.nextInt(2 * size + 1) - size;
                int length = 1 + random.nextInt(2 * size);
                int[] a = random.nextBoolean() ? new int[] {x, y, Math.min(size, x + length), y} : new int[] {x, y, x, Math.min(size, y + length)};
                if (a[0] == a[2] && a[1] == a[3]) continue;
                if (!conflict(list.toArray(new int[0][]), a, list.size())) list.add(a);
            }
            if (list.isEmpty()) continue;
            int[][] lines = list.toArray(new int[0][]);
            compare(lines, draw(lines), true);
        }
        // Large inputs
        compare(grid(5000, 5000, 200, random), 25_000_000L, false);
        compare(grid(50_000, 50_000, 39, random), 2_500_000_000L, false);
        compare(grid(99_999, 1, 20, random), 99_999, false);
        compare(grid(1, 99_999, 20, random), 99_999, false);
        // Verticals in the odd gaps between short lines: line i spans 20i..20i+15, all verticals at 20i+17 miss
        int[][] miss = new int[100_000][];
        for (int i = 0; i < 50_000; i++) {
            miss[i] = new int[] {20 * i, i, 20 * i + 15, i};
            miss[50_000 + i] = new int[] {20 * i + 17, -1_000_000, 20 * i + 17, 1_000_000};
        }
        compare(miss, 0, false);
        // Stairs: line i spans x from 10i+1 to 1,000,000, vertical j at x = 10j+5 meets the lines 0..j
        int[][] stairs = new int[100_000][];
        for (int i = 0; i < 50_000; i++) {
            stairs[i] = new int[] {10 * i + 1, i, 1_000_000, i};
            stairs[50_000 + i] = new int[] {10 * i + 5, -1, 10 * i + 5, 50_000};
        }
        compare(stairs, 50_000L * 50_001 / 2, false);
        System.out.println("PASS " + cases + " cases");
    }
}
