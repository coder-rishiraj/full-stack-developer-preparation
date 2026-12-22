import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Sliding Window Advertisement page (run by
 * `npm run problems:verify`).
 *
 * Small inputs are compared with a brute force over every run of every window. For the largest
 * inputs the program runs once, its output length is checked, and about 40 windows spread over the
 * fence are recomputed on their own by splitting at the lowest board.
 *
 * Two rungs are too slow for the largest inputs: `allRunsPerWindow` (n * k * k) uses n = 300 there
 * and `stackPerWindow` (n * k) uses n = 5,000.
 */
class Tests {
    static int cases = 0;
    static final int MAX = declares("allRunsPerWindow") ? 300 : declares("stackPerWindow") ? 5_000 : 200_000;

    public static void main(String[] args) throws Exception {
        // The examples of the page.
        expect("8 3\n4 1 5 3 3 2 4 1\n", "5 6 9 6 6 4");
        expect("5 4\n2 2 1 3 3\n", "4 6");

        // Official CSES tests stored with the site (public/tests/cses/cses-sliding-window-advertisement.json).
        expect("8 3\n"
                + "4 1 5 3 3 2 4 1\n",
                "5 6 9 6 6 4\n");
        expect("100 35\n"
                + "98 82 47 67 9 64 27 17 45 67 66 40 28 2 53 69 62 59 100 56 37 22 55 21 24 37 3 94 9 22 "
                + "27 13 48 95 56 96 64 73 92 40 20 93 16 27 20 28 46 44 7 29 88 10 1 68 71 4 26 78 4 56 6 "
                + "44 29 78 77 10 5 48 70 71 5 56 27 50 18 62 3 27 28 4 56 71 82 13 18 66 9 98 78 76 16 40 "
                + "32 91 52 39 27 16 65 98\n",
                "318 318 318 318 336 336 336 336 336 336 336 336 336 336 336 336 336 336 336 336 336 336 "
                + "336 336 336 336 336 336 336 336 336 336 336 336 280 256 192 176 160 154 154 154 154 154 "
                + "154 154 154 154 168 168 168 168 168 168 168 228 228 228 228 228 228 228 228 228 228 228\n");

        // Edge cases from section 3.
        expect("1 1\n1000000000\n", "1000000000");
        expect("4 1\n3 1 4 1\n", "3 1 4 1");
        expect("4 4\n3 1 4 1\n", "4");
        expect("5 3\n2 2 2 2 2\n", "6 6 6");
        expect("5 2\n1 2 3 4 5\n", "2 4 6 8");
        expect("3 3\n1000000000 1000000000 1000000000\n", "3000000000");

        // Every fence of 1 to 5 boards with heights 1 to 4 and every k, then longer random ones.
        for (int n = 1; n <= 5; n++) {
            for (int code = 0; code < 1 << (2 * n); code++) {
                int[] x = new int[n];
                for (int i = 0; i < n; i++) x[i] = 1 + (code >> (2 * i) & 3);
                for (int k = 1; k <= n; k++) expect(input(x, k), bruteForce(x, k));
            }
        }
        Random random = new Random(3227);
        for (int round = 0; round < 1500; round++) {
            int n = 1 + random.nextInt(40);
            int[] x = random(n, 1 + random.nextInt(round % 2 == 0 ? 8 : 1_000_000_000), random);
            int k = 1 + random.nextInt(n);
            expect(input(x, k), bruteForce(x, k));
        }

        // The largest inputs: every shape with a small, a middle and a large window.
        for (int kind = 0; kind <= 6; kind++) {
            for (int k : new int[] {1 + MAX / 3000, MAX / 2, MAX - 7}) sample(shape(kind, MAX, random), k, random);
        }
        sample(shape(5, MAX, random), MAX, random);
        sample(shape(5, MAX, random), 1, random);

        // The test inputs themselves must be valid.
        expectInvalid("2 3\n1 1\n");
        expectInvalid("2 0\n1 1\n");
        expectInvalid("2 1\n1\n");
        expectInvalid("1 1\n0\n");
        expectInvalid("1 1\n1000000001\n");

        System.out.println("PASS " + cases + " cases");
    }

    static void sample(int[] x, int k, Random random) throws Exception {
        String input = input(x, k);
        requireValid(input);
        StringTokenizer t = new StringTokenizer(run(input));
        int windows = x.length - k + 1;
        if (t.countTokens() != windows) fail(input, "expected " + windows + " numbers");
        long[] got = new long[windows];
        for (int s = 0; s < windows; s++) got[s] = Long.parseLong(t.nextToken());
        for (int round = 0; round < 40; round++) {
            int s = round == 0 ? 0 : round == 1 ? windows - 1 : random.nextInt(windows);
            long want = widestAtEachHeight(Arrays.copyOfRange(x, s, s + k));
            if (got[s] != want) fail(input, "window " + s + " is " + got[s] + ", expected " + want);
        }
        cases++;
    }

    static String bruteForce(int[] x, int k) {
        StringBuilder sb = new StringBuilder();
        for (int s = 0; s + k <= x.length; s++) {
            long best = 0;
            for (int a = s; a < s + k; a++) {
                long low = Long.MAX_VALUE;
                for (int b = a; b < s + k; b++) {
                    low = Math.min(low, x[b]);
                    best = Math.max(best, low * (b - a + 1));
                }
            }
            sb.append(best).append(' ');
        }
        return sb.toString();
    }

    /** One fence, no stack: put boards up from tallest to lowest and merge neighbouring runs. */
    static long widestAtEachHeight(int[] x) {
        long[] order = new long[x.length];
        for (int i = 0; i < x.length; i++) order[i] = ((long) x[i] << 18) | (i + 1);
        Arrays.sort(order);
        int[] run = new int[x.length + 2];
        long best = 0;
        for (int p = x.length - 1; p >= 0; p--) {
            int i = (int) (order[p] & ((1 << 18) - 1));
            int left = run[i - 1], right = run[i + 1], total = left + right + 1;
            run[i] = total;
            run[i - left] = total;
            run[i + right] = total;
            best = Math.max(best, (order[p] >>> 18) * total);
        }
        return best;
    }

    static void requireValid(String input) {
        int[] v = numbers(input);
        require(v.length >= 2 && v[0] >= 1 && v[0] <= 200_000 && v.length == 2 + v[0], "bad n");
        require(v[1] >= 1 && v[1] <= v[0], "bad k");
        for (int i = 2; i < v.length; i++) require(v[i] >= 1 && v[i] <= 1_000_000_000, "bad height");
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
