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
 * Tests for every "public class Main" on the Bouncing Ball Steps page (run by `npm run problems:verify`).
 * Small grids are compared with a list of all rows and columns of one trip there and back, where every
 * wall contact is looked up step by step. Large values are compared with exact BigInteger arithmetic.
 * Slow rungs: moving cell by cell (method "simulate") skips inputs with more than 20 million steps, and
 * moving from wall to wall (method "bounce") skips inputs with more than 20 million wall contacts.
 */
class Tests {
    static int cases = 0;
    static boolean cells = false, walls = false;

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

    /** The guard: every line is a legal question. */
    static void legal(long[][] ask) {
        if (ask.length < 1 || ask.length > 1000) throw new IllegalStateException("bad t");
        for (long[] q : ask) {
            if (q[0] < 2 || q[0] > 1_000_000_000 || q[1] < 2 || q[1] > 1_000_000_000) throw new IllegalStateException("bad grid");
            if (q[2] < 0 || q[2] > 1_000_000_000_000_000_000L) throw new IllegalStateException("bad k");
        }
    }

    static void check(long[][] ask, String expected) throws Exception {
        legal(ask);
        double steps = 0, contacts = 0;
        StringBuilder s = new StringBuilder().append(ask.length).append('\n');
        for (long[] q : ask) {
            steps += q[2];
            contacts += (double) q[2] / (q[0] - 1) + (double) q[2] / (q[1] - 1);
            s.append(q[0]).append(' ').append(q[1]).append(' ').append(q[2]).append('\n');
        }
        if (cells && steps > 2e7 || walls && contacts > 2e7) return;
        String got = run(s.toString());
        if (!same(got, expected)) {
            throw new AssertionError(s.substring(0, Math.min(200, s.length())) + "expected "
                    + expected.substring(0, Math.min(200, expected.length())) + " but got " + got.substring(0, Math.min(200, got.length())));
        }
        cases += ask.length;
    }

    static void refuse(long n, long m, long k) throws Exception {
        try {
            check(new long[][] {{n, m, k}}, "");
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** 1, 2, ..., n, n - 1, ..., 2: one trip there and back. */
    static List<Integer> trip(int n) {
        List<Integer> trip = new ArrayList<>();
        for (int i = 1; i <= n; i++) trip.add(i);
        for (int i = n - 1; i >= 2; i--) trip.add(i);
        return trip;
    }

    static String small(int n, int m, int k) {
        List<Integer> rows = trip(n), cols = trip(m);
        int changes = 0;
        for (int t = 1; t <= k; t++) {
            int r = rows.get(t % rows.size()), c = cols.get(t % cols.size());
            if (r == 1 || r == n || c == 1 || c == m) changes++;
        }
        return rows.get(k % rows.size()) + " " + cols.get(k % cols.size()) + " " + changes + " ";
    }

    /** Distance to the nearest multiple of 2(n - 1), plus one, and hits counted with exact numbers. */
    static String large(long[] q) {
        BigInteger a = BigInteger.valueOf(q[0] - 1), b = BigInteger.valueOf(q[1] - 1), k = BigInteger.valueOf(q[2]);
        StringBuilder s = new StringBuilder();
        for (BigInteger side : new BigInteger[] {a, b}) {
            BigInteger lap = side.shiftLeft(1), t = k.mod(lap);
            s.append(t.min(lap.subtract(t)).add(BigInteger.ONE)).append(' ');
        }
        BigInteger corner = a.multiply(b).divide(a.gcd(b));
        return s.append(k.divide(a).add(k.divide(b)).subtract(k.divide(corner))).append(' ').toString();
    }

    static void example(long n, long m, long k, String expected) throws Exception {
        long[] q = {n, m, k};
        legal(new long[][] {q});
        if (!same(large(q), expected)) throw new IllegalStateException("bad expected value " + n + " " + m + " " + k);
        if (k + n + m < 100_000 && !same(small((int) n, (int) m, (int) k), expected)) throw new IllegalStateException("the references differ");
        check(new long[][] {q}, expected);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("simulate")) cells = true;
            if (m.getName().equals("bounce")) walls = true;
        }
        refuse(1, 4, 3);                                    // no room to move
        refuse(3, 1_000_000_001, 3);
        refuse(3, 4, -1);
        refuse(3, 4, 1_000_000_000_000_000_001L);

        check(new long[][] {{3, 4, 0}, {3, 4, 1}, {3, 4, 2}, {3, 4, 3}, {3, 4, 4}, {42, 1337, 123456789}},
                "1 1 0\n2 2 0\n3 3 1\n2 4 2\n1 3 3\n34 300 3101295\n");         // the CSES example
        example(42, 1337, 123456789, "34 300 3101295");
        example(3, 4, 4, "1 3 3");
        example(3, 4, 6, "3 1 4");                          // a corner counts once
        example(3, 4, 7, "2 2 4");                          // the dry runs
        example(3, 4, 12, "1 1 8");
        example(3, 5, 4, "1 5 2");
        example(2, 2, 0, "1 1 0");
        example(2, 2, 1, "2 2 1");
        example(2, 2, 1_000_000_000_000_000_000L, "1 1 1000000000000000000");
        example(2, 1_000_000_000, 1_000_000_000_000_000_000L, "1 999999999 1000000000000000000");
        example(1_000_000_000, 1_000_000_000, 999_999_999, "1000000000 1000000000 1");
        example(1_000_000_000, 999_999_999, 1_000_000_000_000_000_000L, "999999999 5 2000000002");
        example(1_000_000_000, 1_000_000_000, 0, "1 1 0");
        example(3, 4, 999_999_999_999_999_999L, "2 4 666666666666666666");
        // Lines of the official CSES tests
        check(new long[][] {{10, 7, 73}, {4, 7, 49}, {7, 6, 50}, {5, 7, 13}, {8, 8, 8}, {10, 7, 51}, {8, 6, 84}},
                "2 2 16 2 2 16 3 1 17 4 2 4 7 7 1 4 4 11 1 5 26");
        check(new long[][] {{81, 70, 744363}, {48, 75, 614242}, {95, 23, 812855}, {44, 51, 665713}},
                "44 10 19957 47 43 21192 58 2 44808 14 14 28486");

        for (int n = 2; n <= 12; n++) {                     // every small grid, more than one full lap
            for (int m = 2; m <= 12; m++) {
                long[][] ask = new long[300][];
                StringBuilder s = new StringBuilder();
                for (int k = 0; k < 300; k++) {
                    ask[k] = new long[] {n, m, k};
                    String want = small(n, m, k);
                    if (!same(want, large(ask[k]))) throw new IllegalStateException("the references differ");
                    s.append(want);
                }
                check(ask, s.toString());
            }
        }
        Random random = new Random(3215);
        long[] gridLimits = {5, 60, 40_000, 1_000_000_000}, stepLimits = {100, 15_000, 1_000_000_000_000L, 1_000_000_000_000_000_000L};
        for (long grid : gridLimits) {
            for (long limit : stepLimits) {
                long[][] ask = new long[1000][];
                StringBuilder s = new StringBuilder();
                for (int i = 0; i < 1000; i++) {
                    long n = 2 + (long) (random.nextDouble() * (grid - 1)), m = i % 10 == 0 ? n : 2 + (long) (random.nextDouble() * (grid - 1));
                    ask[i] = new long[] {n, m, i % 7 == 0 ? limit : (long) (random.nextDouble() * limit)};
                    s.append(large(ask[i]));
                }
                check(ask, s.toString());
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
