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
 * Tests for every "public class Main" on the Polygon Lattice Points page (run by `npm run problems:verify`).
 * Small polygons are checked by looking at every point, with a slightly tilted ray in BigInteger. For towers
 * of columns, the numbers follow from the heights, also for n = 100,000. Only the large spiral is
 * calculated with the formula, but with BigInteger.
 * Slow rungs: the program that tests each point (method "testEachPoint") gets inputs with at most 3 million
 * pairs of a point and an edge. The program that goes column by column (method "columnByColumn") gets
 * coordinates up to 10^6 and at most 3 million pairs of a column and an edge.
 * The guard compares all pairs of edges up to n = 1,000. Longer towers are simple by construction.
 */
class Tests {
    static int cases = 0;
    static boolean points = false, columns = false;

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
        if (p.size() < 3 || p.size() > 100_000) throw new IllegalStateException("bad size");
        for (long[] q : p) {
            if (Math.abs(q[0]) > 1_000_000_000 || Math.abs(q[1]) > 1_000_000_000) throw new IllegalStateException("bad coordinate");
        }
        if (p.size() <= 1000 && !simple(p)) throw new IllegalStateException("the polygon isn't simple");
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

    static void one(List<long[]> p, String want) throws Exception {
        long[] lo = p.get(0).clone(), hi = lo.clone();
        for (long[] q : p) {
            for (int k = 0; k < 2; k++) {
                lo[k] = Math.min(lo[k], q[k]);
                hi[k] = Math.max(hi[k], q[k]);
            }
        }
        double width = hi[0] - lo[0] + 1, height = hi[1] - lo[1] + 1, n = p.size();
        if (points && width * height * n > 3e6) return;
        if (columns && (width * n > 3e6 || Math.max(width, height) > 1e6)) return;
        StringBuilder in = new StringBuilder().append(p.size()).append('\n');
        for (long[] q : p) in.append(q[0]).append(' ').append(q[1]).append('\n');
        String got = run(in.toString()).trim().replaceAll("\\s+", " ");
        if (!got.equals(want)) {
            throw new AssertionError("n = " + p.size() + ": expected " + want + " but got " + got + (p.size() < 20 ? "\n" + in : ""));
        }
        cases++;
    }

    static void check(List<long[]> p, String want) throws Exception {
        guard(p);
        one(p, want);
        List<long[]> back = new ArrayList<>(p);
        java.util.Collections.reverse(back);
        java.util.Collections.rotate(back, p.size() / 2);
        one(back, want);
        List<long[]> mirror = new ArrayList<>();                         // x and y swapped: the same numbers
        for (long[] q : p) mirror.add(new long[] {q[1], q[0]});
        one(mirror, want);
    }

    static String count(List<long[]> p) {
        long lo = 1_000, hi = -1_000, inside = 0, border = 0;
        for (long[] q : p) {
            lo = Math.min(lo, Math.min(q[0], q[1]));
            hi = Math.max(hi, Math.max(q[0], q[1]));
        }
        for (long x = lo; x <= hi; x++) {
            for (long y = lo; y <= hi; y++) {
                String place = reference(p, new long[] {x, y});
                if (place.equals("INSIDE")) inside++;
                if (place.equals("BOUNDARY")) border++;
            }
        }
        return inside + " " + border;
    }

    static List<long[]> list(long... v) {
        List<long[]> p = new ArrayList<>();
        for (int i = 0; i < v.length; i += 2) p.add(new long[] {v[i], v[i + 1]});
        return p;
    }

    static void small(String want, long... v) throws Exception {
        List<long[]> p = list(v);
        guard(p);
        if (!count(p).equals(want)) throw new IllegalStateException("bad expected value: " + count(p));
        check(p, want);
    }

