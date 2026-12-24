import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tests for every "public class Main" on the Convex Hull page (run by `npm run problems:verify`).
 * The points may be printed in any order, so the output is compared as a set, and a point printed twice is
 * an error. For small inputs, a point is inside if it lies strictly in a triangle of three points, or
 * between two points with others strictly on both sides. That shares no code with the page. Large inputs are
 * built around a convex polygon whose border points are known.
 * Slow rungs: the program that tries all pairs (method "tryPairs") gets at most 200 points. The program that
 * wraps around (method "wrap") gets inputs with (points) * (corners) up to 50 million.
 */
class Tests {
    static int cases = 0;
    static boolean pairs = false, wraps = false;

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

    static int turn(long[] a, long[] b, long[] c) {
        return BigInteger.valueOf(b[0] - a[0]).multiply(BigInteger.valueOf(c[1] - a[1]))
            .compareTo(BigInteger.valueOf(b[1] - a[1]).multiply(BigInteger.valueOf(c[0] - a[0])));
    }

    static void guard(List<long[]> p) {
        if (p.size() < 3 || p.size() > 200_000) throw new IllegalStateException("bad n " + p.size());
        Set<Long> seen = new HashSet<>();
        for (long[] q : p) {
            if (Math.abs(q[0]) > 1_000_000_000 || Math.abs(q[1]) > 1_000_000_000) throw new IllegalStateException("bad coordinate");
            if (!seen.add(q[0] * 4_000_000_007L + q[1])) throw new IllegalStateException("a point appears twice");
        }
        for (long[] q : p) if (turn(p.get(0), p.get(1), q) != 0) return;
        throw new IllegalStateException("all points are on one line");
    }

    static String text(long[] q) {
        return q[0] + " " + q[1];
    }

    static void one(List<long[]> p, Set<String> want, long corners) throws Exception {
        if (pairs && p.size() > 200 || wraps && p.size() * corners > 50_000_000) return;
        StringBuilder in = new StringBuilder().append(p.size()).append('\n');
        for (long[] q : p) in.append(q[0]).append(' ').append(q[1]).append('\n');
        String[] got = run(in.toString()).trim().split("\\s+");
        int k = Integer.parseInt(got[0]);
        if (got.length != 2 * k + 1) throw new AssertionError("k = " + k + ", but " + (got.length - 1) + " coordinates");
        Set<String> found = new HashSet<>();
        for (int i = 0; i < k; i++) {
            if (!found.add(got[2 * i + 1] + " " + got[2 * i + 2])) throw new AssertionError("printed twice: " + got[2 * i + 1] + " " + got[2 * i + 2]);
        }
        if (!found.equals(want)) {
            throw new AssertionError("n = " + p.size() + ": expected " + want.size() + " points but got " + k
                + (p.size() < 20 ? "\n" + in + "expected " + new TreeSet<>(want) + "\ngot " + new TreeSet<>(found) : ""));
        }
        cases++;
    }

    static Set<String> reference(List<long[]> p) {
        Set<String> border = new HashSet<>();
        for (long[] q : p) if (!inside(p, q)) border.add(text(q));
        return border;
    }

    static boolean inside(List<long[]> p, long[] q) {
        for (long[] a : p) {
            for (long[] b : p) {
                if (a == b || a == q || b == q) continue;
                int side = turn(a, b, q);
                if (side == 0 && (a[0] - q[0]) * (b[0] - q[0]) + (a[1] - q[1]) * (b[1] - q[1]) < 0) {
                    boolean left = false, right = false;
                    for (long[] c : p) {
                        left |= turn(a, b, c) > 0;
                        right |= turn(a, b, c) < 0;
                    }
                    if (left && right) return true;
                }
                if (side <= 0) continue;
                for (long[] c : p) if (turn(b, c, q) > 0 && turn(c, a, q) > 0) return true;
            }
        }
        return false;
    }

    static List<long[]> list(long... v) {
        List<long[]> p = new ArrayList<>();
        for (int i = 0; i < v.length; i += 2) p.add(new long[] {v[i], v[i + 1]});
        return p;
    }

    static void small(List<long[]> p) throws Exception {
        guard(p);
        one(p, reference(p), p.size());
    }

    static void check(int k, long... v) throws Exception {
        List<long[]> p = list(v);
        guard(p);
        if (reference(p).size() != k) throw new IllegalStateException("bad expected value " + reference(p));
        small(p);
        Collections.reverse(p);
        small(p);
    }

