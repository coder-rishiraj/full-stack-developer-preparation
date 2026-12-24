import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Knuth Division page (run by `npm run problems:verify`).
 * Small cases are compared with all ways to split and with a plain table by length, all cases with a program that joins
 * neighbours on a stack (Garsia and Wachs). That program is checked against the plain table up to 100 values.
 * Slow rungs: the recursion (method "trySplits") only gets arrays with at most 11 values, the table that tries all cuts
 * (method "allSplits") at most 600 values. All others get every input, also n = 5000.
 */
class Tests {
    static int cases = 0;
    static int largest = Integer.MAX_VALUE;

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

    static void compare(String input, long want) throws Exception {
        String got = run(input).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("expected " + want + ", got " + got + " for "
                    + (input.length() < 300 ? input : input.substring(0, 300) + " ..."));
        }
        cases++;
    }
    static final int MOST = 1_000_000_000;

    /** Straight from the statement: choose any subarray that can be split, and any place in it. Values lo..hi. */
    static long everyWay(int[] x, int lo, int hi) {
        if (lo == hi) return 0;
        long sum = 0, best = Long.MAX_VALUE;
        for (int i = lo; i <= hi; i++) sum += x[i];
        for (int i = lo; i < hi; i++) best = Math.min(best, everyWay(x, lo, i) + everyWay(x, i + 1, hi));
        return best + sum;
    }

    /** Table over intervals by growing length, all cuts. */
    static long plain(int[] x) {
        int n = x.length;
        long[][] best = new long[n][n];
        for (int length = 2; length <= n; length++) {
            for (int a = 0; a + length <= n; a++) {
                int b = a + length - 1;
                long sum = 0, low = Long.MAX_VALUE;
                for (int i = a; i <= b; i++) sum += x[i];
                for (int i = a; i < b; i++) low = Math.min(low, best[a][i] + best[i + 1][b]);
                best[a][b] = low + sum;
            }
        }
        return best[0][n - 1];
    }

    /** Joining from the leaves with a stack (Garsia and Wachs): no table at all. */
    static long joining(int[] x) {
        stack = new long[x.length + 1];
        size = 0;
        total = 0;
        for (int v : x) {
            while (size >= 2 && stack[size - 2] <= v) join(size - 1);
            stack[size++] = v;
        }
        while (size > 1) join(size - 1);
        return total;
    }

    static long[] stack;
    static int size;
    static long total;

    /** Join the entries i - 1 and i, and move the sum left behind the first entry that is not smaller. */
    static void join(int i) {
        long sum = stack[i - 1] + stack[i];
        total += sum;
        for (int k = i; k < size - 1; k++) stack[k] = stack[k + 1];
        size--;
        int j = i - 1;
        for (; j > 0 && stack[j - 1] < sum; j--) stack[j] = stack[j - 1];
        stack[j] = sum;
        while (j >= 2 && stack[j - 2] <= stack[j]) {
            int behind = size - j;
            join(j - 1);
            j = size - behind;
        }
    }

    static void check(int... x) throws Exception {
        int n = x.length;
        if (n < 1 || n > 5000) throw new IllegalStateException("bad size: " + n);
        for (int v : x) if (v < 1 || v > MOST) throw new IllegalStateException("bad value: " + v);
        if (n > largest) return;
        long want = joining(x);
        if (n <= 9 && want != everyWay(x, 0, n - 1)) throw new IllegalStateException("the reference is wrong");
        if (n <= 100 && want != plain(x)) throw new IllegalStateException("the reference is wrong");
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int v : x) in.append(v).append(' ');
        compare(in.append('\n').toString(), want);
    }

    static void expect(long expected, int... x) throws Exception {
        if (plain(x) != expected) throw new IllegalStateException("bad expected value " + expected);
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

    static int[] random(Random random, int n, int most) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(random.nextInt(3) == 0 ? Math.min(3, most) : most);
        return x;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("trySplits")) largest = 11;
            if (m.getName().equals("allSplits")) largest = 600;
        }
        refuse();
        refuse(1, 0);
        refuse(MOST + 1);

        // Examples, dry runs, edge cases and the counterexamples of section 11
        expect(43, 2, 7, 3, 2, 5);
        expect(35, 7, 3, 3, 5);
        expect(19, 7, 3, 3);
        expect(0, 7);
        expect(14, 5, 9);
        expect(32, 4, 4, 4, 4);
        expect(56, 1, 2, 4, 8, 16);
        expect(50, 9, 4, 7, 5);
        expect(12, 2, 4, 1);
        expect(8_000_000_000L, MOST, MOST, MOST, MOST);
        // The first official CSES test
        expect(198, 7, 6, 4, 6, 2, 9, 4, 8, 10, 4);

        Random random = new Random(2088);
        for (int t = 0; t < 1500; t++) check(random(random, 1 + random.nextInt(9), t % 3 == 0 ? 4 : t % 3 == 1 ? 30 : MOST));
        for (int t = 0; t < 200; t++) check(random(random, 10 + random.nextInt(90), t % 2 == 0 ? 20 : MOST));
        for (int n : new int[] {500, 600}) check(random(random, n, MOST));
        // Largest inputs
        int n = 5000;
        int[] top = new int[n], rise = new int[n], ends = new int[n];
        Arrays.fill(top, MOST);
        Arrays.fill(ends, 1);
        ends[0] = ends[n - 1] = MOST;
        for (int i = 0; i < n; i++) rise[i] = 1 + 199_000 * i;
        check(top);
        check(rise);
        check(ends);
        check(random(random, n, MOST));
        System.out.println("PASS " + cases + " cases");
    }
}
