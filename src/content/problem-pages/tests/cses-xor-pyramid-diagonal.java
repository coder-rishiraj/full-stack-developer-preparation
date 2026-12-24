import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Xor Pyramid Diagonal page (run by `npm run problems:verify`).
 * Small rows are compared with a pyramid that stores all rows. For large rows, 60 places are compared with a test
 * for odd binomial coefficients that counts bits (Kummer's theorem), and special rows have a known full answer.
 * Slow rungs: the program with a method "climb" needs n * n / 2 steps, so it only gets n up to 5,000.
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

    static void check(int[] a, int[] want) throws Exception {
        guard(a);
        if (want.length != a.length) throw new IllegalStateException("bad expected length");
        if (a.length > mostPlaces) return;
        compare(a.length + "\n" + line(a), want);
    }

    static int[] leftEdge(int[] a) {
        int[][] rows = pyramid(a);
        int[] edge = new int[a.length];
        for (int s = 0; s < a.length; s++) edge[s] = rows[s][0];
        return edge;
    }

    /** Input and expected output as texts; the expected output is checked with the stored pyramid first. */
    static void example(String input, String output) throws Exception {
        int[] a = Arrays.stream(input.split(" ")).mapToInt(Integer::parseInt).toArray();
        int[] want = Arrays.stream(output.split(" ")).mapToInt(Integer::parseInt).toArray();
        guard(a);
        if (!Arrays.equals(leftEdge(a), want)) throw new IllegalStateException("bad expected values: " + input);
        check(a, want);
    }

    public static void main(String[] args) throws Exception {
        if (has("climb")) mostPlaces = 5_000;
        try {
            check(new int[0], new int[0]);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[] {0}, new int[] {0});
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[] {1_000_000_001}, new int[] {1});
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            example("1 2", "1 2");
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[200_001], new int[200_001]);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }

        // Examples, dry runs and edge cases of the page
        example("2 10 5 12 9 5 1 5", "2 8 7 1 11 4 15 9");
        example("6 2 7 1 4 3", "6 4 1 2 2 3");
        example("6 4 1 2 2 3", "6 2 7 1 4 3");
        example("7", "7");
        example("6 3", "6 5");
        example("1 2 4 8 16", "1 3 5 15 17");
        example("5 5 5 5", "5 0 0 0");
        example("1000000000 1 1000000000", "1000000000 1000000001 0");
        // The stored official tests
        example("50 82 47 40 51", "50 96 29 103 1");
        example("45 52 52 95 40 85 3 46", "45 25 25 114 5 100 50 34");
        example("59 78 34 26 71 9 82 68 80 74", "59 117 25 77 124 59 12 21 107 111");

        Random random = new Random(3194);
        for (int n = 1; n <= 70; n++) {
            for (int round = 0; round < 15; round++) {
                int[] a = random(random, n, round % 2 == 0 ? 1_000_000_000 : 4);
                check(a, leftEdge(a));
            }
        }
        for (int n : new int[] {1000, 1024, 1025, 2047, 3000}) {
            int[] a = random(random, n, 1_000_000_000);
            check(a, leftEdge(a));
        }
        // Large rows with a known answer: all equal; one different number at place p
        int[] zeros = new int[200_000];
        zeros[0] = 1_000_000_000;
        check(filled(200_000, 1_000_000_000), zeros);
        for (int p : new int[] {0, 5, 65_536, 131_071, 199_999}) {
            int[] a = filled(200_000, 77);
            a[p] = 1_000_000_000;
            int[] want = new int[200_000];
            want[0] = 77;
            for (int s = p; s < want.length; s++) {
                if (Integer.bitCount(p) + Integer.bitCount(s - p) == Integer.bitCount(s)) want[s] ^= 77 ^ 1_000_000_000;
            }
            check(a, want);
        }
        // Large random rows: compare some places
        for (int n : new int[] {131_072, 131_073, 200_000}) {
            if (n > mostPlaces) continue;
            int[] a = random(random, n, 1_000_000_000);
            String[] got = run(n + "\n" + line(a)).trim().split("\\s+");
            if (got.length != n) throw new AssertionError("wrong number of values");
            for (int t = 0; t < 60; t++) {
                int s = t < 5 ? n - 1 - t : random.nextInt(n);
                if (Integer.parseInt(got[s]) != single(a, 0, s)) throw new AssertionError("n = " + n + ", row " + s);
            }
            cases++;
        }
        System.out.println("PASS " + cases + " cases");
    }
}
