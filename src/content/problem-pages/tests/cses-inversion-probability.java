import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Inversion Probability page (run by `npm run problems:verify`).
 * The reference counts the pairs of values one by one, adds exact fractions and rounds with BigDecimal. For up
 * to 5000 arrays it is itself compared with a list of all arrays. Many cases end in exactly half a millionth.
 * Slow rung: the program with a method "tryAll" lists all arrays, so it only gets inputs with at most 100,000.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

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

    static void compare(String input, String want) throws Exception {
        String got = run(input).trim();
        if (!got.equals(want)) throw new AssertionError("expected " + want + " but got " + got + " for " + input);
        cases++;
    }

    /** The exact answer as text: counts pairs of values, and adds the fractions over one common bottom. */
    static String exact(int[] r) {
        BigInteger bottom = BigInteger.ONE;
        for (int x = 1; x <= 100; x++) {
            bottom = bottom.divide(bottom.gcd(BigInteger.valueOf(x))).multiply(BigInteger.valueOf(x));
        }
        long[][] pairs = new long[101][101];                // how often the ranges x, y occur in this order
        for (int b = 0; b < r.length; b++) for (int a = 0; a < b; a++) pairs[r[a]][r[b]]++;
        BigInteger top = BigInteger.ZERO;
        for (int x = 1; x <= 100; x++) {
            for (int y = 1; y <= 100; y++) {
                if (pairs[x][y] == 0) continue;
                long good = 0;
                for (int u = 1; u <= x; u++) for (int v = 1; v <= y; v++) if (u > v) good++;
                top = top.add(bottom.divide(BigInteger.valueOf(x)).multiply(bottom.divide(BigInteger.valueOf(y)))
                        .multiply(BigInteger.valueOf(good * pairs[x][y])));
            }
        }
        // Cutting off after 100 digits is safe: a tie has only 7 digits after the point, so it stays exact
        return new BigDecimal(top).divide(new BigDecimal(bottom.multiply(bottom)), 100, RoundingMode.DOWN)
                .setScale(6, RoundingMode.HALF_EVEN).toPlainString();
    }

    static long plain(int i, int[] x, int[] r) {
        long total = 0;
        if (i == r.length) {
            for (int b = 0; b < x.length; b++) for (int a = 0; a < b; a++) if (x[a] > x[b]) total++;
            return total;
        }
        for (x[i] = 1; x[i] <= r[i]; x[i]++) total += plain(i + 1, x, r);
        return total;
    }

    static void check(int... r) throws Exception {
        if (r.length < 1 || r.length > 100) throw new IllegalStateException("bad size " + r.length);
        double arrays = 1;
        StringBuilder in = new StringBuilder().append(r.length).append('\n');
        for (int x : r) {
            if (x < 1 || x > 100) throw new IllegalStateException("bad range " + x);
            arrays *= x;
            in.append(x).append(' ');
        }
        if (slow && arrays > 100_000) return;
        String want = exact(r);
        if (arrays <= 5_000) {
            BigDecimal listed = new BigDecimal(plain(0, new int[r.length], r))
                    .divide(new BigDecimal(arrays), 100, RoundingMode.DOWN).setScale(6, RoundingMode.HALF_EVEN);
            if (!listed.toPlainString().equals(want)) throw new IllegalStateException("the reference is wrong");
        }
        compare(in.append('\n').toString(), want);
    }

    static void check(String expected, int... r) throws Exception {
        if (!exact(r).equals(expected)) throw new IllegalStateException("bad expected value " + expected);
        check(r);
    }

    static void refuse(int... r) throws Exception {
        try {
            check(r);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("tryAll")) slow = true;
        refuse();
        refuse(new int[101]);
        refuse(1, 0);
        refuse(101, 5);

        // Examples, dry runs and edge cases of the page
        check("1.057143", 5, 2, 7);
        check("2.057143", 7, 5, 2);
        check("0.000000", 100);
        check("0.000000", 1, 1, 1);
        check("0.250000", 2, 2);
        check("0.632812", 64, 46);                          // ties
        check("0.920312", 5, 38, 64, 95);
        check("0.139062", 2, 5, 64);
        check("6.945312", 2, 64, 2, 2, 40, 2, 64);
        check("2.149688", 16, 100, 80, 64);
        int[] same = new int[100], halves = new int[100], falling = new int[100], rising = new int[100];
        for (int i = 0; i < 100; i++) {
            same[i] = 100;
            halves[i] = i < 50 ? 100 : 1;
            falling[i] = 100 - i;
            rising[i] = i + 1;
        }
        check("2450.250000", same);
        check("3081.375000", halves);
        check("3665.093689", falling);
        check(rising);

        // Every pair of ranges in steps, then random arrays; many of them end in a tie
        for (int x = 1; x <= 100; x += 3) for (int y = 1; y <= 100; y += 3) check(x, y);
        for (int x = 1; x <= 100; x++) check(x, 64);
        Random random = new Random(1728);
        int[] ties = {64, 32, 16, 80, 40, 100, 50, 20, 1, 2, 25};
        for (int i = 0; i < 900; i++) {
            int[] r = new int[1 + random.nextInt(i % 3 == 0 ? 100 : 6)];
            int most = i % 6 == 1 ? 6 : 100;
            for (int j = 0; j < r.length; j++) {
                r[j] = i % 2 == 0 ? ties[random.nextInt(ties.length)] : 1 + random.nextInt(most);
            }
            check(r);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