    static void refuse(long... v) throws Exception {
        try {
            small(list(v));
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static long gcd(long a, long b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    /**
     * A convex polygon from steps in all directions up to "most", sorted by angle. Each step is repeated,
     * so that points lie between the corners. The border points and "extra" points well inside are shuffled.
     */
    static void convex(Random random, int most, int repeat, int extra, long scale) throws Exception {
        List<long[]> steps = new ArrayList<>();
        for (int a = -most; a <= most; a++) {
            for (int b = -most; b <= most; b++) if (gcd(Math.abs(a), Math.abs(b)) == 1) steps.add(new long[] {a, b});
        }
        steps.sort((s, t) -> Double.compare(Math.atan2(s[1], s[0]), Math.atan2(t[1], t[0])));
        List<long[]> p = new ArrayList<>();
        Set<String> want = new HashSet<>();
        long x = 0, y = 0, loX = 0, hiX = 0, loY = 0, hiY = 0;
        for (long[] s : steps) {
            for (int k = 0; k < repeat; k++) {
                x += s[0];
                y += s[1];
                p.add(new long[] {x, y});
                loX = Math.min(loX, x);
                hiX = Math.max(hiX, x);
                loY = Math.min(loY, y);
                hiY = Math.max(hiY, y);
            }
        }
        if (x != 0 || y != 0) throw new IllegalStateException("the polygon isn't closed");
        long midX = (loX + hiX) / 2, midY = (loY + hiY) / 2;
        for (long[] q : p) {
            q[0] = (q[0] - midX) * scale;
            q[1] = (q[1] - midY) * scale;
            want.add(text(q));
        }
        // The diamond through the four outermost points is inside; stay in half of it.
        long rx = (hiX - loX) * scale / 4 - 2 * most * scale, ry = (hiY - loY) * scale / 4 - 2 * most * scale;
        if (extra * 2 > rx * ry) throw new IllegalStateException("no room for so many points");
        Set<String> used = new HashSet<>();
        while (used.size() < extra) {
            long[] q = {(long) ((random.nextDouble() - 0.5) * rx), (long) ((random.nextDouble() - 0.5) * ry)};
            if (used.add(text(q))) p.add(q);
        }
        Collections.shuffle(p, random);
        guard(p);
        one(p, want, steps.size());
    }

    /** Points on the four sides of a square and random points strictly inside. */
    static void square(Random random, int onSides, int inside, long half) throws Exception {
        Set<String> want = new HashSet<>(), used = new HashSet<>();
        List<long[]> p = list(-half, -half, half, -half, half, half, -half, half);
        for (long[] q : p) want.add(text(q));
        while (want.size() < onSides) {
            long at = random.nextInt((int) (2 * half + 1)) - half, end = random.nextBoolean() ? half : -half;
            long[] q = random.nextBoolean() ? new long[] {at, end} : new long[] {end, at};
            if (want.add(text(q))) p.add(q);
        }
        while (used.size() < inside) {
            long[] q = {random.nextInt((int) (2 * half - 1)) - half + 1, random.nextInt((int) (2 * half - 1)) - half + 1};
            if (used.add(text(q))) p.add(q);
        }
        Collections.shuffle(p, random);
        guard(p);
        one(p, want, 4);
    }

    public static void main(String[] args) throws Exception {
        for (Method f : Main.class.getDeclaredMethods()) {
            if (f.getName().equals("tryPairs")) pairs = true;
            if (f.getName().equals("wrap")) wraps = true;
        }
        refuse(0, 0, 1, 1);
        refuse(0, 0, 1, 1, 2, 2, 5, 5);
        refuse(0, 0, 1, 1, 0, 1, 1, 1);
        refuse(0, 0, 1, 1, 0, 1_000_000_001);

        // Examples, dry runs and edge cases of the page
        check(4, 2, 1, 2, 5, 3, 3, 4, 3, 4, 4, 6, 3);
        check(5, 0, 0, 2, 0, 4, 0, 1, 1, 3, 2, 4, 4, 2, 4);
        check(3, 0, 0, 5, 1, 2, 7);
        check(8, 0, 0, 1, 0, 2, 0, 0, 1, 1, 1, 2, 1, 0, 2, 1, 2, 2, 2);
        check(5, 0, 0, 0, 1, 0, 2, 0, 3, 5, 1);
        check(5, 5, 0, 5, 1, 5, 2, 5, 3, 0, 1);
        check(5, 0, 0, 1, 1, 2, 2, 3, 0, 1, 0);
        long m = 1_000_000_000;
        check(4, -m, -m, m, -m, m, m, -m, m, 0, 0);
        check(4, -m, -m, m, m - 1, m, m, 0, 0, -m, 1 - m);
        check(5, -m, -m, 0, 0, m, m - 1, m, m, -1, -1);

        // All sets in a 3 x 3 grid, then random small sets
        for (int set = 0; set < 512; set++) {
            List<long[]> p = new ArrayList<>();
            for (int i = 0; i < 9; i++) if ((set >> i & 1) == 1) p.add(new long[] {i % 3, i / 3});
            boolean flat = true;
            for (long[] q : p) if (p.size() > 1 && turn(p.get(0), p.get(1), q) != 0) flat = false;
            if (p.size() >= 3 && !flat) small(p);
        }
        Random random = new Random(2195);
        for (int round = 0; round < 1500; round++) {
            int limit = new int[] {2, 4, 9, 1_000_000_000}[round % 4], n = 3 + random.nextInt(10);
            Set<String> used = new HashSet<>();
            List<long[]> p = new ArrayList<>();
            while (p.size() < n) {
                long[] q = {random.nextInt(2 * limit + 1) - limit, random.nextInt(2 * limit + 1) - limit};
                if (used.add(text(q))) p.add(q);
            }
            boolean flat = true;
            for (long[] q : p) if (turn(p.get(0), p.get(1), q) != 0) flat = false;
            if (!flat) small(p);
        }
        convex(random, 3, 3, 20, 1);
        convex(random, 5, 1, 50, 1000);
        convex(random, 12, 3, 3000, 10);
        convex(random, 40, 1, 20_000, 1000);
        convex(random, 280, 1, 5_000, 50);
        square(random, 100, 80, 1000);
        square(random, 4, 199_996, m);
        square(random, 100_000, 100_000, m);
        square(random, 200_000, 0, 25_000);
        System.out.println("PASS " + cases + " cases");
    }
}
