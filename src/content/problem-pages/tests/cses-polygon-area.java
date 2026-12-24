import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Polygon Area page (run by `npm run problems:verify`).
 * The expected areas don't come from the formulas of the page: random polygons grow triangle by triangle,
 * and the test adds or subtracts each triangle. Towers of columns have the sum of the columns as their area.
 * Only the spiral with sums beyond the range of long is calculated with BigInteger.
 * The guard checks that each polygon is simple, by comparing all pairs of edges.
 * The slow program that cuts off ears also gets n = 1,000: it needs well under a second there.
 */
class Tests {
    static int cases = 0;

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

    static BigInteger turn(long[] a, long[] b, long[] c) {
        return BigInteger.valueOf(b[0] - a[0]).multiply(BigInteger.valueOf(c[1] - a[1]))
            .subtract(BigInteger.valueOf(b[1] - a[1]).multiply(BigInteger.valueOf(c[0] - a[0])));
    }

    /** Do the segments ab and cd share a point? */
    static boolean meet(long[] a, long[] b, long[] c, long[] d) {
        for (int k = 0; k < 2; k++) {
            if (Math.max(a[k], b[k]) < Math.min(c[k], d[k]) || Math.max(c[k], d[k]) < Math.min(a[k], b[k])) return false;
        }
        return turn(a, b, c).signum() * turn(a, b, d).signum() <= 0 && turn(c, d, a).signum() * turn(c, d, b).signum() <= 0;
    }

    static boolean simple(List<long[]> p) {
        int n = p.size();
        for (int i = 0; i < n; i++) {
            long[] a = p.get(i), b = p.get((i + 1) % n), c = p.get((i + 2) % n);
            if (a[0] == b[0] && a[1] == b[1]) return false;
            // The next edge may only share the corner b: no way straight back.
            if (turn(a, b, c).signum() == 0 && (b[0] - a[0]) * (c[0] - b[0]) + (b[1] - a[1]) * (c[1] - b[1]) < 0) return false;
            for (int j = i + 2; j < n; j++) {
                if ((j + 1) % n != i && meet(a, b, p.get(j), p.get((j + 1) % n))) return false;
            }
        }
        return true;
    }

    static void guard(List<long[]> p) {
        if (p.size() < 3 || p.size() > 1000) throw new IllegalStateException("bad n " + p.size());
        for (long[] q : p) {
            if (Math.abs(q[0]) > 1_000_000_000 || Math.abs(q[1]) > 1_000_000_000) throw new IllegalStateException("bad coordinate");
        }
        if (!simple(p)) throw new IllegalStateException("the polygon isn't simple");
    }

    static void one(List<long[]> p, BigInteger want) throws Exception {
        StringBuilder in = new StringBuilder().append(p.size()).append('\n');
        for (long[] q : p) in.append(q[0]).append(' ').append(q[1]).append('\n');
        String got = run(in.toString()).trim();
        if (!got.equals(want.toString())) throw new AssertionError("n = " + p.size() + ": expected " + want + " but got " + got + "\n" + (p.size() < 20 ? in : ""));
        cases++;
    }

    /** The polygon as given, backwards, and with another first corner. */
    static void check(List<long[]> p, BigInteger want) throws Exception {
        guard(p);
        one(p, want);
        List<long[]> back = new ArrayList<>(p);
        java.util.Collections.reverse(back);
        one(back, want);
        java.util.Collections.rotate(back, p.size() / 2);
        one(back, want);
    }

    static List<long[]> polygon(long... v) {
        List<long[]> p = new ArrayList<>();
        for (int i = 0; i < v.length; i += 2) p.add(new long[] {v[i], v[i + 1]});
        return p;
    }

    static void check(long want, long... v) throws Exception {
        check(polygon(v), BigInteger.valueOf(want));
    }

