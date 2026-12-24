import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.TreeSet;

/**
 * Tests for every "public class Main" on the Distinct Values Sum page (run by `npm run problems:verify`).
 * Small arrays are compared with a count that uses sorted sets. Medium arrays are compared with a loop over all
 * subarrays that marks values below 5,000 in a table. Large arrays are built so that the answer is a formula.
 * Slow rungs: the program with a method "testAll" (n^3) only gets n up to 120, the one with "growAll" (n^2)
 * only n up to 2,500.
 */
class Tests {
    static int cases = 0;
    static int longest = 200_000;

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

    /** Definition: one sorted set per subarray. */
    static long plain(int[] x) {
        long sum = 0;
        for (int a = 0; a < x.length; a++) {
            for (int b = a; b < x.length; b++) {
                TreeSet<Integer> values = new TreeSet<>();
                for (int i = a; i <= b; i++) values.add(x[i]);
                sum += values.size();
            }
        }
        return sum;
    }

    /** For values below 5,000: seen[v] = the last start for which v was counted. */
    static long table(int[] x) {
        long sum = 0;
        int[] seen = new int[5000];
        for (int a = 0; a < x.length; a++) {
            int distinct = 0;
            for (int b = a; b < x.length; b++) {
                if (seen[x[b]] != a + 1) {
                    seen[x[b]] = a + 1;
                    distinct++;
                }
                sum += distinct;
            }
        }
        return sum;
    }

    static void check(int[] x, long want) throws Exception {
        guard(x);
        if (x.length > longest) return;
        StringBuilder in = new StringBuilder().append(x.length).append('\n');
        for (int v : x) in.append(v).append(' ');
        String got = run(in.append('\n').toString()).trim();
        if (!got.equals("" + want)) {
            String shown = x.length > 30 ? "n = " + x.length : Arrays.toString(x);
            throw new AssertionError(shown + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void example(long want, int... x) throws Exception {
        guard(x);
        if (plain(x) != want) throw new IllegalStateException("bad expected value");
        check(x, want);
    }

    public static void main(String[] args) throws Exception {
        if (has("testAll")) longest = 120;
        if (has("growAll")) longest = 2_500;
        try {
            check(new int[0], 0);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[] {0}, 1);
            throw new AssertionError("an invalid case was accepted");
        } catch (IllegalStateException e) {
            // right: the guard refused it
        }
        try {
            check(new int[] {1_000_000_001}, 1);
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
        example(29, 1, 2, 3, 1, 1);
        example(41, 4, 7, 4, 4, 9, 7);
        example(1, 8);
        example(10, 5, 5, 5, 5);
        example(20, 1, 2, 3, 4);
        example(9, 6, 2, 6);
        example(4, 1_000_000_000, 1);
        // The second stored official test
        example(43397, 3, 9, 4, 4, 1, 5, 7, 8, 2, 9, 6, 3, 5, 5, 10, 3, 10, 2, 6, 9, 2, 8, 5, 4, 5, 4, 3, 6, 8, 1, 6, 4, 9, 7, 1,
            9, 9, 5, 5, 7, 8, 4, 1, 7, 10, 1, 2, 6, 8, 1, 4, 2, 5, 8, 3, 8, 5, 2, 7, 4, 10, 2, 9, 10, 8, 3, 1, 7, 1, 10, 8, 6, 2,
            2, 10, 7, 8, 10, 4, 6, 7, 9, 1, 4, 5, 9, 10, 6, 8, 10, 6, 10, 2, 9, 9, 6, 5, 2, 2, 1);

        Random random = new Random(3150);
        for (int round = 0; round < 1500; round++) {
            int n = 1 + random.nextInt(round % 10 == 0 ? 60 : 10);
            int most = new int[] {2, 5, 20, 1_000_000_000}[round % 4];
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = most - random.nextInt(Math.min(most, 1000));
            check(x, plain(x));
        }
        for (int n : new int[] {1000, 2500, 8000}) {
            for (int most : new int[] {3, 100, 4999}) {
                int[] x = new int[n];
                for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
                check(x, table(x));
            }
        }
        // Large arrays with a formula
        for (int n : new int[] {2_344, 92_682, 200_000}) {
            long all = (long) n * (n + 1) / 2;
            int[] different = new int[n], same = new int[n], period = new int[n];
            for (int i = 0; i < n; i++) {
                different[i] = 1_000_000_000 - i;
                same[i] = 1_000_000_000;
                period[i] = 1 + i % 1000 * 65_536;              // equal low bits: harder for hashing
            }
            check(different, all * (n + 2) / 3);
            check(same, all);
            long want = 0;                                      // a subarray of length L has min(L, 1000) values
            for (int length = 1; length <= n; length++) want += (long) (n - length + 1) * Math.min(length, 1000);
            check(period, want);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
