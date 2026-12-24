import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Replace with Difference page (run by `npm run problems:verify`).
 * Many answers are right, so the test plays the printed operations: both numbers must be there, and a single 0 must remain.
 * Whether an input is solvable comes from a BigInteger whose bits are the possible sums. For all inputs with up to 4 numbers
 * from 1 to 5, the test compares this rule with a search over all orders of operations.
 * Slow rungs: the program that tries all operations (method "play") gets up to 5 numbers and a few inputs with 6.
 * The program that tries all splits (method "split") gets up to 18 numbers. The others get 1000 numbers, also the inputs
 * that need the most steps: many equal numbers and no solution.
 */
class Tests {
    static int cases = 0;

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

    static void guard(int... x) {
        if (x.length < 2 || x.length > 1000) throw new IllegalStateException("bad n");
        for (int v : x) if (v < 1 || v > 1000) throw new IllegalStateException("bad value " + v);
    }

    static void expectBad(int... x) {
        try {
            guard(x);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted " + Arrays.toString(x));
    }

    static boolean solvable(int[] x) {
        int total = 0;
        BigInteger sums = BigInteger.ONE;
        for (int v : x) {
            total += v;
            sums = sums.or(sums.shiftLeft(v));
        }
        return total % 2 == 0 && sums.testBit(total / 2);
    }

    /** Can 0 be reached? Tries every operation. */
    static boolean anyOrder(int[] x, int size) {
        if (size == 1) return x[0] == 0;
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < i; j++) {
                int[] next = Arrays.copyOf(x, size);
                next[j] = Math.abs(x[i] - x[j]);
                next[i] = x[size - 1];
                if (anyOrder(next, size - 1)) return true;
            }
        }
        return false;
    }

    static void check(int... x) throws Exception {
        guard(x);
        StringBuilder input = new StringBuilder().append(x.length).append('\n');
        for (int v : x) input.append(v).append(' ');
        String[] out = run(input.append('\n').toString()).trim().split("\\s+");
        cases++;
        String name = x.length <= 20 ? Arrays.toString(x) : "n = " + x.length;
        boolean can = solvable(x);
        if (out.length == 1) {
            if (can || !out[0].equals("-1")) throw new AssertionError(name + ": there is a solution, but the output is " + out[0]);
            return;
        }
        if (!can) throw new AssertionError(name + ": there is no solution");
        if (out.length != 2 * (x.length - 1)) throw new AssertionError(name + ": wrong number of operations");
        int[] count = new int[1_000_001];
        for (int v : x) count[v]++;
        int result = -1;
        for (int i = 0; i < out.length; i += 2) {
            int a = Integer.parseInt(out[i]), b = Integer.parseInt(out[i + 1]);
            if (count[a]-- == 0 || count[b]-- == 0) throw new AssertionError(name + ": " + a + " or " + b + " is not there");
            result = Math.abs(a - b);
            count[result]++;
        }
        if (result != 0) throw new AssertionError(name + ": " + result + " remains");
    }

    static int[] filled(int n, int value) {
        int[] x = new int[n];
        Arrays.fill(x, value);
        return x;
    }

    public static void main(String[] args) throws Exception {
        boolean play = false, split = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("play")) play = true;
            if (m.getName().equals("split")) split = true;
        }
        expectBad(5);
        expectBad(0, 1);
        expectBad(1, 1001);

        check(2, 7, 4, 12, 1);                              // the official example
        check(3, 3, 2, 2, 2);                                // the dry run
        check(3, 1, 1, 4, 5);
        check(7, 7);
        check(3, 4);
        check(1, 3);
        check(1, 1, 4);
        check(2, 2, 2);
        check(5, 5, 5, 5);
        check(6, 1, 2, 3);
        check(1, 1, 1, 3);
        for (int n = 2; n <= 5; n++) {
            int all = (int) Math.round(Math.pow(5, n));
            for (int code = 0; code < all; code++) {
                int[] x = new int[n];
                for (int i = 0, rest = code; i < n; i++, rest /= 5) x[i] = 1 + rest % 5;
                if (n <= 4 && solvable(x) != anyOrder(x, n)) throw new IllegalStateException("the rule is wrong for " + Arrays.toString(x));
                if (n < 5 || code % (play ? 25 : 1) == 0) check(x);
            }
        }
        Random random = new Random(3159);
        for (int round = 0; round < (play ? 40 : 1000); round++) {
            int n = play ? 6 : 6 + random.nextInt(split ? 13 : 30), max = 1 + random.nextInt(round % 2 == 0 ? 10 : 1000);
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(max);
            check(x);
        }
        if (!play && !split) {
            check(filled(1000, 1000));
            check(filled(999, 1000));                       // no solution: the longest run
            check(filled(1000, 1));
            check(filled(999, 1));
            int[] x = filled(1000, 1000);
            x[0] = 998;
            check(x);                                       // no solution either
            x[0] = 1000;
            x[999] = 2;
            check(x);
            for (int i = 0; i < 1000; i++) x[i] = i + 1;
            check(x);
            x = filled(11, 1);
            x[10] = 10;                                     // one number against all others
            check(x);
            for (int max : new int[]{2, 10, 64, 65, 500, 1000}) {
                x = new int[1000];
                for (int i = 0; i < 1000; i++) x[i] = 1 + random.nextInt(max);
                check(x);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
