import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Reversals and Sums page (run by `npm run problems:verify`).
 * Small and middle-sized inputs are compared with a version that copies the range backwards and adds in a loop.
 * The largest inputs are built so that prefix sums of the first array give the answers: reversing 1..k, then
 * k+1..n, then 1..n moves the first k values to the end. So the array is always a rotation of the first one.
 * Slow rung: the program that works on the plain array (it has no method "split" or "cutAt") only gets inputs with
 * n * m up to 40 million.
 */
class Tests {
    static int cases = 0;
    static long mostWork = Long.MAX_VALUE;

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

    static void guard(int[] x, int[][] ops) {
        int n = x.length, m = ops.length;
        if (n < 1 || n > 200_000 || m < 1 || m > 100_000) throw new IllegalStateException("bad size: " + n + " " + m);
        for (int v : x) if (v < 0 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        for (int[] g : ops) {
            if (g[0] != 1 && g[0] != 2) throw new IllegalStateException("bad type: " + g[0]);
            if (g[1] < 1 || g[1] > g[2] || g[2] > n) throw new IllegalStateException("bad range: " + g[1] + " " + g[2]);
        }
    }

    static long[] plain(int[] x, int[][] ops) {
        int[] now = x.clone();
        long[] out = new long[ops.length];
        int size = 0;
        for (int[] g : ops) {
            int[] part = Arrays.copyOfRange(now, g[1] - 1, g[2]);
            if (g[0] == 1) {
                for (int i = 0; i < part.length; i++) now[g[2] - 1 - i] = part[i];
            } else {
                for (int v : part) out[size] += v;
                size++;
            }
        }
        return Arrays.copyOf(out, size);
    }

    static void compare(int[] x, int[][] ops, long[] want) throws Exception {
        guard(x, ops);
        if ((long) x.length * ops.length > mostWork) return;
        StringBuilder in = new StringBuilder().append(x.length).append(' ').append(ops.length).append('\n');
        for (int v : x) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : ops) in.append(g[0]).append(' ').append(g[1]).append(' ').append(g[2]).append('\n');
        String text = run(in.toString()).trim();
        String[] got = text.isEmpty() ? new String[0] : text.split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " lines, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("n = " + x.length + ", answer " + (i + 1) + ": expected " + want[i] + " but got " + got[i]);
            }
        }
        cases++;
    }

    /** ops as text, for example "2 1 5, 1 2 7". */
    static void check(int[] x, String ops, long... expected) throws Exception {
        String[] parts = ops.split(", ");
        int[][] g = new int[parts.length][];
        for (int i = 0; i < g.length; i++) {
            String[] t = parts[i].split(" ");
            g[i] = new int[] {Integer.parseInt(t[0]), Integer.parseInt(t[1]), Integer.parseInt(t[2])};
        }
        guard(x, g);
        if (!Arrays.equals(plain(x, g), expected)) throw new IllegalStateException("bad expected values: " + ops);
        compare(x, g, expected);
    }

    static void refuse(int[] x, String ops) throws Exception {
        try {
            check(x, ops);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void random(Random random, int n, int m, int most) throws Exception {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = random.nextInt(most + 1);
        int[][] ops = new int[m][];
        for (int i = 0; i < m; i++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            ops[i] = new int[] {1 + random.nextInt(2), Math.min(a, b), Math.max(a, b)};
        }
        compare(x, ops, plain(x, ops));
    }

    /** n = 200,000 and m = 100,000: rotations made of three reversals each, with two questions in between. */
    static void rotations(Random random, int most) throws Exception {
        int n = 200_000, m = 100_000, shift = 0, size = 0;
        int[] x = new int[n];
        long[] prefix = new long[2 * n + 1], want = new long[2 * m / 5];
        for (int i = 0; i < n; i++) x[i] = most - random.nextInt(1 + most / 3);
        for (int i = 0; i < 2 * n; i++) prefix[i + 1] = prefix[i] + x[i % n];
        int[][] ops = new int[m][];
        for (int i = 0; i < m; i += 5) {
            int k = 2 + random.nextInt(n - 2), a = 1 + random.nextInt(k), b = a + random.nextInt(k - a + 1);
            ops[i] = new int[] {1, 1, k};
            ops[i + 1] = new int[] {2, a, b};                       // these values stood at k+1-b .. k+1-a before
            want[size++] = prefix[shift + k + 1 - a] - prefix[shift + k - b];
            ops[i + 2] = new int[] {1, k + 1, n};
            ops[i + 3] = new int[] {1, 1, n};
            shift = (shift + k) % n;
            a = 1 + random.nextInt(n);
            b = a + random.nextInt(n - a + 1);
            ops[i + 4] = new int[] {2, a, b};
            want[size++] = prefix[shift + b] - prefix[shift + a - 1];
        }
        compare(x, ops, want);
    }

    public static void main(String[] args) throws Exception {
        boolean quick = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("split") || m.getName().equals("cutAt") || m.getName().equals("splay")) quick = true;
        }
        if (!quick) mostWork = 40_000_000;
        refuse(new int[] {1, 2}, "2 2 1");
        refuse(new int[] {1, 2}, "1 0 1");
        refuse(new int[] {1, 2}, "1 1 3");
        refuse(new int[] {1, 2}, "3 1 1");
        refuse(new int[] {1, -1}, "1 1 1");
        refuse(new int[] {1, 1_000_000_001}, "1 1 1");

        // Examples, dry runs and edge cases of the page
        check(new int[] {2, 1, 3, 4, 5, 3, 4, 4}, "2 2 4, 1 3 6, 2 2 4", 8, 9);
        check(new int[] {5, 1, 4, 2, 8, 3, 6}, "2 2 5, 1 2 5, 1 4 7, 2 3 5, 2 1 7", 15, 11, 29);
        check(new int[] {1000000000, 1000000000, 1000000000, 0}, "2 1 3, 1 1 4, 2 1 1, 2 1 4", 3000000000L, 0, 3000000000L);
        check(new int[] {7}, "2 1 1, 1 1 1, 2 1 1", 7, 7);
        check(new int[] {1, 2, 3}, "1 1 2, 1 2 3");
        check(new int[] {1, 2, 3, 4}, "1 1 4, 2 1 2, 1 1 4, 2 1 2", 7, 3);
        check(new int[] {0, 0, 0}, "2 1 3, 1 1 2, 2 2 2", 0, 0);
        check(new int[] {1, 2, 3, 4, 5}, "1 3 3, 2 3 3, 1 2 4, 2 2 2", 3, 4);
        // The smallest stored official test
        check(new int[] {6, 5, 4, 6, 1, 9, 4, 8, 10, 3}, "2 3 8, 2 2 9, 1 1 7, 1 5 9, 2 7 10, 2 5 10, 2 4 8, 2 5 6, 1 1 6, 2 6 6", 32, 47, 18, 36, 35, 18, 4);

        // Random inputs
        Random random = new Random(2074);
        for (int round = 0; round < 3000; round++) {
            boolean longer = round % 10 == 0;
            random(random, 1 + random.nextInt(longer ? 90 : 9), 1 + random.nextInt(longer ? 150 : 15), round % 2 == 0 ? 9 : 1_000_000_000);
        }
        random(random, 400, 100_000, 1_000_000_000);
        random(random, 20_000, 2_000, 1_000_000_000);
        random(random, 200_000, 1_000, 1_000_000_000);
        random(random, 1, 100_000, 1_000_000_000);
        // The largest inputs
        rotations(random, 1_000_000_000);
        rotations(random, 5);
        // All values as large as possible: 200,000 * 10^9
        int[] same = new int[200_000];
        Arrays.fill(same, 1_000_000_000);
        int[][] ops = new int[100][];
        long[] want = new long[50];
        for (int i = 0; i < 100; i++) ops[i] = new int[] {1 + i % 2, 1, 200_000};
        Arrays.fill(want, 200_000_000_000_000L);
        compare(same, ops, want);
        System.out.println("PASS " + cases + " cases");
    }
}
