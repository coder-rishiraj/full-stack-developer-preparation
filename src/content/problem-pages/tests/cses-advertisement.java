import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Advertisement page (run by `npm run problems:verify`).
 *
 * Small inputs are compared with a brute force that recomputes the minimum of every run from
 * scratch. Large structured inputs have an answer in closed form; large random ones are compared
 * with a separate method (split at the lowest board, found in a table of minimums).
 *
 * Two rungs are quadratic, `tryAllRuns` always and `stretchEachBoard` on equal or sorted heights.
 * For both, the largest inputs shrink from n = 2 * 10^5 to n = 5,000.
 */
class Tests {
    static int cases = 0;
    static final boolean SLOW = declares("tryAllRuns") || declares("stretchEachBoard");

    public static void main(String[] args) throws Exception {
        // The examples of the page.
        check("8\n4 1 5 3 3 2 4 1\n", "10");
        check("4\n2 2 1 2\n", "4");

        // Official CSES tests stored with the site (public/tests/cses/cses-advertisement.json).
        check("10\n"
                + "1 1 1 1 1 1 1 1 1 1\n",
                "10\n");
        check("10\n"
                + "1 2 3 4 5 6 7 8 9 10\n",
                "30\n");
        check("10\n"
                + "10 9 8 7 6 5 4 3 2 1\n",
                "30\n");
        check("10\n"
                + "10 3 8 7 7 6 1 4 8 1\n",
                "24\n");
        check("10\n"
                + "4 3 10 8 3 8 10 1 4 1\n",
                "21\n");
        check("1\n"
                + "2\n",
                "2\n");

        // Edge cases from section 3.
        check("1\n1000000000\n", "1000000000");
        check("5\n1 2 3 4 5\n", "9");
        check("5\n5 4 3 2 1\n", "9");
        check("4\n3 3 3 3\n", "12");
        check("3\n1 1000000000 1\n", "1000000000");
        check("3\n1000000000 1000000000 1000000000\n", "3000000000");

        // Every fence of 1 to 6 boards with heights 1 to 4, then longer random ones.
        for (int n = 1; n <= 6; n++) {
            for (int code = 0; code < 1 << (2 * n); code++) {
                int[] k = new int[n];
                for (int i = 0; i < n; i++) k[i] = 1 + (code >> (2 * i) & 3);
                check(input(k), "" + bruteForce(k));
            }
        }
        Random random = new Random(1142);
        for (int round = 0; round < 500; round++) {
            int[] k = random(1 + random.nextInt(40), 1 + random.nextInt(round % 2 == 0 ? 8 : 1_000_000_000), random);
            check(input(k), "" + bruteForce(k));
        }

        // The largest inputs.
        int n = SLOW ? 5_000 : 200_000;
        check(input(shape(0, n, random)), "" + 1_000_000_000L * n);
        long steps = 5000L * (n / 2) * (n - n / 2 + 1);          // the best split of n + 1 into two factors
        check(input(shape(1, n, random)), "" + steps);
        check(input(shape(2, n, random)), "" + steps);
        for (int kind = 0; kind <= 6; kind++) {
            int[] k = shape(kind, n, random);
            check(input(k), "" + splitAtLowest(k));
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

    static long bruteForce(int[] k) {
        long best = 0;
        for (int a = 0; a < k.length; a++) {
            for (int b = a; b < k.length; b++) {
                long low = Long.MAX_VALUE;
                for (int i = a; i <= b; i++) low = Math.min(low, k[i]);
                best = Math.max(best, low * (b - a + 1));
            }
        }
        return best;
    }

    /** The lowest board either limits the whole range or is not used at all. */
    static long splitAtLowest(int[] k) {
        int n = k.length;
        int[][] low = new int[18][n];                            // index of the lowest of 2^j boards from i
        for (int i = 0; i < n; i++) low[0][i] = i;
        for (int j = 1; j < 18; j++) {
            for (int i = 0; i + (1 << j) <= n; i++) {
                int a = low[j - 1][i], b = low[j - 1][i + (1 << (j - 1))];
                low[j][i] = k[a] <= k[b] ? a : b;
            }
        }
        long best = 0;
        int[] from = new int[n + 2], to = new int[n + 2];
        int size = 1;
        to[0] = n - 1;
        while (size > 0) {
            int a = from[--size], b = to[size];
            if (a > b) continue;
            int j = 31 - Integer.numberOfLeadingZeros(b - a + 1);
            int p = low[j][a], q = low[j][b - (1 << j) + 1];
            int m = k[p] <= k[q] ? p : q;
            best = Math.max(best, (long) k[m] * (b - a + 1));
            from[size] = a;
            to[size++] = m - 1;
            from[size] = m + 1;
            to[size++] = b;
        }
        return best;
    }

    static void requireValid(String input) {
        int[] v = numbers(input);
        require(v.length >= 1 && v[0] >= 1 && v[0] <= 200_000 && v.length == 1 + v[0], "bad n");
        for (int i = 1; i < v.length; i++) require(v[i] >= 1 && v[i] <= 1_000_000_000, "bad height");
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
