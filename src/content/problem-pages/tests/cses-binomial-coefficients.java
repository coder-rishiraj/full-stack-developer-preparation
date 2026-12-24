import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Binomial Coefficients page (run by `npm run problems:verify`).
 * Rows up to 200 are compared with Pascal's triangle in exact BigInteger numbers. Larger values are built from
 * the prime factors of the binomial coefficient (Legendre's formula), so without factorials and without any
 * division modulo a prime.
 * Slow rungs: the program with the whole triangle (method "triangle") only gets a up to 2000. The program with
 * one product per question (method "product") only gets inputs with at most 20 million factors in total. The
 * others get every input, also n = 100,000 questions with a up to 1,000,000.
 */
class Tests {
    static final long MOD = 1_000_000_007;
    static int cases = 0, largestA = Integer.MAX_VALUE;
    static long mostSteps = Long.MAX_VALUE;
    static final BigInteger[][] exact = new BigInteger[201][];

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

    /** a over b modulo MOD from its prime factors. */
    static long byPrimes(int a, int b) {
        boolean[] composite = new boolean[a + 1];
        long result = 1;
        for (int p = 2; p <= a; p++) {
            if (composite[p]) continue;
            for (long m = (long) p * p; m <= a; m += p) composite[(int) m] = true;
            int count = 0;
            for (long q = p; q <= a; q *= p) count += (int) (a / q - b / q - (a - b) / q);
            for (int i = 0; i < count; i++) result = result * p % MOD;
        }
        return result;
    }

    static long reference(int a, int b) {
        if (a > 200) return byPrimes(a, b);
        long value = exact[a][b].mod(BigInteger.valueOf(MOD)).longValue();
        if (value != byPrimes(a, b)) throw new IllegalStateException("the reference is wrong");
        return value;
    }

    /** Each row is {a, b}. */
    static void check(int[]... rows) throws Exception {
        long[] want = new long[rows.length];
        guard(rows);
        if (skip(rows)) return;
        for (int i = 0; i < rows.length; i++) want[i] = reference(rows[i][0], rows[i][1]);
        compare(text(rows), want);
    }

    static void guard(int[][] rows) {
        if (rows.length < 1 || rows.length > 100_000) throw new IllegalStateException("bad n");
        for (int[] r : rows) {
            if (r.length != 2 || r[1] < 0 || r[1] > r[0] || r[0] > 1_000_000) throw new IllegalStateException("bad row");
        }
    }

    static boolean skip(int[][] rows) {
        long steps = 0;
        int a = 0;
        for (int[] r : rows) {
            steps += Math.min(r[1], r[0] - r[1]);
            a = Math.max(a, r[0]);
        }
        return steps > mostSteps || a > largestA;
    }

    static String text(int[][] rows) {
        StringBuilder in = new StringBuilder().append(rows.length).append('\n');
        for (int[] r : rows) in.append(r[0]).append(' ').append(r[1]).append('\n');
        return in.toString();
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
        if (has("triangle")) largestA = 2000;
        if (has("product")) mostSteps = 20_000_000;
        for (int a = 0; a <= 200; a++) {
            exact[a] = new BigInteger[a + 1];
            for (int b = 0; b <= a; b++) {
                exact[a][b] = b == 0 || b == a ? BigInteger.ONE : exact[a - 1][b - 1].add(exact[a - 1][b]);
            }
        }
        int max = 1_000_000;
        refuse();
        refuse(new int[] {3, 4});
        refuse(new int[] {3, -1});
        refuse(new int[] {max + 1, 1});
        refuse(new int[100_001][2]);

        compare("3\n5 3\n8 1\n9 5\n", new long[] {10, 8, 126});
        one(5, 3, 10);
        one(0, 0, 1);
        one(7, 0, 1);
        one(7, 7, 1);
        one(1, 0, 1);
        one(1, 1, 1);
        one(6, 3, 20);
        one(33, 16, 166803103);
        one(34, 17, 333606206);
        one(max, 0, 1);
        one(max, max, 1);
        one(max, 1, max);
        one(max, max - 1, max);
        check(new int[] {max, max / 2});
        check(new int[] {2000, 1000}, new int[] {2000, 3}, new int[] {1999, 1998});

        int[][] grid = new int[61 * 62 / 2][];              // all pairs with a up to 60
        for (int a = 0, i = 0; a <= 60; a++) for (int b = 0; b <= a; b++) grid[i++] = new int[] {a, b};
        check(grid);
        Random random = new Random(1079);
        for (int round = 0; round < 30; round++) {
            int top = round % 2 == 0 ? 200 : 2000;
            int[][] rows = new int[40][];
            for (int i = 0; i < rows.length; i++) {
                int a = random.nextInt(top + 1);
                rows[i] = new int[] {a, random.nextInt(a + 1)};
            }
            check(rows);
        }

        int[][] few = new int[25][];                        // 25 large questions, asked 4000 times each
        long[] value = new long[few.length];
        for (int i = 0; i < few.length; i++) {
            int a = max - random.nextInt(i < 20 ? 1000 : max);
            few[i] = new int[] {a, i % 2 == 0 ? a / 2 : random.nextInt(a + 1)};
        }
        check(few);
        int[][] large = new int[100_000][];
        long[] want = new long[large.length];
        if (largestA >= max && mostSteps == Long.MAX_VALUE) {
            for (int i = 0; i < few.length; i++) value[i] = reference(few[i][0], few[i][1]);
            for (int i = 0; i < large.length; i++) {
                int k = random.nextInt(few.length);
                large[i] = few[k];
                want[i] = value[k];
            }
            guard(large);
            compare(text(large), want);
        }
        for (int i = 0; i < large.length; i++) {            // many small questions, for every program
            int a = random.nextInt(201);
            large[i] = new int[] {a, random.nextInt(a + 1)};
            want[i] = exact[large[i][0]][large[i][1]].mod(BigInteger.valueOf(MOD)).longValue();
        }
        guard(large);
        compare(text(large), want);
        System.out.println("PASS " + cases + " cases");
    }
}
