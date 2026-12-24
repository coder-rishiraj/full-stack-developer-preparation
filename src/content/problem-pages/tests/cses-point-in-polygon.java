import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Point in Polygon page (run by `npm run problems:verify`).
 * The expected answers come from a slightly tilted ray that can never hit a corner, calculated with
 * BigInteger. For towers of columns, the answer also follows directly from the heights of the columns.
 * The guard checks that each polygon is simple. All approaches are fast enough for n = m = 1,000.
 * The program that calculates the crossing point with double (method "byCrossingPoint") is wrong for large
 * coordinates, and the page says so. It only gets polygons with a width and height up to 2^25, where the page
 * proves it right, and one large test on which its known wrong answer is asserted.
 */
class Tests {
    static int cases = 0;
    static boolean rounded = false;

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

    static void guard(List<long[]> p, List<long[]> points) {
        if (p.size() < 3 || p.size() > 1000 || points.isEmpty() || points.size() > 1000) throw new IllegalStateException("bad size");
        List<long[]> all = new ArrayList<>(p);
        all.addAll(points);
        for (long[] q : all) {
            if (Math.abs(q[0]) > 1_000_000_000 || Math.abs(q[1]) > 1_000_000_000) throw new IllegalStateException("bad coordinate");
        }
        if (!simple(p)) throw new IllegalStateException("the polygon isn't simple");
    }

    /** A ray in the direction (10^10, 1): it would need a step of 10^10 to the right to climb by 1, so it hits no corner. */
    static String reference(List<long[]> p, long[] q) {
        long[] far = {q[0] + 10_000_000_000L, q[1] + 1};
        boolean inside = false;
        for (int i = 0; i < p.size(); i++) {
            long[] a = p.get(i), b = p.get((i + 1) % p.size());
            if (meet(a, b, q, q)) return "BOUNDARY";
            if (Math.max(a[1], b[1]) < q[1] || Math.min(a[1], b[1]) > q[1] + 1) continue;
            int sideA = turn(q, far, a).signum(), sideB = turn(q, far, b).signum();
            if (sideA != sideB && turn(a, b, q).signum() == (sideB > 0 ? 1 : -1)) inside = !inside;
        }
        return inside ? "INSIDE" : "OUTSIDE";
    }

    static boolean small(List<long[]> p, List<long[]> points) {
        List<long[]> all = new ArrayList<>(p);
        all.addAll(points);
        for (int k = 0; k < 2; k++) {
            long lo = Long.MAX_VALUE, hi = Long.MIN_VALUE;
            for (long[] q : all) {
                lo = Math.min(lo, q[k]);
                hi = Math.max(hi, q[k]);
            }
            if (hi - lo > 1 << 25) return false;
        }
        return true;
    }

