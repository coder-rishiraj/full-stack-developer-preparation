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
 * Tests for every "public class Main" on the Maximum Average Subarrays page (run by `npm run problems:verify`).
 * The reference tries all beginnings for one end and compares averages by whole part and remainder.
 * For n up to 3,000 all ends are checked. For larger inputs, the first and the last 20 ends and 200 random
 * ends are checked, because the reference needs up to n steps per end.
 * Slow rung: the program that tries all beginnings (method "scan") only gets arrays with at most 5,000 numbers.
 */
class Tests {
    static int cases = 0;
    static int largest = Integer.MAX_VALUE;
    static final Random random = new Random(3301);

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

    /** Length of the longest best subarray that ends at index i. */
    static int best(int[] x, int i) {
        long sum = 0, whole = 0, rest = 0;                      // best average = whole + rest / length
        int length = 0;
        for (int j = i; j >= 0; j--) {
            sum += x[j];
            int c = i - j + 1;
            long w = sum / c, r = sum % c;
            if (length == 0 || w > whole || w == whole && r * length >= rest * c) {
                whole = w;
                rest = r;
                length = c;
            }
        }
        return length;
    }

    static void check(int... x) throws Exception {
        int n = x.length;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad size: " + n);
        for (int v : x) if (v < 1 || v > 1_000_000) throw new IllegalStateException("bad value: " + v);
        if (n > largest) return;
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int v : x) in.append(v).append(' ');
        StringTokenizer st = new StringTokenizer(run(in.append('\n').toString()));
        if (st.countTokens() != n) throw new AssertionError("expected " + n + " numbers, got " + st.countTokens());
        int[] got = new int[n];
        for (int i = 0; i < n; i++) got[i] = Integer.parseInt(st.nextToken());
        if (n <= 3_000) {
            for (int i = 0; i < n; i++) compare(x, i, got[i]);
        } else {
            for (int i = 0; i < 20; i++) {
                compare(x, i, got[i]);
                compare(x, n - 1 - i, got[n - 1 - i]);
            }
            for (int r = 0; r < 200; r++) {
                int i = random.nextInt(n);
                compare(x, i, got[i]);
            }
        }
        cases++;
    }

    static void compare(int[] x, int i, int got) {
        int want = best(x, i);
        if (want != got) {
            throw new AssertionError("n = " + x.length + ", end " + (i + 1) + ": expected " + want + ", got " + got
                    + (x.length <= 20 ? " for " + Arrays.toString(x) : ""));
        }
    }

    static void check(int[] x, int... expected) throws Exception {
        for (int i = 0; i < x.length; i++) if (best(x, i) != expected[i]) throw new IllegalStateException("bad expected value at " + i);
        check(x);
    }

    static void refuse(int... x) throws Exception {
        try {
            check(x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("scan")) largest = 5_000;
        refuse();
        refuse(0);
        refuse(1_000_001);

        // Examples, dry runs and edge cases of the page
        check(new int[] {1, 6, 4, 6, 2, 5, 5}, 1, 1, 2, 1, 4, 1, 2);
        check(new int[] {6, 2, 4, 8, 3, 1}, 1, 2, 3, 1, 2, 6);
        check(new int[] {5}, 1);
        check(new int[] {4, 4, 4, 4}, 1, 2, 3, 4);
        check(new int[] {1, 2, 3, 4}, 1, 1, 1, 1);
        check(new int[] {9, 7, 4, 1}, 1, 2, 3, 4);
        check(new int[] {1_000_000, 1, 1_000_000}, 1, 2, 1);
        check(new int[] {4, 2, 3}, 1, 2, 3);
        check(new int[] {1, 1_000_000, 999_999, 1_000_000}, 1, 1, 2, 1);
        // The stored official test
        check(new int[] {
            78, 86, 70, 23, 96, 85, 28, 28, 9, 1, 65, 7, 92, 24, 81, 37, 1, 81, 14, 62, 19, 58, 81,
            93, 33, 80, 7, 96, 27, 40, 97, 55, 8, 23, 81, 3, 99, 92, 95, 80, 29, 79, 27, 62, 45, 24,
            10, 63, 83, 71, 10, 70, 32, 23, 98, 70, 53, 29, 91, 98, 68, 26, 89, 89, 21, 48, 34, 7,
            14, 20, 58, 88, 6, 92, 24, 15, 87, 95, 51, 23, 20, 16, 40, 79, 76, 42, 47, 19, 4, 71,
            37, 64, 54, 6, 11, 10, 83, 41, 13, 17},
            1, 1, 3, 4, 1, 2, 3, 8, 9, 10, 1, 12, 1, 2, 1, 2, 17, 1, 19, 1, 21, 1, 1, 1, 3, 1, 5, 1,
            2, 9, 1, 2, 12, 13, 1, 15, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 1, 1, 2, 15, 1, 17, 18, 1,
            2, 3, 4, 1, 1, 3, 4, 1, 2, 7, 8, 9, 14, 15, 34, 1, 1, 37, 1, 2, 40, 1, 1, 3, 4, 5, 46,
            47, 1, 2, 3, 4, 5, 68, 1, 2, 1, 2, 73, 74, 75, 1, 2, 78, 79);
        for (int round = 0; round < 4000; round++) {
            int n = 1 + random.nextInt(round % 10 == 0 ? 200 : 9);
            int most = new int[] {2, 5, 30, 1_000_000}[round % 4];
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
            check(x);
        }
        for (int n : new int[] {3_000, 5_000, 199_999, 200_000}) {
            int[] far = new int[n], falling = new int[n], rising = new int[n], equal = new int[n], waves = new int[n], drop = new int[n];
            for (int i = 0; i < n; i++) {
                far[i] = 1 + random.nextInt(1_000_000);
                falling[i] = 1_000_000 - 5 * i;
                rising[i] = 1 + 5 * i - (i == 0 ? 0 : 1);
                equal[i] = 1_000_000;
                waves[i] = 500_000 + (int) (499_999 * Math.sin(i / 300.0));
                drop[i] = i < n - 1 ? 2 + i : 1;                // many blocks, then one small number
            }
            check(far);
            check(falling);
            check(rising);
            check(equal);
            check(waves);
            check(drop);
        }
        // Two halves whose averages differ by about 10^-10 and are equal as double values
        int[] close = new int[199_987];
        Arrays.fill(close, 999_999);
        close[0] = close[99_994] = 1_000_000;
        check(close);
        System.out.println("PASS " + cases + " cases");
    }
}
