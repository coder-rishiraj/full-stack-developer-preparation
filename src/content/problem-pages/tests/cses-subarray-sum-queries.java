import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Subarray Sum Queries page (run by `npm run problems:verify`).
 * Small cases are compared with a loop over all pieces of the array. Large ones are compared with the largest
 * rise of the running total (highest later point minus lowest earlier point), kept in blocks of 512 values.
 * Slow rung: the program that reads the whole array after each update (method "scan") only gets inputs with
 * n * m of at most 100 million. All others get every input, also n = m = 200,000.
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

    static void compare(String input, long[] want) throws Exception {
        String printed = run(input).trim();
        String[] got = printed.isEmpty() ? new String[0] : printed.split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("answer " + (i + 1) + ": expected " + want[i] + " but got " + got[i]
                        + (input.length() < 500 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    static long[] plain(int[] start, int[][] updates) {
        int[] x = start.clone();
        long[] answers = new long[updates.length];
        for (int k = 0; k < updates.length; k++) {
            x[updates[k][0] - 1] = updates[k][1];
            for (int a = 0; a < x.length; a++) {
                long sum = 0;
                for (int b = a; b < x.length; b++) {
                    sum += x[b];
                    if (sum > answers[k]) answers[k] = sum;
                }
            }
        }
        return answers;
    }

    /** Blocks of 512 heights (sums from the start of the block): lowest, highest, largest rise, total. */
    static long[] rise(int[] x, int b) {
        long height = 0, low = 0, high = 0, rise = 0;
        for (int i = 512 * b; i < x.length && i < 512 * b + 512; i++) {
            height += x[i];
            if (height - low > rise) rise = height - low;
            if (height < low) low = height;
            if (height > high) high = height;
        }
        return new long[] {low, high, rise, height};
    }

    static long[] rises(int[] start, int[][] updates) {
        int[] x = start.clone();
        long[][] block = new long[(x.length + 511) / 512][];
        long[] answers = new long[updates.length];
        for (int b = 0; b < block.length; b++) block[b] = rise(x, b);
        for (int k = 0; k < updates.length; k++) {
            int place = updates[k][0] - 1;
            x[place] = updates[k][1];
            block[place / 512] = rise(x, place / 512);
            long height = 0, lowest = 0, best = 0;
            for (long[] b : block) {
                best = Math.max(best, Math.max(b[2], height + b[1] - lowest));
                lowest = Math.min(lowest, height + b[0]);
                height += b[3];
            }
            answers[k] = best;
        }
        return answers;
    }

    /** updates = {k, x}. */
    static void check(int[] x, int[][] updates) throws Exception {
        int n = x.length, m = updates.length, max = 1_000_000_000;
        if (n < 1 || n > 200_000 || m < 1 || m > 200_000) throw new IllegalStateException("bad size: " + n + " " + m);
        for (int v : x) if (v < -max || v > max) throw new IllegalStateException("bad value: " + v);
        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int v : x) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : updates) {
            if (g.length != 2 || g[0] < 1 || g[0] > n || g[1] < -max || g[1] > max) {
                throw new IllegalStateException("bad update: " + Arrays.toString(g));
            }
            in.append(g[0]).append(' ').append(g[1]).append('\n');
        }
        if ((long) n * m > mostSteps) return;
        long[] want = rises(x, updates);
        if (n <= 100 && !Arrays.equals(want, plain(x, updates))) throw new IllegalStateException("the reference is wrong");
        compare(in.toString(), want);
    }

    static void check(int[] x, int[][] updates, long... expected) throws Exception {
        if (!Arrays.equals(plain(x, updates), expected)) throw new IllegalStateException("bad expected values");
        check(x, updates);
    }

    static void refuse(int[] x, int[][] updates) throws Exception {
        try {
            check(x, updates);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int value(Random random, int most) {
        return random.nextInt(2 * most + 1) - most;
    }

    static void random(Random random, int n, int m, int most) throws Exception {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = value(random, most);
        int[][] g = new int[m][];
        for (int k = 0; k < m; k++) g[k] = new int[] {1 + random.nextInt(n), value(random, most)};
        check(x, g);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("scan")) mostSteps = 100_000_000;
        }
        int max = 1_000_000_000;
        refuse(new int[] {1, 2}, new int[][] {{0, 1}});
        refuse(new int[] {1, 2}, new int[][] {{3, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, max + 1}});
        refuse(new int[] {-max - 1}, new int[][] {{1, 1}});
        refuse(new int[] {1}, new int[0][]);

        // Examples, dry runs and edge cases of the page
        check(new int[] {1, 2, -3, 5, -1}, new int[][] {{2, 6}, {3, 1}, {2, -2}}, 9, 13, 6);
        check(new int[] {3, -2, 4, -9, 5, 1, -3, 2}, new int[][] {{4, -1}, {4, -20}, {5, -5}}, 10, 6, 5);
        check(new int[] {-8}, new int[][] {{1, -9}, {1, 7}, {1, 0}}, 0, 7, 0);
        check(new int[] {-1, -2, -3}, new int[][] {{1, -4}}, 0);
        check(new int[] {2, 3, 4}, new int[][] {{2, 5}}, 11);
        check(new int[] {4, -1, -1, -1, 4}, new int[][] {{3, -1}, {3, -2}, {3, -3}}, 5, 4, 4);
        check(new int[] {5, 5}, new int[][] {{1, 5}, {1, 5}}, 10, 10);
        check(new int[] {max, max, 1}, new int[][] {{3, max}, {2, -max}}, 3_000_000_000L, 1_000_000_000L);
        check(new int[] {6, -3, 2, 2, -1}, new int[][] {{5, -7}}, 7);

        // Random small arrays, compared with all pieces
        Random random = new Random(1190);
        for (int n = 1; n <= 70; n++) {
            random(random, n, 60, 3);
            random(random, n, 60, 10);
            random(random, n, 30, max);
        }
        // Medium inputs that every program can finish
        for (int n : new int[] {500, 1000, 1023, 1024, 1025}) random(random, n, 3000, max);
        // Largest inputs: random, largest sum, everything negative
        random(random, 131_072, 200_000, max);
        random(random, 200_000, 200_000, max);
        int n = 200_000;
        int[] x = new int[n];
        int[][] g = new int[n][], down = new int[n][];
        Arrays.fill(x, max);
        for (int k = 0; k < n; k++) {
            g[k] = new int[] {1 + random.nextInt(n), k % 2 == 0 ? max : -max};
            down[k] = new int[] {k + 1, -max};
        }
        check(x, g);
        check(x, down);
        System.out.println("PASS " + cases + " cases");
    }
}
