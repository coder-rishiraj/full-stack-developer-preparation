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
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Bouncing Ball Cycle page (run by `npm run problems:verify`).
 * All grids up to 40 x 40 and random grids up to 300 x 300 are compared with a ball that is moved through
 * a marked grid. Large grids are compared with exact BigInteger arithmetic that counts visited diagonal
 * squares instead of crossings, which is a different way to the same number.
 * Slow rungs: moving the ball (method "simulate") skips inputs with more than 5 million steps, and going
 * through the rows (method "countByRows") skips inputs with more than 50 million rows on the shorter side.
 */
class Tests {
    static int cases = 0;
    static boolean cells = false, rows = false;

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

    static boolean same(String a, String b) {
        StringTokenizer x = new StringTokenizer(a), y = new StringTokenizer(b);
        if (x.countTokens() != y.countTokens()) return false;
        while (x.hasMoreTokens()) if (!x.nextToken().equals(y.nextToken())) return false;
        return true;
    }

    /** The guard: every line is a legal grid. */
    static void legal(long[][] ask) {
        if (ask.length < 1 || ask.length > 1000) throw new IllegalStateException("bad t");
        for (long[] q : ask) {
            for (long side : q) if (side < 2 || side > 1_000_000_000) throw new IllegalStateException("bad grid");
        }
    }

    static void check(long[][] ask, String expected) throws Exception {
        legal(ask);
        double steps = 0, shorter = 0;
        StringBuilder s = new StringBuilder().append(ask.length).append('\n');
        for (long[] q : ask) {
            steps += Double.parseDouble(new StringTokenizer(large(q[0], q[1])).nextToken());
            shorter += Math.min(q[0], q[1]);
            s.append(q[0]).append(' ').append(q[1]).append('\n');
        }
        if (cells && steps > 5e6 || rows && shorter > 5e7) return;
        String got = run(s.toString());
        if (!same(got, expected)) {
            throw new AssertionError(s.substring(0, Math.min(200, s.length())) + "expected "
                    + expected.substring(0, Math.min(200, expected.length())) + " but got " + got.substring(0, Math.min(200, got.length())));
        }
        cases += ask.length;
    }

    static void refuse(long n, long m) throws Exception {
        try {
            check(new long[][] {{n, m}}, "");
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** Moves a ball through a grid of marks until it has the first cell and the first direction again. */
    static String small(int n, int m) {
        boolean[][] seen = new boolean[n][m];
        int r = 0, c = 0, dr = 1, dc = 1, steps = 0, count = 0;
        do {
            if (!seen[r][c]) {
                seen[r][c] = true;
                count++;
            }
            r += dr;
            c += dc;
            steps++;
            if (r + dr < 0 || r + dr >= n) dr = -dr;
            if (c + dc < 0 || c + dc >= m) dc = -dc;
        } while (r != 0 || c != 0 || dr != 1 || dc != 1);
        return steps + " " + count + " ";
    }

    /**
     * With g = gcd(n - 1, m - 1), A = (n - 1) / g, B = (m - 1) / g: the grid lines at distance g cut the grid
     * into A * B squares, and the path is one diagonal in each. A diagonal has g - 1 cells inside its square.
     * The other visited cells are half of the (A + 1)(B + 1) line crossings. A and B are never both even, so this
     * number of line crossings is even.
     */
    static String large(long n, long m) {
        BigInteger one = BigInteger.ONE, a = BigInteger.valueOf(n - 1), b = BigInteger.valueOf(m - 1), g = a.gcd(b);
        BigInteger p = a.divide(g), q = b.divide(g);
        BigInteger inside = p.multiply(q).multiply(g.subtract(one));
        BigInteger points = p.add(one).multiply(q.add(one)).shiftRight(1);
        return p.multiply(q).multiply(g).shiftLeft(1) + " " + inside.add(points) + " ";
    }

    static void example(long n, long m, String expected) throws Exception {
        legal(new long[][] {{n, m}});
        if (!same(large(n, m), expected)) throw new IllegalStateException("bad expected value " + n + " " + m);
        if (n * m < 1_000_000 && !same(small((int) n, (int) m), expected)) throw new IllegalStateException("the references differ");
        check(new long[][] {{n, m}}, expected);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("simulate")) cells = true;
            if (m.getName().equals("countByRows")) rows = true;
        }
        refuse(1, 5);                                       // the ball cannot move
        refuse(5, 1);
        refuse(5, 1_000_000_001);
        if (small(3, 4).equals(large(3, 5))) throw new IllegalStateException("the references are too weak");

        check(new long[][] {{3, 4}, {2, 2}, {19, 18}, {42, 1337}}, "12 6\n2 2\n612 171\n109552 28077\n");       // the CSES example
        example(3, 4, "12 6");                              // the dry runs
        example(5, 7, "24 12");
        example(7, 5, "24 12");
        example(4, 5, "24 10");
        example(2, 2, "2 2");
        example(2, 9, "16 9");
        example(3, 3, "4 3");
        example(3, 5, "8 5");
        example(1000, 1000, "1998 1000");
        example(2, 1_000_000_000, "1999999998 1000000000");
        example(1_000_000_000, 1_000_000_000, "1999999998 1000000000");
        example(1_000_000_000, 999_999_999, "1999999994000000004 499999999500000000");
        // Official CSES tests
        example(999_999_999, 500_000_000, "1999999996 999999999");
        example(666_666_667, 1_000_000_000, "3999999996 1999999998");
        check(new long[][] {{81, 70}, {92, 48}, {75, 76}, {95, 23}, {44, 51}, {83, 48}},
                "11040 2835 8554 2208 11100 2850 2068 805 4300 1122 7708 1992");

        for (int n = 2; n <= 40; n++) {                     // every small grid
            long[][] ask = new long[39][];
            StringBuilder s = new StringBuilder();
            for (int m = 2; m <= 40; m++) {
                ask[m - 2] = new long[] {n, m};
                String want = small(n, m);
                if (!same(want, large(n, m))) throw new IllegalStateException("the references differ");
                s.append(want);
            }
            check(ask, s.toString());
        }
        Random random = new Random(3216);
        for (int t = 0; t < 200; t++) {
            int g = 1 + random.nextInt(20), n = 1 + g * (1 + random.nextInt(280 / g)), m = 1 + g * (1 + random.nextInt(280 / g));
            check(new long[][] {{n, m}}, small(n, m));
        }
        for (long limit : new long[] {40_000, 1_000_000_000}) {
            long[][] ask = new long[1000][];
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 1000; i++) {
                long g = i % 3 == 0 ? 1 : 1 + (long) (Math.pow(limit - 1, random.nextDouble()) - 1), most = (limit - 1) / g;
                long n = 1 + g * (1 + (long) (random.nextDouble() * (most - 1))), m = 1 + g * (1 + (long) (random.nextDouble() * (most - 1)));
                ask[i] = new long[] {n, m};
                s.append(large(n, m));
            }
            check(ask, s.toString());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