    static void refuse(long... v) throws Exception {
        try {
            check(0, v);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** Starts with a triangle and moves an edge out or in to a new corner, as long as the polygon stays simple. */
    static void grown(Random random, int n, int limit) throws Exception {
        List<long[]> p = new ArrayList<>();
        do {
            p.clear();
            for (int i = 0; i < 3; i++) p.add(new long[] {random.nextInt(2 * limit + 1) - limit, random.nextInt(2 * limit + 1) - limit});
        } while (turn(p.get(0), p.get(1), p.get(2)).signum() <= 0);      // corners go around to the left
        BigInteger area = turn(p.get(0), p.get(1), p.get(2));
        for (int tries = 0; tries < 20 * n && p.size() < n; tries++) {
            int i = random.nextInt(p.size());
            long[] a = p.get(i), b = p.get((i + 1) % p.size());
            long[] c = {random.nextInt(2 * limit + 1) - limit, random.nextInt(2 * limit + 1) - limit};
            p.add(i + 1, c);
            if (simple(p)) area = area.subtract(turn(a, b, c));          // c on the left of ab cuts a piece off
            else p.remove(i + 1);
        }
        check(p, area.abs());                                            // a new corner can turn the direction around
    }

    /** Columns of the given heights side by side: the border goes along the ground and back over the tops. */
    static void towers(int[] heights, long width, long x0, long y0, long unit) throws Exception {
        List<long[]> p = new ArrayList<>();
        p.add(new long[] {x0, y0});
        p.add(new long[] {x0 + width * heights.length, y0});
        BigInteger area = BigInteger.ZERO;
        for (int i = heights.length - 1; i >= 0; i--) {
            p.add(new long[] {x0 + width * (i + 1), y0 + unit * heights[i]});
            p.add(new long[] {x0 + width * i, y0 + unit * heights[i]});
            area = area.add(BigInteger.valueOf(width).multiply(BigInteger.valueOf(unit * heights[i])));
        }
        check(p, area.shiftLeft(1));
    }

    /** A corridor that winds around the origin several times and comes back on the inner side. */
    static List<long[]> spiral(int loops, long half) {
        long gap = half / (loops + 1);
        List<long[]> p = new ArrayList<>(), back = new ArrayList<>();
        for (int side = 0; side < 2; side++) {
            List<long[]> way = side == 0 ? p : back;
            long shift = side * (gap / 2);
            way.add(new long[] {-half + shift, -half + shift});
            for (int i = 0; i < loops; i++) {
                long r = half - shift - i * gap;
                way.add(new long[] {r, -r});
                way.add(new long[] {r, r});
                way.add(new long[] {-r, r});
                if (i + 1 < loops) way.add(new long[] {-r, -r + gap});
            }
        }
        java.util.Collections.reverse(back);
        p.addAll(back);
        return p;
    }

    public static void main(String[] args) throws Exception {
        refuse(0, 0, 1, 1);
        refuse(0, 0, 4, 4, 4, 0, 0, 4);                                  // crosses itself
        refuse(0, 0, 4, 0, 2, 0, 2, 3);                                  // goes straight back
        refuse(0, 0, 1_000_000_001, 0, 0, 5);

        // Examples, dry runs and edge cases of the page
        check(16, 1, 1, 4, 2, 3, 5, 1, 4);
        check(12, 2, 1, 4, 4, 4, 0, 0, 0);
        check(12, 0, 0, 4, 0, 4, 4, 2, 1);
        check(12, -2, -1, 2, -1, 2, 3, 0, 0);
        check(1, 0, 0, 1, 0, 0, 1);
        check(18, 0, 0, 1, 0, 3, 0, 3, 3, 0, 3);
        check(12, 0, 0, 2, 0, 4, 0, 4, 1, 2, 2, 0, 1);
        check(22, 0, 0, 5, 0, 5, 4, 4, 4, 4, 1, 1, 1, 1, 4, 0, 4);
        long m = 1_000_000_000;
        check(8_000_000_000_000_000_000L, -m, -m, m, -m, m, m, -m, m);
        check(4_000_000_000_000_000_000L, -m, -m, m, -m, m, m);
        check(1, -m, -m, m, m - 1, 1 - m, 1 - m);
        check(1, m, m, m - 1, m, m, m - 1);

        // Random polygons, small and up to the limits
        Random random = new Random(2191);
        for (int round = 0; round < 600; round++) grown(random, 3 + random.nextInt(10), round % 3 == 0 ? 3 : round % 3 == 1 ? 10 : 1_000_000_000);
        for (int round = 0; round < 6; round++) grown(random, 60, 1_000_000_000);
        // Towers with 1,000 corners
        for (int round = 0; round < 4; round++) {
            int[] heights = new int[499];
            for (int i = 0; i < heights.length; i++) heights[i] = 1 + (round < 2 ? random.nextInt(1000) : i % 2 == 0 ? 1000 : 1);
            for (int i = 1; i < heights.length; i++) if (heights[i] == heights[i - 1]) heights[i] = heights[i] % 1000 + 1;
            towers(heights, round % 2 == 0 ? 1 : 4_000_000, round % 2 == 0 ? 0 : -m, round % 2 == 0 ? 0 : -m, round % 2 == 0 ? 1 : 1_900_000);
        }
        // Spirals: the sum on the way is far beyond the range of long
        for (int loops : new int[] {2, 5, 125}) {
            List<long[]> p = spiral(loops, m);
            BigInteger sum = BigInteger.ZERO, most = BigInteger.ZERO;
            for (int i = 0; i < p.size(); i++) {
                long[] a = p.get(i), b = p.get((i + 1) % p.size());
                sum = sum.add(BigInteger.valueOf(a[0] * b[1] - b[0] * a[1]));
                most = most.max(sum);
            }
            if (most.bitLength() <= 63) throw new IllegalStateException("this spiral should pass the limit of long");
            check(p, sum.abs());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
