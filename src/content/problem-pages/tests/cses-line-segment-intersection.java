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
 * Tests for every "public class Main" on the Line Segment Intersection page (run by `npm run problems:verify`).
 * The expected answer comes from separating directions: two segments have no common point exactly if their
 * shadows on one of three directions are apart. That shares no code with the page. It is checked itself on
 * a small grid against a search over all possible crossing points. All approaches get t = 100,000.
 * The program with double fractions (method "meetByFractions") is wrong for large coordinates, and the page
 * says so. It only gets tests with differences up to 2^25, where the page proves it right, and one large
 * test on which its known wrong answer is asserted.
 */
class Tests {
    static int cases = 0;
    static boolean fractions = false;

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

    static void guard(long[] v) {
        if (v.length != 8) throw new IllegalStateException("eight numbers expected");
        for (long c : v) if (c < -1_000_000_000 || c > 1_000_000_000) throw new IllegalStateException("bad coordinate " + c);
        if (v[0] == v[2] && v[1] == v[3] || v[4] == v[6] && v[5] == v[7]) throw new IllegalStateException("a segment is a point");
    }

    /** Are the shadows of the two segments on the direction (ux, uy) apart? Values up to 4 * 10^18. */
    static boolean apart(long[] v, long ux, long uy) {
        long a = v[0] * ux + v[1] * uy, b = v[2] * ux + v[3] * uy, c = v[4] * ux + v[5] * uy, d = v[6] * ux + v[7] * uy;
        return Math.max(a, b) < Math.min(c, d) || Math.max(c, d) < Math.min(a, b);
    }

    static boolean meet(long[] v) {
        long dx = v[2] - v[0], dy = v[3] - v[1], sx = v[6] - v[4], sy = v[7] - v[5];
        return !apart(v, -dy, dx) && !apart(v, -sy, sx) && !apart(v, dx, dy);
    }

    /** Only for tiny grids: look for a common point p1 + (a / b) * (p2 - p1) for all b up to 32. */
    static boolean search(long[] v) {
        for (long b = 1; b <= 32; b++) {
            for (long a = 0; a <= b; a++) {
                long px = v[0] * b + a * (v[2] - v[0]), py = v[1] * b + a * (v[3] - v[1]);      // times b
                long ax = v[4] * b, ay = v[5] * b, bx = v[6] * b, by = v[7] * b;
                long lengths = (bx - ax) * (bx - ax) + (by - ay) * (by - ay);
                long dot = (px - ax) * (bx - ax) + (py - ay) * (by - ay);
                boolean onLine = (bx - ax) * (py - ay) == (by - ay) * (px - ax);
                if (onLine && dot >= 0 && dot <= lengths) return true;
            }
        }
        return false;
    }

    static boolean small(long[] v) {
        long loX = v[0], hiX = v[0], loY = v[1], hiY = v[1];
        for (int i = 2; i < 8; i += 2) {
            loX = Math.min(loX, v[i]);
            hiX = Math.max(hiX, v[i]);
            loY = Math.min(loY, v[i + 1]);
            hiY = Math.max(hiY, v[i + 1]);
        }
        return hiX - loX <= 1 << 25 && hiY - loY <= 1 << 25;
    }

