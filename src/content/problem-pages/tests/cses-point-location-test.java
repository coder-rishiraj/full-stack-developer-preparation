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
 * Tests for every "public class Main" on the Point Location Test page (run by `npm run problems:verify`).
 * The expected side comes from the determinant of the three points in BigInteger, written with the plain
 * coordinates and not with differences. All approaches are fast, so all of them get t = 100,000.
 * The program that compares slopes as double (method "compareSlopes") is wrong for large coordinates, and
 * the page says so. It only gets tests whose differences are at most 2^25, where the page proves it right,
 * and one large test on which its known wrong answer is asserted.
 */
class Tests {
    static int cases = 0;
    static boolean slopes = false;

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
        if (v.length != 6) throw new IllegalStateException("six numbers expected");
        for (long c : v) if (c < -1_000_000_000 || c > 1_000_000_000) throw new IllegalStateException("bad coordinate " + c);
        if (v[0] == v[2] && v[1] == v[3]) throw new IllegalStateException("p1 = p2");
    }

    static BigInteger mul(long a, long b) {
        return BigInteger.valueOf(a).multiply(BigInteger.valueOf(b));
    }

    static String side(long[] v) {
        BigInteger d = mul(v[0], v[3]).subtract(mul(v[2], v[1])).add(mul(v[2], v[5])).subtract(mul(v[4], v[3]))
            .add(mul(v[4], v[1])).subtract(mul(v[0], v[5]));
        return d.signum() > 0 ? "LEFT" : d.signum() < 0 ? "RIGHT" : "TOUCH";
    }

    static boolean small(long[] v) {
        long limit = 1L << 25;
        return Math.abs(v[2] - v[0]) <= limit && Math.abs(v[3] - v[1]) <= limit
            && Math.abs(v[4] - v[0]) <= limit && Math.abs(v[5] - v[1]) <= limit;
    }

    static void check(List<long[]> all) throws Exception {
        List<long[]> use = new ArrayList<>();
        for (long[] v : all) {
            guard(v);
            if (!slopes || small(v)) use.add(v);
        }
        if (use.isEmpty()) return;
        if (use.size() > 100_000) throw new IllegalStateException("too many tests");
        StringBuilder in = new StringBuilder().append(use.size()).append('\n');
        for (long[] v : use) {
            for (int i = 0; i < 6; i++) in.append(v[i]).append(i == 5 ? '\n' : ' ');
        }
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != use.size()) throw new AssertionError("expected " + use.size() + " lines, got " + got.length);
        for (int i = 0; i < got.length; i++) {
            String want = side(use.get(i));
            if (!got[i].equals(want)) {
                throw new AssertionError(java.util.Arrays.toString(use.get(i)) + ": expected " + want + " but got " + got[i]);
            }
        }
        cases++;
    }

    static void check(String want, long... v) throws Exception {
        guard(v);
        if (!side(v).equals(want)) throw new IllegalStateException("bad expected value");
        check(List.of(v));
    }

    static void refuse(long... v) throws Exception {
        try {
            check("TOUCH", v);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("compareSlopes")) slopes = true;
        refuse(1, 1, 1, 1, 2, 2);
        refuse(0, 0, 1, 0, 1_000_000_001, 0);
        refuse(0, 0, 1, 0, 1);

        // Example 1, example 2 (five directions), dry runs and edge cases
        check(List.of(new long[] {1, 1, 5, 3, 2, 3}, new long[] {1, 1, 5, 3, 4, 1}, new long[] {1, 1, 5, 3, 3, 2}));
        check(List.of(new long[] {5, 3, 1, 1, 2, 3}, new long[] {5, 3, 1, 1, 7, 1}, new long[] {2, 0, 2, 4, 1, 1},
            new long[] {2, 4, 2, 0, 1, 1}, new long[] {0, 0, -3, 0, 5, 0}));
        check("LEFT", 1, 1, 5, 3, 2, 3);
        check("RIGHT", 5, 3, 1, 1, 2, 3);
        check("LEFT", 5, 3, 1, 1, 7, 1);
        check("LEFT", 2, 0, 2, 4, 1, 1);
        check("RIGHT", 2, 4, 2, 0, 1, 1);
        check("TOUCH", 0, 0, -3, 0, 5, 0);
        check("TOUCH", 1, 1, 5, 3, 1, 1);
        check("TOUCH", 1, 1, 5, 3, 5, 3);
        check("TOUCH", 1, 1, 5, 3, 9, 5);
        check("TOUCH", 1, 1, 5, 3, -3, -1);
        check("LEFT", 0, 0, 4, 0, 0, 1);
        check("RIGHT", 0, 0, -4, 0, 0, 1);
        check("RIGHT", 0, 0, 1_000_000_000, 999_999_999, 999_999_999, 999_999_998);
        check("LEFT", -1_000_000_000, -1_000_000_000, 1_000_000_000, -1_000_000_000, 1_000_000_000, 1_000_000_000);
        check("RIGHT", -1_000_000_000, -1_000_000_000, -1_000_000_000, 1_000_000_000, 1_000_000_000, 1_000_000_000);
        check("TOUCH", -1_000_000_000, -1_000_000_000, 1_000_000_000, 1_000_000_000, 0, 0);
        // The stored official tests
        check("RIGHT", 0, 1_000_000_000, 1, -1_000_000_000, 0, 999_999_999);
        if (slopes) {
            String got = run("1\n0 0 1000000000 999999999 999999999 999999998\n").trim();
            if (!got.equals("TOUCH")) throw new AssertionError("the page says that this program prints TOUCH here, but got " + got);
        }

        // All small positions
        List<long[]> all = new ArrayList<>();
        for (int code = 0; code < 15_625; code++) {
            long[] v = new long[6];
            for (int i = 0, c = code; i < 6; i++, c /= 5) v[i] = c % 5 - 2;
            if (v[0] != v[2] || v[1] != v[3]) all.add(v);
        }
        check(all);
        // Random: small, medium, all limits, and points next to the line
        Random random = new Random(2189);
        for (int limit : new int[] {3, 50, 1 << 24, 1_000_000_000}) {
            all = new ArrayList<>();
            while (all.size() < 100_000) {
                long[] v = new long[6];
                for (int i = 0; i < 6; i++) v[i] = random.nextInt(2 * limit + 1) - limit;
                if (all.size() % 3 == 0) {                          // p3 close to the middle or to p2
                    v[4] = (v[0] + v[2]) / 2 + random.nextInt(3) - 1;
                    v[5] = (v[1] + v[3]) / 2 + random.nextInt(3) - 1;
                }
                if (v[0] == v[2] && v[1] == v[3] || Math.abs(v[4]) > limit || Math.abs(v[5]) > limit) continue;
                all.add(v);
            }
            check(all);
        }
        // Every choice of corners of the allowed square
        all = new ArrayList<>();
        long[] ends = {-1_000_000_000, -999_999_999, 0, 999_999_999, 1_000_000_000};
        for (int code = 0; code < 15_625; code++) {
            long[] v = new long[6];
            for (int i = 0, c = code; i < 6; i++, c /= 5) v[i] = ends[c % 5];
            if (v[0] != v[2] || v[1] != v[3]) all.add(v);
        }
        check(all);
        System.out.println("PASS " + cases + " cases");
    }
}
