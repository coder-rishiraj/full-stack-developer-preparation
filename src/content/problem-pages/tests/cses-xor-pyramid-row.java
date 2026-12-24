import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Xor Pyramid Row page (run by `npm run problems:verify`).
 * Small rows are compared with a pyramid that stores all rows, for every k. For large rows, up to 60 places are
 * compared with a test for odd binomial coefficients that counts bits (Kummer's theorem).
 * Slow rungs: the program with a method "climb" only gets inputs with at most 30 million steps, and so does
 * the program with a method "above", which reads 2^(number of ones in n - k) numbers for each printed one.
 */
class Tests {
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

    static void guard(int[] a, int k) {
        guard(a);
        if (k < 1 || k > a.length) throw new IllegalStateException("bad row: " + k);
    }

    static boolean tooSlow(int n, int k) {
        long steps = 0;
        if (has("climb")) steps = ((long) n * (n - 1) - (long) k * (k - 1)) / 2;
        if (has("above")) steps = (long) k << Integer.bitCount(n - k);
        return steps > mostSteps;
    }

    static void check(int[] a, int k, int[] want) throws Exception {
        guard(a, k);
        if (want.length != k) throw new IllegalStateException("bad expected length");
        if (tooSlow(a.length, k)) return;
        compare(a.length + " " + k + "\n" + line(a), want);
    }

    /** Input and expected output as texts; the expected output is checked with the stored pyramid first. */
    static void example(int k, String input, String output) throws Exception {
        int[] a = Arrays.stream(input.split(" ")).mapToInt(Integer::parseInt).toArray();
        int[] want = Arrays.stream(output.split(" ")).mapToInt(Integer::parseInt).toArray();
        guard(a, k);
        if (!Arrays.equals(pyramid(a)[a.length - k], want)) throw new IllegalStateException("bad expected values: " + input);
        check(a, k, want);
    }

    static void large(int[] a, int k, Random random) throws Exception {
        guard(a, k);
        int n = a.length;
        if (tooSlow(n, k)) return;
        String[] got = run(n + " " + k + "\n" + line(a)).trim().split("\\s+");
        if (got.length != k) throw new AssertionError("expected " + k + " numbers, got " + got.length);
        for (int t = 0; t < 60; t++) {
            int i = t == 0 ? 0 : t == 1 ? k - 1 : random.nextInt(k);
            if (Integer.parseInt(got[i]) != single(a, i, n - k)) throw new AssertionError("n = " + n + ", k = " + k + ", place " + i);
        }
        cases++;
    }

    public static void main(String[] args) throws Exception {
        mostSteps = 30_000_000;
        try {
            check(new int[0], 0, new int[0]);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[] {1, 2}, 0, new int[0]);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[] {1, 2}, 3, new int[3]);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[] {0}, 1, new int[] {0});
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            example(1, "1 2", "1");
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[] {1_000_000_001}, 1, new int[] {1});
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }

        // Examples, dry runs and edge cases of the page
        example(5, "2 10 5 12 9 5 1 5", "1 10 5 1 8");
        example(2, "5 8 2 7 1 6 3", "10 15");
        example(1, "7", "7");
        example(4, "8 1 2 4", "8 1 2 4");
        example(3, "8 1 2 4", "9 3 6");
        example(1, "8 1 2 4", "15");
        example(1, "8 1 2 4 3", "11");
        example(2, "9 9 9 9 9", "0 0");
        example(1, "1000000000 1", "1000000001");
        // The stored official tests (the third one, with n = 1000, is run separately)
        example(4, "90 20 71 35 6 29 84 37", "92 9 19 6");

        Random random = new Random(3195);
        for (int n = 1; n <= 40; n++) {
            int[] a = random(random, n, n % 2 == 0 ? 1_000_000_000 : 6);
            int[][] rows = pyramid(a);
            for (int k = 1; k <= n; k++) check(a, k, rows[n - k]);
        }
        int[] b = random(random, 1500, 1_000_000_000);
        int[][] rows = pyramid(b);
        for (int k = 1; k <= 1500; k += 37) check(b, k, rows[1500 - k]);
        // Large rows: 68,929 is the most expensive k for two of the programs
        int[] a = random(random, 200_000, 1_000_000_000);
        for (int k : new int[] {1, 2, 3, 68_928, 68_929, 100_000, 134_465, 199_937, 199_999}) large(a, k, random);
        check(a, 200_000, a);
        check(filled(200_000, 1_000_000_000), 150_000, new int[150_000]);
        large(random(random, 131_072, 1_000_000_000), 1, random);
        large(random(random, 131_073, 1_000_000_000), 1, random);
        System.out.println("PASS " + cases + " cases");
    }
}