    static void check(List<long[]> all) throws Exception {
        List<long[]> use = new ArrayList<>();
        for (long[] v : all) {
            guard(v);
            if (!fractions || small(v)) use.add(v);
        }
        if (use.isEmpty()) return;
        if (use.size() > 100_000) throw new IllegalStateException("too many tests");
        StringBuilder in = new StringBuilder().append(use.size()).append('\n');
        for (long[] v : use) for (int i = 0; i < 8; i++) in.append(v[i]).append(i == 7 ? '\n' : ' ');
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != use.size()) throw new AssertionError("expected " + use.size() + " lines, got " + got.length);
        for (int i = 0; i < got.length; i++) {
            String want = meet(use.get(i)) ? "YES" : "NO";
            if (!got[i].equals(want)) {
                throw new AssertionError(java.util.Arrays.toString(use.get(i)) + ": expected " + want + " but got " + got[i]);
            }
        }
        cases++;
    }

    static void check(String want, long... v) throws Exception {
        guard(v);
        if (!(meet(v) ? "YES" : "NO").equals(want)) throw new IllegalStateException("bad expected value");
        check(List.of(v));
        // The answer doesn't depend on the order of the points or of the segments.
        check(List.of(new long[] {v[2], v[3], v[0], v[1], v[4], v[5], v[6], v[7]},
            new long[] {v[0], v[1], v[2], v[3], v[6], v[7], v[4], v[5]}, new long[] {v[4], v[5], v[6], v[7], v[0], v[1], v[2], v[3]}));
    }

    static void refuse(long... v) throws Exception {
        try {
            check("NO", v);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("meetByFractions")) fractions = true;
        refuse(1, 1, 1, 1, 2, 2, 3, 3);
        refuse(1, 1, 2, 1, 5, 5, 5, 5);
        refuse(0, 0, 1, 0, 1_000_000_001, 0, 5, 5);

        // Example 1, example 2, dry runs and edge cases
        check("NO", 1, 1, 5, 3, 1, 2, 4, 3);
        check("YES", 1, 1, 5, 3, 1, 1, 4, 3);
        check("YES", 1, 1, 5, 3, 2, 3, 4, 1);
        check("YES", 1, 1, 5, 3, 2, 4, 4, 1);
        check("YES", 1, 1, 5, 3, 3, 2, 7, 4);
        check("YES", 0, 0, 4, 4, 0, 4, 4, 0);
        check("YES", 0, 0, 2, 2, 0, 4, 4, 0);
        check("NO", 0, 0, 1, 1, 0, 4, 4, 0);
        check("NO", 0, 0, 2, 2, 3, 3, 5, 5);
        check("YES", 0, 0, 3, 3, 2, 2, 5, 5);
        check("YES", 0, 0, 2, 2, 2, 2, 5, 5);
        check("YES", 0, 0, 5, 5, 2, 2, 3, 3);
        check("YES", 0, 0, 5, 5, 0, 0, 5, 5);
        check("NO", 0, 0, 0, 3, 0, 4, 0, 9);
        check("YES", 0, 0, 0, 3, 0, 3, 0, 9);
        check("NO", 0, 0, 0, 3, 1, 0, 1, 3);
        check("YES", 0, 0, 4, 0, 2, 0, 2, 5);
        check("NO", 0, 0, 4, 0, 2, 1, 2, 5);
        check("NO", 0, 0, 4, 0, 5, -1, 5, 1);
        check("NO", 0, 0, 4, 4, 3, 0, 4, 1);
        long m = 1_000_000_000;
        check("YES", -m, -m, m, m, -m, m, m, -m);
        check("NO", -m, -m, m, m - 1, -m, -m + 1, m, m);
        check("NO", 0, 0, m, m - 1, m - 1, m - 2, m, -m);
        check("YES", 0, 0, m, m - 1, m, m - 1, m, -m);
        // The stored official tests
        check("YES", 1, 6, 6, 6, 4, 4, m, m);
        if (fractions) {
            String got = run("1\n0 0 1000000000 999999999 999999999 999999998 1000000000 -1000000000\n").trim();
            if (!got.equals("YES")) throw new AssertionError("the page says that this program prints YES here, but got " + got);
        }

        // All pairs of segments in a 4 x 4 grid (240 * 240), also used to check the expected answers
        List<long[]> all = new ArrayList<>();
        for (int code = 0; code < 65_536; code++) {
            long[] v = new long[8];
            for (int i = 0, c = code; i < 8; i++, c /= 4) v[i] = c % 4;
            if (v[0] == v[2] && v[1] == v[3] || v[4] == v[6] && v[5] == v[7]) continue;
            if (code % 7 == 0 && meet(v) != search(v)) throw new IllegalStateException("the two references disagree");
            all.add(v);
        }
        check(all);
        // Random: small, medium, all limits; often with a point on or next to the first segment
        Random random = new Random(2190);
        for (int limit : new int[] {4, 30, 1 << 24, 1_000_000_000}) {
            all = new ArrayList<>();
            while (all.size() < 100_000) {
                long[] v = new long[8];
                for (int i = 0; i < 8; i++) v[i] = random.nextInt(2 * limit + 1) - limit;
                if (all.size() % 3 == 0) {
                    v[4] = (v[0] + v[2]) / 2 + random.nextInt(3) - 1;
                    v[5] = (v[1] + v[3]) / 2 + random.nextInt(3) - 1;
                } else if (all.size() % 3 == 1) {
                    v[4] = v[2] + random.nextInt(3) - 1;
                    v[5] = v[3] + random.nextInt(3) - 1;
                }
                if (v[0] == v[2] && v[1] == v[3] || v[4] == v[6] && v[5] == v[7]) continue;
                if (Math.abs(v[4]) > limit || Math.abs(v[5]) > limit) continue;
                all.add(v);
            }
            check(all);
        }
        // Corners of the allowed square and points next to them
        all = new ArrayList<>();
        long[] ends = {-m, 1 - m, m - 1, m};
        for (int code = 0; code < 65_536; code++) {
            long[] v = new long[8];
            for (int i = 0, c = code; i < 8; i++, c /= 4) v[i] = ends[c % 4];
            if (v[0] == v[2] && v[1] == v[3] || v[4] == v[6] && v[5] == v[7]) continue;
            all.add(v);
        }
        check(all);
        System.out.println("PASS " + cases + " cases");
    }
}
