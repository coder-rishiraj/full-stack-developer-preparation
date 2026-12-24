import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Exponentiation II page (run by `npm run problems:verify`).
 * If b^c has at most 5000 bits, the expected value comes from the exact exponent (BigInteger.pow and modPow),
 * so it does not rely on Fermat's theorem. Longer exponents are checked with BigInteger.modPow twice, the
 * second time modulo 10^9 + 6, with a = 0 treated as a case of its own.
 * Slow rungs: the program with the full exponent (method "bigPower") only gets inputs whose exponents have at
 * most 20 million bits together and 5000 bits each. The program that repeats a power c times (method "repeat")
 * only gets inputs whose c add up to at most 500,000. The recommended one gets every input, also n = 100,000.
 */
class Tests {
    static final BigInteger MOD = BigInteger.valueOf(1_000_000_007), LESS = BigInteger.valueOf(1_000_000_006);
    static int cases = 0;
    static long mostBits = Long.MAX_VALUE, mostRounds = Long.MAX_VALUE;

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

    /** An upper bound for the number of bits of b^c. */
    static long bits(int b, int c) {
        return b <= 1 ? 1 : (long) (32 - Integer.numberOfLeadingZeros(b)) * c + 1;
    }

    static long reference(int a, int b, int c) {
        BigInteger base = BigInteger.valueOf(a), low = BigInteger.valueOf(b), high = BigInteger.valueOf(c);
        long byFermat = a == 0 ? (b == 0 && c > 0 ? 1 : 0) : base.modPow(low.modPow(high, LESS), MOD).longValue();
        if (bits(b, c) <= 5000 && byFermat != base.modPow(low.pow(c), MOD).longValue()) {
            throw new IllegalStateException("the reference is wrong for " + a + " " + b + " " + c);
        }
        return byFermat;
    }

    /** Each row is {a, b, c}. */
    static void check(int[]... rows) throws Exception {
        if (rows.length < 1 || rows.length > 100_000) throw new IllegalStateException("bad n");
        long bits = 0, longest = 0, rounds = 0;
        long[] want = new long[rows.length];
        StringBuilder in = new StringBuilder().append(rows.length).append('\n');
        for (int i = 0; i < rows.length; i++) {
            int[] r = rows[i];
            if (r.length != 3) throw new IllegalStateException("bad row");
            for (int v : r) if (v < 0 || v > 1_000_000_000) throw new IllegalStateException("bad value " + v);
            bits += bits(r[1], r[2]);
            longest = Math.max(longest, bits(r[1], r[2]));
            rounds += r[2];
            in.append(r[0]).append(' ').append(r[1]).append(' ').append(r[2]).append('\n');
        }
        if (bits > mostBits || mostBits < Long.MAX_VALUE && longest > 5000 || rounds > mostRounds) return;
        for (int i = 0; i < rows.length; i++) want[i] = reference(rows[i][0], rows[i][1], rows[i][2]);
        compare(in.toString(), want);
    }

    static void one(int a, int b, int c, long expected) throws Exception {
        if (reference(a, b, c) != expected) throw new IllegalStateException("bad expected value");
        check(new int[] {a, b, c});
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
        if (has("bigPower")) mostBits = 20_000_000;
        if (has("repeat")) mostRounds = 500_000;
        int max = 1_000_000_000;
        refuse();
        refuse(new int[] {-1, 2, 2});
        refuse(new int[] {2, -1, 2});
        refuse(new int[] {2, 2, max + 1});
        refuse(new int[] {2, 2});
        refuse(new int[100_001][3]);

        compare("3\n3 7 1\n15 2 2\n3 4 5\n", new long[] {2187, 50625, 763327764});
        one(2, 3, 4, reference(2, 81, 1));
        one(2, 100_000, 2, 291251492);
        check(new int[] {2, 10, 10});
        one(0, 0, 0, 0);
        one(0, 0, 5, 1);
        one(0, 5, 0, 0);
        one(0, 7, 3, 0);
        one(7, 0, 0, 7);
        one(7, 0, 5, 1);
        one(7, 5, 0, 7);
        one(1, max, max, 1);
        one(0, max, max, 0);
        one(0, 500_000_003, 2, 0);
        one(0, 500_000_003, max, 0);
        one(0, 2, max, 0);
        check(new int[] {max, max, max});
        check(new int[] {5, 500_000_003, 2}, new int[] {5, 500_000_003, 7}, new int[] {max, 2, 30});

        int[][] grid = new int[9 * 9 * 9][];                // all triples 0..8
        for (int i = 0; i < grid.length; i++) grid[i] = new int[] {i / 81, i / 9 % 9, i % 9};
        check(grid);
        Random random = new Random(1712);
        for (int round = 0; round < 60; round++) {
            int top = round % 3 == 0 ? 12 : round % 3 == 1 ? 150 : max;
            int[][] rows = new int[40][];
            for (int i = 0; i < rows.length; i++) {
                rows[i] = new int[] {random.nextInt(max + 1), random.nextInt(max + 1), random.nextInt(top + 1)};
            }
            check(rows);
        }
        int[][] large = new int[100_000][];
        for (int i = 0; i < large.length; i++) large[i] = new int[] {max - i, max - 2 * i, 939_524_095};
        check(large);
        for (int i = 0; i < large.length; i++) large[i] = new int[] {random.nextInt(max + 1), random.nextInt(max + 1), i % 6};
        check(large);
        System.out.println("PASS " + cases + " cases");
    }
}
