import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Prefix Sum Queries page (run by `npm run problems:verify`).
 * Small cases are compared with a loop that adds up every prefix from its beginning. Large ones are compared
 * with blocks over the prefix sums of the whole array, where a change raises whole blocks. No program on the
 * page works like that.
 * Slow rung: the program that walks over the range (method "walk") only gets inputs for which this takes at
 * most 100 million steps. All others get every input, also n = q = 200,000 with the longest ranges.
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

    static long[] plain(int[] start, int[][] queries) {
        int[] x = start.clone();
        long[] answers = new long[queries.length];
        int size = 0;
        for (int[] g : queries) {
            if (g[0] == 1) {
                x[g[1] - 1] = g[2];
                continue;
            }
            long best = 0;
            for (int end = g[1]; end <= g[2]; end++) {
                long sum = 0;
                for (int i = g[1]; i <= end; i++) sum += x[i - 1];
                if (sum > best) best = sum;
            }
            answers[size++] = best;
        }
        return Arrays.copyOf(answers, size);
    }

    /** height[i] + lift[i / 512] = x[1] + ... + x[i]; high[b] = the largest height in block b, without the lift. */
    static long[] lifted(int[] start, int[][] queries) {
        int n = start.length, count = n / 512 + 1;
        int[] x = start.clone();
        long[] height = new long[n + 1], lift = new long[count], high = new long[count], answers = new long[queries.length];
        int size = 0;
        for (int i = 1; i <= n; i++) height[i] = height[i - 1] + x[i - 1];
        for (int b = 0; b < count; b++) high[b] = top(height, b);
        for (int[] g : queries) {
            if (g[0] == 1) {
                long change = (long) g[2] - x[g[1] - 1];
                x[g[1] - 1] = g[2];
                int own = g[1] / 512;
                for (int i = g[1]; i <= n && i / 512 == own; i++) height[i] += change;
                high[own] = top(height, own);
                for (int b = own + 1; b < count; b++) lift[b] += change;
            } else {
                int from = g[1] - 1, to = g[2];
                long most = Long.MIN_VALUE;
                for (int i = from; i <= to; i++) {
                    if (i % 512 == 0 && i + 511 <= to) {
                        most = Math.max(most, high[i / 512] + lift[i / 512]);
                        i += 511;
                    } else {
                        most = Math.max(most, height[i] + lift[i / 512]);
                    }
                }
                answers[size++] = most - height[from] - lift[from / 512];
            }
        }
        return Arrays.copyOf(answers, size);
    }

    static long top(long[] height, int b) {
        long most = Long.MIN_VALUE;
        for (int i = 512 * b; i < height.length && i < 512 * b + 512; i++) most = Math.max(most, height[i]);
        return most;
    }

    /** queries = {1, k, u} or {2, a, b}. */
    static void check(int[] x, int[][] queries) throws Exception {
        int n = x.length, q = queries.length, max = 1_000_000_000;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : x) if (v < -max || v > max) throw new IllegalStateException("bad value: " + v);
        long steps = 0;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int v : x) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : queries) {
            boolean good = g.length == 3 && (g[0] == 1 && g[1] >= 1 && g[1] <= n && g[2] >= -max && g[2] <= max
                    || g[0] == 2 && g[1] >= 1 && g[1] <= g[2] && g[2] <= n);
            if (!good) throw new IllegalStateException("bad query: " + Arrays.toString(g));
            if (g[0] == 2) steps += g[2] - g[1];
            in.append(g[0]).append(' ').append(g[1]).append(' ').append(g[2]).append('\n');
        }
        if (steps > mostSteps) return;
        long[] want = lifted(x, queries);
        if (n <= 100 && !Arrays.equals(want, plain(x, queries))) throw new IllegalStateException("the reference is wrong");
        compare(in.toString(), want);
    }

    static void check(int[] x, int[][] queries, long... expected) throws Exception {
        if (!Arrays.equals(plain(x, queries), expected)) throw new IllegalStateException("bad expected values");
        check(x, queries);
    }

    static void refuse(int[] x, int[][] queries) throws Exception {
        try {
            check(x, queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int value(Random random, int most) {
        return random.nextInt(2 * most + 1) - most;
    }

    static int[][] randomQueries(Random random, int n, int q, int most) {
        int[][] g = new int[q][];
        for (int k = 0; k < q; k++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            g[k] = random.nextBoolean() ? new int[] {1, a, value(random, most)} : new int[] {2, Math.min(a, b), Math.max(a, b)};
        }
        return g;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("walk")) mostSteps = 100_000_000;
        }
        int max = 1_000_000_000;
        refuse(new int[] {1, 2}, new int[][] {{2, 2, 1}});
        refuse(new int[] {1, 2}, new int[][] {{2, 0, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 3, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1, -max - 1}});
        refuse(new int[] {1, 2}, new int[][] {{3, 1, 1}});
        refuse(new int[] {max + 1}, new int[][] {{2, 1, 1}});
        refuse(new int[] {1}, new int[0][]);

        // Examples, dry runs and edge cases of the page
        int[] cses = {1, 2, -1, 3, 1, -5, 1, 4};
        check(cses, new int[][] {{2, 2, 6}, {1, 4, -2}, {2, 2, 6}, {2, 3, 4}}, 5, 2, 0);
        check(new int[] {4, -6, 3, 5}, new int[][] {{2, 1, 4}, {2, 2, 4}, {1, 1, -1}, {2, 1, 4}, {2, 3, 4}}, 6, 2, 1, 8);
        check(cses, new int[][] {{2, 2, 7}, {2, 2, 8}, {2, 1, 8}}, 5, 5, 6);
        check(new int[] {-1}, new int[][] {{2, 1, 1}}, 0);
        check(new int[] {5}, new int[][] {{2, 1, 1}, {1, 1, -5}, {2, 1, 1}}, 5, 0);
        check(new int[] {-3, -1, -2}, new int[][] {{2, 1, 3}, {2, 2, 2}}, 0, 0);
        check(new int[] {-5, 2, 4}, new int[][] {{2, 1, 3}, {2, 2, 3}}, 1, 6);
        check(new int[] {2, 3, -9}, new int[][] {{2, 1, 3}, {2, 3, 3}, {1, 3, 4}, {2, 1, 3}}, 5, 0, 9);
        check(new int[] {max, max, max}, new int[][] {{2, 1, 3}, {1, 1, -max}, {2, 1, 3}}, 3_000_000_000L, 1_000_000_000L);
        check(new int[] {1, 2}, new int[][] {{1, 1, 5}});

        // Every range of small arrays, before and after a change
        Random random = new Random(2166);
        for (int n = 1; n <= 40; n++) {
            int most = n % 3 == 0 ? max : 5;
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = value(random, most);
            for (int k = 1; k <= n; k += 1 + n / 6) {
                int[][] g = new int[1 + n * (n + 1) / 2][];
                g[0] = new int[] {1, k, value(random, most)};
                int size = 1;
                for (int a = 1; a <= n; a++) for (int b = a; b <= n; b++) g[size++] = new int[] {2, a, b};
                check(x, g);
            }
            check(x, randomQueries(random, n, 200, most));
        }
        // Medium inputs that every program can finish
        for (int n : new int[] {200, 1000, 1023, 1024, 1025}) {
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = value(random, max);
            check(x, randomQueries(random, n, 2000, max));
        }
        // Largest inputs: random, nearly the whole array, largest and smallest sum
        for (int n : new int[] {131_072, 200_000}) {
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = value(random, max);
            check(x, randomQueries(random, n, 200_000, max));
        }
        int n = 200_000;
        int[] x = new int[n];
        Arrays.fill(x, max);
        int[][] g = new int[n][];
        for (int k = 0; k < n; k++) {
            g[k] = k % 4 == 0 ? new int[] {1, 1 + random.nextInt(n), k % 8 == 0 ? -max : max}
                    : new int[] {2, 1 + random.nextInt(3), n - random.nextInt(3)};
        }
        check(x, g);
        Arrays.fill(x, -max);
        check(x, new int[][] {{2, 1, n}, {1, n, max}, {2, 1, n}, {2, n, n}});
        System.out.println("PASS " + cases + " cases");
    }
}
