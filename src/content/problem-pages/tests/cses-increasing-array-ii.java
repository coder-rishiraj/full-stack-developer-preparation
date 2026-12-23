import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Increasing Array II page (run by `npm run problems:verify`).
 * Tiny arrays are compared with every non-decreasing target array (all values, not only those that occur).
 * Arrays of medium size are compared with the merging of neighbouring blocks at their medians, a different
 * method. The largest arrays have shapes with a known answer.
 * Slow rungs: the plain recursion (method "climb") only gets n up to 9, because its calls grow about four times
 * with each element. The table (method "fillRows") only gets inputs with n * (different values) up to 4,000,000.
 */
class Tests {
    static int cases = 0;
    static int longest = 200_000;
    static long cells = Long.MAX_VALUE;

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
        return buf.toString("US-ASCII").trim();
    }

    static long everyTarget(int[] x, int i, int low, int high) {
        if (i == x.length) return 0;
        long best = Long.MAX_VALUE;
        for (int t = low; t <= high; t++) best = Math.min(best, Math.abs(x[i] - t) + everyTarget(x, i + 1, t, high));
        return best;
    }

    /** Neighbouring blocks are merged while the median of the left one is larger. Slow, but independent. */
    static long byMedians(int[] x) {
        int[][] blocks = new int[x.length][];
        int size = 0;
        for (int value : x) {
            int[] block = {value};
            while (size > 0 && median(blocks[size - 1]) > median(block)) {
                int[] left = blocks[--size], both = Arrays.copyOf(left, left.length + block.length);
                System.arraycopy(block, 0, both, left.length, block.length);
                Arrays.sort(both);
                block = both;
            }
            blocks[size++] = block;
        }
        long cost = 0;
        for (int b = 0; b < size; b++) for (int value : blocks[b]) cost += Math.abs(value - median(blocks[b]));
        return cost;
    }

    static int median(int[] sorted) {
        return sorted[(sorted.length - 1) / 2];
    }

    static void check(long want, int... x) throws Exception {
        if (x.length < 1 || x.length > 200_000) throw new IllegalStateException("bad n: " + x.length);
        for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        if (x.length > longest || x.length * Arrays.stream(x).distinct().count() > cells) return;
        if (x.length <= 2_000 && byMedians(x) != want) throw new IllegalStateException("bad expected value: " + Arrays.toString(x));
        StringBuilder in = new StringBuilder().append(x.length).append('\n');
        for (int v : x) in.append(v).append(' ');
        String got = run(in.append('\n').toString());
        if (!got.equals("" + want)) {
            throw new AssertionError("n = " + x.length + " " + (x.length < 20 ? Arrays.toString(x) : "") + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void refuse(int... x) throws Exception {
        try {
            check(0, x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("climb")) longest = 9;
            if (m.getName().equals("fillRows")) cells = 4_000_000;
        }
        refuse();
        refuse(0);
        refuse(1_000_000_001);
        refuse(new int[200_001]);
        refuse(2, 1);                                       // legal array, but 0 is the wrong answer

        // Examples, dry runs, edge cases, and the official tests with their expected outputs
        check(4, 3, 8, 5, 6, 5);
        check(5, 4, 6, 1);
        check(0, 7);
        check(0, 1, 2, 3);
        check(0, 4, 4, 4);
        check(6, 5, 4, 3, 2, 1);
        check(2, 3, 1, 1);
        check(999_999_999, 1_000_000_000, 1);
        check(2_999_999_997L, 1_000_000_000, 1_000_000_000, 1_000_000_000, 1, 1, 1);
        check(0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1);
        check(33, 11, 6, 14, 11, 9, 19, 7, 15, 4, 19);
        check(0, 87_654_321);
        check(9, 1, 4, 9, 10, 10, 10, 1);

        Random random = new Random(369);
        for (int t = 0; t < 1_500; t++) {
            int[] x = new int[1 + random.nextInt(5)];
            for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(7);
            check(everyTarget(x, 0, 1, 7), x);
        }
        for (int t = 0; t < 400; t++) {
            int[] x = new int[1 + random.nextInt(t % 2 == 0 ? 9 : 120)];
            int max = t % 4 < 2 ? 6 : 1_000_000_000;
            for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(max);
            check(byMedians(x), x);
        }
        int[] medium = new int[1_500];
        for (int i = 0; i < medium.length; i++) medium[i] = 1 + random.nextInt(1_000_000_000);
        check(byMedians(medium), medium);

        // The largest n: a fall, a rise, one value, and the largest possible answer
        int n = 200_000;
        int[] fall = new int[n], rise = new int[n], flat = new int[n], cliff = new int[n];
        for (int i = 0; i < n; i++) {
            fall[i] = n - i;
            rise[i] = 1_000_000_000 - n + i;
            flat[i] = 1_000_000_000;
            cliff[i] = i < n / 2 ? 1_000_000_000 : 1;
        }
        check((long) n * n / 4, fall);
        check(0, rise);
        check(0, flat);
        check(99_999_999_900_000L, cliff);
        System.out.println("PASS " + cases + " cases");
    }
}
