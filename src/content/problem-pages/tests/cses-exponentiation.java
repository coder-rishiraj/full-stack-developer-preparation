import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Exponentiation page (run by `npm run problems:verify`).
 * The expected values come from BigInteger: the full power for small exponents, modPow for all others.
 * Slow rung: the program that multiplies b times (method "multiply") only gets inputs whose exponents add up
 * to at most 50 million. All others get every input, also n = 200,000 with the exponent that costs the most.
 */
class Tests {
    static final BigInteger MOD = BigInteger.valueOf(1_000_000_007);
    static int cases = 0;
    static long mostSteps = Long.MAX_VALUE;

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

    static void compare(String input, long[] want) throws Exception {
        String printed = run(input).trim();
        String[] got = printed.isEmpty() ? new String[0] : printed.split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("answer " + (i + 1) + ": expected " + want[i] + " but got " + got[i]
                        + (input.length() < 300 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    static long reference(int a, int b) {
        long value = BigInteger.valueOf(a).modPow(BigInteger.valueOf(b), MOD).longValue();
        if (b <= 200 && value != BigInteger.valueOf(a).pow(b).mod(MOD).longValue()) {
            throw new IllegalStateException("the reference is wrong");
        }
        return value;
    }

    /** Each row is {a, b}. */
    static void check(int[]... rows) throws Exception {
        if (rows.length < 1 || rows.length > 200_000) throw new IllegalStateException("bad n");
        long steps = 0;
        long[] want = new long[rows.length];
        StringBuilder in = new StringBuilder().append(rows.length).append('\n');
        for (int i = 0; i < rows.length; i++) {
            int[] r = rows[i];
            if (r.length != 2) throw new IllegalStateException("bad row");
            for (int v : r) if (v < 0 || v > 1_000_000_000) throw new IllegalStateException("bad value " + v);
            steps += r[1];
            in.append(r[0]).append(' ').append(r[1]).append('\n');
        }
        if (steps > mostSteps) return;
        for (int i = 0; i < rows.length; i++) want[i] = reference(rows[i][0], rows[i][1]);
        compare(in.toString(), want);
    }

    static void one(int a, int b, long expected) throws Exception {
        if (reference(a, b) != expected) throw new IllegalStateException("bad expected value");
        check(new int[] {a, b});
    }

    static void refuse(int[]... rows) throws Exception {
        try {
            check(rows);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        if (has("multiply")) mostSteps = 50_000_000;
        int max = 1_000_000_000;
        refuse();
        refuse(new int[] {-1, 2});
        refuse(new int[] {2, -1});
        refuse(new int[] {max + 1, 2});
        refuse(new int[] {2, max + 1});
        refuse(new int[200_001][2]);

        compare("3\n3 4\n2 8\n123 123\n", new long[] {81, 256, 921450052});
        compare("3\n7 13\n10 9\n10 10\n", new long[] {889009735, 1000000000, 999999937});
        one(7, 13, 889009735);
        one(0, 0, 1);
        one(0, 5, 0);
        one(5, 0, 1);
        one(5, 1, 5);
        one(1, max, 1);
        one(max, 2, 49);
        one(max, 1, max);
        one(max, 0, 1);
        one(0, max, 0);
        check(new int[] {max, max});
        check(new int[] {2, max}, new int[] {2, max - 1}, new int[] {3, 939_524_095});

        int[][] grid = new int[31 * 31][];                  // all pairs 0..30
        for (int a = 0; a <= 30; a++) for (int b = 0; b <= 30; b++) grid[31 * a + b] = new int[] {a, b};
        check(grid);
        Random random = new Random(1095);
        for (int round = 0; round < 40; round++) {
            int top = round % 2 == 0 ? 1000 : max;
            int[][] rows = new int[50][];
            for (int i = 0; i < rows.length; i++) rows[i] = new int[] {random.nextInt(max + 1), random.nextInt(top + 1)};
            check(rows);
        }
        int[][] large = new int[200_000][];
        for (int i = 0; i < large.length; i++) large[i] = new int[] {max - i, 939_524_095};
        check(large);
        for (int i = 0; i < large.length; i++) large[i] = new int[] {random.nextInt(max + 1), i % 200};
        check(large);
        System.out.println("PASS " + cases + " cases");
    }
}
