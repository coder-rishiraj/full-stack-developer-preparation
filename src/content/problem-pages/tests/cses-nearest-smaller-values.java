import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Nearest Smaller Values page (run by `npm run problems:verify`).
 *
 * Small inputs are compared with a definition-based check of every position; large ones with a
 * separate method (minimums of blocks of length 2^j, jumped over from right to left).
 *
 * The rung that scans left (method `scanLeft`) is quadratic on equal or decreasing values, so its
 * structured inputs shrink from n = 2 * 10^5 to n = 5,000; random inputs keep the full size.
 */
class Tests {
    static int cases = 0;
    static final boolean SLOW = declares("scanLeft");

    public static void main(String[] args) throws Exception {
        // The examples of the page.
        check("8\n2 5 1 4 8 3 2 5\n", "0 1 0 3 4 3 3 7");
        check("5\n3 1 1 2 1\n", "0 0 0 3 0");

        // Official CSES tests stored with the site (public/tests/cses/cses-nearest-smaller-values.json).
        check("10\n"
                + "1 2 3 4 5 6 7 8 9 10\n",
                "0 1 2 3 4 5 6 7 8 9\n");
        check("10\n"
                + "10 9 8 7 6 5 4 3 2 1\n",
                "0 0 0 0 0 0 0 0 0 0\n");
        check("10\n"
                + "1 10 9 8 7 6 5 4 3 2\n",
                "0 1 1 1 1 1 1 1 1 1\n");
        check("3\n"
                + "3 3 3\n",
                "0 0 0\n");
        check("3\n"
                + "2 2 3\n",
                "0 0 2\n");
        check("6\n"
                + "2 2 7 2 2 8\n",
                "0 0 2 0 0 5\n");

        // Edge cases from section 3.
        check("1\n1000000000\n", "0");
        check("4\n1 2 3 4\n", "0 1 2 3");
        check("4\n4 3 2 1\n", "0 0 0 0");
        check("4\n5 5 5 5\n", "0 0 0 0");
        check("4\n1 7 7 7\n", "0 1 1 1");

        // Every array of length 1 to 6 over the values 1 to 4, then longer random ones.
        for (int n = 1; n <= 6; n++) {
            for (int code = 0; code < 1 << (2 * n); code++) {
                int[] x = new int[n];
                for (int i = 0; i < n; i++) x[i] = 1 + (code >> (2 * i) & 3);
                check(input(x), definition(x));
            }
        }
        Random random = new Random(1645);
        for (int round = 0; round < 500; round++) {
            int[] x = random(1 + random.nextInt(60), 1 + random.nextInt(round % 2 == 0 ? 8 : 1_000_000_000), random);
            check(input(x), definition(x));
        }

        // The largest inputs.
        for (int kind = 0; kind <= 6; kind++) {
            int[] x = shape(kind, SLOW && kind != 5 ? 5_000 : 200_000, random);
            check(input(x), blockJumps(x));
        }

        // The test inputs themselves must be valid.
        expectInvalid("0\n\n");
        expectInvalid("2\n1\n");
        expectInvalid("1\n0\n");
        expectInvalid("1\n1000000001\n");

        System.out.println("PASS " + cases + " cases");
    }

    static void check(String input, String want) throws Exception {
        expect(input, want);
    }

    static String definition(int[] x) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < x.length; i++) {
            int nearest = 0;
            for (int j = 0; j < i; j++) if (x[j] < x[i]) nearest = j + 1;
            sb.append(nearest).append(' ');
        }
        return sb.toString();
    }

    /** low[j][i] is the minimum of the 2^j values ending at i; blocks without a smaller value are skipped. */
    static String blockJumps(int[] x) {
        int n = x.length;
        int[][] low = new int[18][];
        low[0] = x;
        for (int j = 1; j < 18; j++) {
            low[j] = new int[n];
            for (int i = (1 << j) - 1; i < n; i++) low[j][i] = Math.min(low[j - 1][i], low[j - 1][i - (1 << (j - 1))]);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int at = i;                                          // no smaller value in at .. i - 1
            for (int j = 17; j >= 0; j--) {
                if (at >= 1 << j && low[j][at - 1] >= x[i]) at -= 1 << j;
            }
            sb.append(at).append(' ');
        }
        return sb.toString();
    }

    static void requireValid(String input) {
        int[] v = numbers(input);
        require(v.length >= 1 && v[0] >= 1 && v[0] <= 200_000 && v.length == 1 + v[0], "bad n");
        for (int i = 1; i < v.length; i++) require(v[i] >= 1 && v[i] <= 1_000_000_000, "bad value");
    }

    /** Largest inputs: 0 = all 10^9, 1 = increasing, 2 = decreasing, 3 = hill, 4 = valley, 5 = random, 6 = few values. */
    static int[] shape(int kind, int n, Random random) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = switch (kind) {
                case 0 -> 1_000_000_000;
                case 1 -> 5000 * (i + 1);
                case 2 -> 5000 * (n - i);
                case 3 -> 1 + 5000 * Math.min(i, n - 1 - i);
                case 4 -> 1 + 5000 * Math.max(i, n - 1 - i);
                case 5 -> 1 + random.nextInt(1_000_000_000);
                default -> 1 + random.nextInt(3);
            };
        }
        return a;
    }

    static String input(int[] x, int... second) {
        StringBuilder sb = new StringBuilder().append(x.length);
        for (int s : second) sb.append(' ').append(s);
        sb.append('\n');
        for (int i = 0; i < x.length; i++) sb.append(i == 0 ? "" : " ").append(x[i]);
        return sb.append('\n').toString();
    }

    static int[] random(int n, int range, Random random) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = 1 + random.nextInt(range);
        return a;
    }

    static int[] numbers(String input) {
        StringTokenizer t = new StringTokenizer(input);
        int[] v = new int[t.countTokens()];
        for (int i = 0; i < v.length; i++) v[i] = Integer.parseInt(t.nextToken());
        return v;
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    /** Runs the program and compares its output with the expected one, number by number. */
    static void expect(String input, String want) throws Exception {
        requireValid(input);
        StringTokenizer a = new StringTokenizer(run(input));
        StringTokenizer b = new StringTokenizer(want);
        int at = 0;
        while (a.hasMoreTokens() && b.hasMoreTokens()) {
            String got = a.nextToken(), expected = b.nextToken();
            at++;
            if (!got.equals(expected)) fail(input, "number " + at + " is " + got + ", expected " + expected);
        }
        if (a.hasMoreTokens() || b.hasMoreTokens()) fail(input, "the output has the wrong length");
        cases++;
    }

    static void fail(String input, String message) {
        throw new AssertionError(message + "\ninput:\n" + (input.length() > 300 ? input.substring(0, 300) + "..." : input));
    }

    static void expectInvalid(String input) {
        try {
            requireValid(input);
        } catch (IllegalArgumentException e) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid test input: " + input);
    }

    static void require(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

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
}
