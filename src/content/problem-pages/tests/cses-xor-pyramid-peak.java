import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Xor Pyramid Peak page (run by `npm run problems:verify`).
 * Small rows are compared with a pyramid that stores all rows. Large rows are compared with a test for odd
 * binomial coefficients that counts bits (Kummer's theorem), and with answers known from the choice of n.
 * Slow rungs: programs with a method "climb" or "oddPaths" need n * n / 2 steps, so they only get n up to 5,000.
 */
class Tests {
    static int cases = 0;
    static int mostPlaces = 200_000;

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

    static boolean has(String name) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(name)) return true;
        return false;
    }

    static void guard(int[] a) {
        if (a.length < 1 || a.length > 200_000) throw new IllegalStateException("bad size: " + a.length);
        for (int v : a) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
    }

    /** All rows, rows[s] = the row s steps above the bottom. */
    static int[][] pyramid(int[] a) {
        int[][] rows = new int[a.length][];
        rows[0] = a.clone();
        for (int s = 1; s < a.length; s++) {
            rows[s] = new int[a.length - s];
            for (int i = 0; i < rows[s].length; i++) rows[s][i] = rows[s - 1][i] ^ rows[s - 1][i + 1];
        }
        return rows;
    }

    /** One number of a high row: place i counts if adding i and steps - i in binary has no carry (Kummer). */
    static int single(int[] a, int from, int steps) {
        int xor = 0;
        for (int i = 0; i <= steps; i++) {
            if (Integer.bitCount(i) + Integer.bitCount(steps - i) == Integer.bitCount(steps)) xor ^= a[from + i];
        }
        return xor;
    }

    static int[] random(Random random, int n, int most) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = 1 + random.nextInt(most);
        return a;
    }

    static int[] filled(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    static void compare(String input, int[] want) throws Exception {
        String[] got = run(input).trim().split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                String shown = input.length() > 200 ? input.substring(0, 200) + "..." : input;
                throw new AssertionError(shown + "\nnumber " + (i + 1) + ": expected " + want[i] + " but got " + got[i]);
            }
        }
        cases++;
    }

    static String line(int[] a) {
        StringBuilder text = new StringBuilder();
        for (int v : a) text.append(v).append(' ');
        return text.append('\n').toString();
    }

    static void check(int[] a, int want) throws Exception {
        guard(a);
        if (a.length > mostPlaces) return;
        compare(a.length + "\n" + line(a), new int[] {want});
    }

    /** Also checks the expected value of the page with the stored pyramid. */
    static void example(int want, int... a) throws Exception {
        guard(a);
        if (pyramid(a)[a.length - 1][0] != want) throw new IllegalStateException("bad expected value");
        check(a, want);
    }

    public static void main(String[] args) throws Exception {
        if (has("climb") || has("oddPaths")) mostPlaces = 5_000;
        try {
            check(new int[0], 0);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[] {0}, 0);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[] {1_000_000_001}, 1_000_000_001);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            example(5, 1, 2);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[200_001], 0);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }

        // Examples, dry runs and edge cases of the page
        example(9, 2, 10, 5, 12, 9, 5, 1, 5);
        example(14, 3, 1, 4, 1, 5, 9);
        example(7, 7);
        example(5, 6, 3);
        example(0, 5, 5, 5);
        example(15, 8, 1, 2, 4);
        example(11, 8, 1, 2, 4, 3);
        example(1_000_000_001, 1_000_000_000, 1);
        // The stored official tests
        example(1, 50, 82, 47, 40, 51);
        example(34, 45, 52, 52, 95, 40, 85, 3, 46);
        example(111, 59, 78, 34, 26, 71, 9, 82, 68, 80, 74);

        Random random = new Random(2419);
        for (int n = 1; n <= 70; n++) {
            for (int round = 0; round < 20; round++) {
                int[] a = random(random, n, round % 2 == 0 ? 1_000_000_000 : 4);
                check(a, pyramid(a)[n - 1][0]);
            }
        }
        for (int n : new int[] {1000, 1024, 1025, 2047, 3000}) {
            int[] a = random(random, n, 1_000_000_000);
            check(a, pyramid(a)[n - 1][0]);
        }
        // Large rows
        for (int n : new int[] {5000, 65_537, 99_999, 131_071, 196_608, 199_999, 200_000}) {
            int[] a = random(random, n, 1_000_000_000);
            check(a, single(a, 0, n - 1));
        }
        int[] a = random(random, 131_072, 1_000_000_000);       // n - 1 has only ones: every number counts
        int all = 0;
        for (int v : a) all ^= v;
        check(a, all);
        a = random(random, 131_073, 1_000_000_000);             // only the two ends count
        check(a, a[0] ^ a[131_072]);
        check(filled(200_000, 1_000_000_000), 0);
        System.out.println("PASS " + cases + " cases");
    }
}