    static void refuse(long... v) throws Exception {
        try {
            check(list(v), "0 0");
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void grown(Random random, int n, int limit) throws Exception {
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
        check(p, count(p));
    }

    /** Columns side by side, each one "width" wide. All points are counted from the heights. */
    static void towers(Random random, int count, long width, int most, long unit, long x0, long y0) throws Exception {
        long[] h = new long[count];
        for (int i = 0; i < count; i++) {
            h[i] = 1 + random.nextInt(most);
            if (i > 0 && h[i] * unit == h[i - 1]) h[i] = h[i] % most + 1;
            h[i] *= unit;
        }
        List<long[]> p = list(x0, y0, x0 + width * count, y0);
        long all = h[0] + 1 + h[count - 1] + 1, border = 2 * width * count + h[0] + h[count - 1];
        for (int i = count - 1; i >= 0; i--) {
            p.add(new long[] {x0 + width * (i + 1), y0 + h[i]});
            p.add(new long[] {x0 + width * i, y0 + h[i]});
            all += (width - 1) * (h[i] + 1);
            if (i > 0) {
                all += Math.max(h[i], h[i - 1]) + 1;
                border += Math.abs(h[i] - h[i - 1]);
            }
        }
        check(p, (all - border) + " " + border);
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
        for (Method f : Main.class.getDeclaredMethods()) {
            if (f.getName().equals("testEachPoint")) points = true;
            if (f.getName().equals("columnByColumn")) columns = true;
        }
        refuse(0, 0, 4, 4, 4, 0, 0, 4);
        refuse(0, 0, 1, 1);
        refuse(0, 0, 1_000_000_001, 0, 0, 1);

        // Examples, dry runs and edge cases of the page
        small("6 8", 1, 1, 5, 3, 3, 5, 1, 4);
        small("2 14", 0, 0, 4, 0, 4, 3, 2, 1, 0, 3);
        small("0 3", 0, 0, 1, 0, 0, 1);
        small("0 3", 0, 0, 2, 1, 3, 2);
        small("0 4", 0, 0, 1, 0, 1, 1, 0, 1);
        small("6 14", 0, 0, 2, 0, 4, 0, 4, 3, 0, 3);
        small("0 16", 0, 0, 3, 0, 3, 3, 2, 3, 2, 1, 1, 1, 1, 3, 0, 3);
        small("1 4", -1, 0, 0, -1, 1, 0, 0, 1);
        long m = 1_000_000_000;
        check(list(-m, -m, m, -m, m, m, -m, m), "3999999996000000001 8000000000");
        check(list(m, 0, 0, m, -m, 0, 0, -m), "1999999998000000001 4000000000");
        check(list(-m, -m, m, m - 1, 1 - m, 1 - m), "0 3");
        check(list(m, m, m - 1, m, m, m - 1), "0 3");

        // Random polygons: every point is tested
        Random random = new Random(2193);
        for (int round = 0; round < 400; round++) grown(random, 3 + random.nextInt(10), 3 + round % 8);
        // Towers, from small to the limits
        for (int round = 0; round < 40; round++) towers(random, 1 + random.nextInt(20), 1 + random.nextInt(4), 9, 1 + random.nextInt(2), -20, -9);
        towers(random, 300, 2, 1000, 900, -300, -400_000);
        towers(random, 49_999, 40_000, 100_000, 20_000, -m, -m);
        towers(random, 49_999, 40_000, 100_000, 1, -m, 0);
        // A spiral whose signed sum leaves the range of long on the way
        for (int loops : new int[] {2, 125}) {
            List<long[]> p = spiral(loops, m);
            BigInteger sum = BigInteger.ZERO, border = BigInteger.ZERO;
            for (int i = 0; i < p.size(); i++) {
                long[] a = p.get(i), b = p.get((i + 1) % p.size());
                sum = sum.add(BigInteger.valueOf(a[0] * b[1] - b[0] * a[1]));
                border = border.add(BigInteger.valueOf(b[0] - a[0]).gcd(BigInteger.valueOf(b[1] - a[1])));
            }
            check(p, sum.abs().subtract(border).add(BigInteger.TWO).shiftRight(1) + " " + border);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