    static void one(List<long[]> p, List<long[]> points, String[] want) throws Exception {
        if (rounded && !small(p, points)) return;
        StringBuilder in = new StringBuilder().append(p.size()).append(' ').append(points.size()).append('\n');
        for (long[] q : p) in.append(q[0]).append(' ').append(q[1]).append('\n');
        for (long[] q : points) in.append(q[0]).append(' ').append(q[1]).append('\n');
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " lines, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals(want[i])) {
                throw new AssertionError("n = " + p.size() + ", point " + points.get(i)[0] + " " + points.get(i)[1] + ": expected "
                    + want[i] + " but got " + got[i] + (p.size() < 20 ? "\n" + in : ""));
            }
        }
        cases++;
    }

    static void check(List<long[]> p, List<long[]> points) throws Exception {
        guard(p, points);
        String[] want = new String[points.size()];
        for (int i = 0; i < want.length; i++) want[i] = reference(p, points.get(i));
        one(p, points, want);
        List<long[]> back = new ArrayList<>(p);
        java.util.Collections.reverse(back);
        java.util.Collections.rotate(back, p.size() / 2);
        one(back, points, want);
    }

    static List<long[]> list(long... v) {
        List<long[]> p = new ArrayList<>();
        for (int i = 0; i < v.length; i += 2) p.add(new long[] {v[i], v[i + 1]});
        return p;
    }

    /** want has one letter per point: I, O or B. */
    static void check(String want, List<long[]> p, long... points) throws Exception {
        List<long[]> q = list(points);
        guard(p, q);
        for (int i = 0; i < q.size(); i++) {
            if (reference(p, q.get(i)).charAt(0) != want.charAt(i)) throw new IllegalStateException("bad expected value " + i);
        }
        check(p, q);
    }

    static void refuse(List<long[]> p, long... points) throws Exception {
        try {
            check("O", p, points);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** Corners, points on edges, points next to corners, and random points. */
    static List<long[]> targets(Random random, List<long[]> p, int m, int limit) {
        List<long[]> points = new ArrayList<>();
        while (points.size() < m) {
            long[] a = p.get(random.nextInt(p.size())), b = p.get(random.nextInt(p.size()));
            int j = random.nextInt(p.size());
            long[] c = p.get(j), d = p.get((j + 1) % p.size());
            long[] q = switch (random.nextInt(5)) {
                case 0 -> new long[] {a[0], b[1]};
                case 1 -> new long[] {a[0] + random.nextInt(3) - 1, a[1] + random.nextInt(3) - 1};
                case 2 -> new long[] {(c[0] + d[0]) / 2 + random.nextInt(3) - 1, (c[1] + d[1]) / 2};
                case 3 -> new long[] {random.nextInt(2 * limit + 1) - limit, a[1]};
                default -> new long[] {random.nextInt(2 * limit + 1) - limit, random.nextInt(2 * limit + 1) - limit};
            };
            if (Math.abs(q[0]) <= limit && Math.abs(q[1]) <= limit) points.add(q);
        }
        return points;
    }

    static void grown(Random random, int n, int m, int limit) throws Exception {
        List<long[]> p = new ArrayList<>();
        do {
            p.clear();
            for (int i = 0; i < 3; i++) p.add(new long[] {random.nextInt(2 * limit + 1) - limit, random.nextInt(2 * limit + 1) - limit});
        } while (turn(p.get(0), p.get(1), p.get(2)).signum() == 0);
        for (int tries = 0; tries < 20 * n && p.size() < n; tries++) {
            int i = random.nextInt(p.size());
            p.add(i + 1, new long[] {random.nextInt(2 * limit + 1) - limit, random.nextInt(2 * limit + 1) - limit});
            if (!simple(p)) p.remove(i + 1);
        }
        check(p, targets(random, p, m, limit));
    }

    /** Columns side by side on the ground y = 0; the answers follow from the heights alone. */
    static void towers(Random random, int columns, int most) throws Exception {
        int[] h = new int[columns];
        for (int i = 0; i < columns; i++) {
            h[i] = 1 + random.nextInt(most);
            if (i > 0 && h[i] == h[i - 1]) h[i] = h[i] % most + 1;
        }
        List<long[]> p = list(0, 0, 2L * columns, 0), points = new ArrayList<>();
        for (int i = columns - 1; i >= 0; i--) {
            p.add(new long[] {2L * i + 2, h[i]});
            p.add(new long[] {2L * i, h[i]});
        }
        String[] want = new String[1000];
        for (int k = 0; k < want.length; k++) {
            int x = random.nextInt(2 * columns + 3) - 1, y = random.nextInt(most + 3) - 1;
            points.add(new long[] {x, y});
            int left = x < 1 || x > 2 * columns ? -1 : h[(x - 1) / 2], right = x < 0 || x >= 2 * columns ? -1 : h[x / 2];
            int low = Math.min(left, right), high = Math.max(left, right);
            want[k] = y > 0 && y < low ? "INSIDE" : y < 0 || y > high ? "OUTSIDE" : "BOUNDARY";
            if (!want[k].equals(reference(p, points.get(k)))) throw new IllegalStateException("the two references disagree");
        }
        guard(p, points);
        one(p, points, want);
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
        for (Method f : Main.class.getDeclaredMethods()) if (f.getName().equals("byCrossingPoint")) rounded = true;
        List<long[]> square = list(0, 0, 4, 0, 4, 4, 0, 4);
        refuse(list(0, 0, 4, 4, 4, 0, 0, 4), 9, 9);
        refuse(list(0, 0, 1, 1), 9, 9);
        refuse(square, 1_000_000_001, 0);
        refuse(square);

        // Examples, dry runs and edge cases of the page
        check("IOB", list(1, 1, 4, 2, 3, 5, 1, 4), 2, 3, 3, 1, 1, 3);
        List<long[]> crown = list(0, 0, 6, 0, 6, 4, 3, 2, 0, 4);
        check("IOIOBB", crown, 1, 2, 3, 3, 1, 1, -1, 2, 3, 2, 2, 0);
        check("BBBB", crown, 0, 0, 6, 4, 6, 2, 0, 3);
        check("OOOO", crown, -1, 0, 7, 0, -2, 4, 3, 4);
        check("IOIBOO", list(0, 0, 4, -4, 8, 0, 4, 4), 1, 0, -1, 0, 4, 0, 8, 0, 9, 0, 0, 4);
        check("OIBO", list(0, 0, 3, 0, 3, 2, 5, 2, 5, 4, 0, 4), -1, 2, 1, 2, 4, 2, 4, 1);
        long m = 1_000_000_000;
        List<long[]> large = list(0, 0, m - 1, m, 0, m);
        check("IO", large, m - 2, m - 1, m - 1, m - 1);
        check("IBO", list(-m, -m, m, -m, m, m), 0, -1, 0, 0, 0, 1);
        check("I", list(-m, -m, m, -m, m, m, -m, m), 0, 0);
        if (rounded) {
            String got = run("3 1\n0 0\n999999999 1000000000\n0 1000000000\n999999998 999999999\n").trim();
            if (!got.equals("OUTSIDE")) throw new AssertionError("the page says that this program prints OUTSIDE here, but got " + got);
        }

        Random random = new Random(2192);
        for (int round = 0; round < 900; round++) {
            grown(random, 3 + random.nextInt(10), 60, new int[] {3, 8, 1 << 24, 1_000_000_000}[round % 4]);
        }
        for (int round = 0; round < 20; round++) towers(random, 1 + random.nextInt(30), 1 + 2 + random.nextInt(8));
        towers(random, 499, 1000);
        List<long[]> spiral = spiral(125, m);
        check(spiral, targets(random, spiral, 1000, 1_000_000_000));
        // A zigzag with 1,000 corners: a ray from the left passes hundreds of edges and corners
        List<long[]> comb = new ArrayList<>();
        for (int i = 0; i < 998; i++) comb.add(new long[] {10 * i, i % 2 == 0 ? 0 : 1000});
        comb.add(new long[] {9970, -5});
        comb.add(new long[] {0, -5});
        check(comb, targets(random, comb, 1000, 1_000));
        System.out.println("PASS " + cases + " cases");
    }
}
