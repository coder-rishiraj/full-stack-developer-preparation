import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Range Interval Queries page (run by `npm run problems:verify`).
 * Small arrays are compared with a plain count. Large arrays have a known answer: increasing or decreasing steps
 * of 5,000, where the answer is the common part of two ranges, or 40 different values that are counted with one
 * prefix count per value. None of this shares code with the page.
 * Slow rungs: the program that looks at every place (method "scan") only gets inputs whose ranges have at most
 * 20 million places together. The program with sorted blocks (it has "below", but no "merge") gets at most
 * 20,000 questions about 200,000 values. The worst cases of both at full size are left out.
 */
class Tests {
    static int cases = 0;
    static long mostWork = Long.MAX_VALUE;
    static int mostQueries = 200_000;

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

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    static String text(int[] x, int[][] queries) {
        StringBuilder in = new StringBuilder().append(x.length).append(" ").append(queries.length).append("\n");
        for (int v : x) in.append(v).append(" ");
        in.append("\n");
        for (int[] g : queries) {
            for (int i = 0; i < g.length; i++) in.append(i == 0 ? "" : " ").append(g[i]);
            in.append("\n");
        }
        return in.toString();
    }

    static void sameTokens(int[] x, String output, String[] want) {
        String[] got = output.trim().isEmpty() ? new String[0] : output.trim().split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " lines, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals(want[i])) {
                throw new AssertionError("n = " + x.length + (x.length < 20 ? " " + Arrays.toString(x) : "")
                    + ", answer " + (i + 1) + ": expected " + want[i] + " but got " + got[i]);
            }
        }
        cases++;
    }

    static int[] pair(Random random, int most) {
        int a = 1 + random.nextInt(most), b = 1 + random.nextInt(most);
        return new int[] {Math.min(a, b), Math.max(a, b)};
    }

    static void guard(int[] x, int[][] queries) {
        int n = x.length, q = queries.length;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        for (int[] g : queries) {
            if (g.length != 4 || g[0] < 1 || g[0] > g[1] || g[1] > n) throw new IllegalStateException("bad places");
            if (g[2] < 1 || g[2] > g[3] || g[3] > 1_000_000_000) throw new IllegalStateException("bad values");
        }
    }

    static int[] plain(int[] x, int[][] queries) {
        int[] out = new int[queries.length];
        for (int k = 0; k < out.length; k++) {
            int[] g = queries[k];
            for (int i = 1; i <= x.length; i++) {
                if (i >= g[0] && i <= g[1] && x[i - 1] >= g[2] && x[i - 1] <= g[3]) out[k]++;
            }
        }
        return out;
    }

    static void compare(int[] x, int[][] queries, int[] want) throws Exception {
        guard(x, queries);
        long work = 0;
        for (int[] g : queries) work += g[1] - g[0] + 1;
        if (work > mostWork) return;
        String[] lines = new String[want.length];
        for (int i = 0; i < lines.length; i++) lines[i] = "" + want[i];
        sameTokens(x, run(text(x, queries)), lines);
    }

    /** numbers = a1, b1, c1, d1, a2, b2, ... */
    static void check(int[] x, int[] numbers, int... expected) throws Exception {
        int[][] queries = new int[numbers.length / 4][];
        for (int i = 0; i < queries.length; i++) queries[i] = Arrays.copyOfRange(numbers, 4 * i, 4 * i + 4);
        guard(x, queries);
        if (!Arrays.equals(plain(x, queries), expected)) throw new IllegalStateException("bad expected values");
        compare(x, queries, expected);
    }

    static void refuse(int[] x, int... numbers) throws Exception {
        try {
            check(x, numbers);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int common(int from, int to, int low, int high) {
        return Math.max(0, Math.min(to, high) - Math.max(from, low) + 1);
    }

    public static void main(String[] args) throws Exception {
        if (has("scan")) mostWork = 20_000_000;
        if (has("below") && !has("merge")) mostQueries = 20_000;
        refuse(new int[] {1, 2}, 2, 1, 1, 1);
        refuse(new int[] {1, 2}, 0, 1, 1, 1);
        refuse(new int[] {1, 2}, 1, 3, 1, 1);
        refuse(new int[] {1, 2}, 1, 2, 2, 1);
        refuse(new int[] {1, 2}, 1, 2, 0, 1);
        refuse(new int[] {1, 2}, 1, 2, 1, 1_000_000_001);
        refuse(new int[] {0}, 1, 1, 1, 1);
        refuse(new int[] {1});

        // Examples, dry runs and edge cases of the page
        check(new int[] {3, 2, 4, 5, 1, 1, 5, 3}, new int[] {2, 4, 2, 4, 5, 6, 2, 9, 1, 8, 1, 5, 3, 3, 4, 4}, 2, 0, 8, 1);
        check(new int[] {5, 1, 9, 5, 3, 7}, new int[] {2, 6, 3, 6, 1, 5, 5, 5, 3, 4, 6, 8, 1, 6, 2, 9}, 2, 2, 0, 5);
        check(new int[] {7}, new int[] {1, 1, 7, 7, 1, 1, 1, 6}, 1, 0);
        check(new int[] {5, 5, 5}, new int[] {1, 3, 5, 5, 2, 3, 1, 4}, 3, 0);
        check(new int[] {10, 20, 30}, new int[] {1, 3, 11, 19, 1, 3, 15, 25, 1, 3, 1, 9, 1, 3, 31, 99}, 0, 1, 0, 0);
        check(new int[] {1, 1_000_000_000}, new int[] {1, 2, 1, 1_000_000_000, 1, 2, 1_000_000_000, 1_000_000_000, 2, 2, 1, 1}, 2, 1, 0);
        check(new int[] {2, 6, 2, 6}, new int[] {1, 2, 6, 6, 3, 4, 6, 6, 3, 4, 6, 6}, 1, 1, 1);
        // The small stored official test (the first one is Example 1)
        check(new int[] {3, 1, 2, 9, 4, 5, 1, 4, 5, 2}, new int[] {4, 5, 1, 2, 6, 9, 5, 9, 3, 6, 2, 2, 1, 3, 5, 9, 5, 8, 8, 10,
            3, 4, 5, 7, 3, 4, 4, 5, 1, 6, 9, 10, 4, 7, 3, 5, 2, 9, 3, 3}, 0, 2, 1, 0, 0, 0, 0, 1, 2, 0);

        Random random = new Random(3163);
        for (int round = 0; round < 1500; round++) {
            int n = 1 + random.nextInt(round % 20 == 0 ? 80 : 12), q = 1 + random.nextInt(round % 20 == 0 ? 200 : 20);
            int most = new int[] {2, 6, 30, 1_000_000_000}[round % 4];
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
            int[][] queries = new int[q][];
            for (int i = 0; i < q; i++) {
                int[] places = pair(random, n), values = pair(random, most);
                queries[i] = new int[] {places[0], places[1], values[0], values[1]};
            }
            compare(x, queries, plain(x, queries));
        }

        // Large arrays with known answers: 0 increasing, 1 decreasing, 2 only 40 values
        for (int kind = 0; kind < 3; kind++) {
            for (int size = 0; size < 3; size++) {
                int n = size == 1 ? 50 : 200_000, q = size == 0 ? 90 : n == 50 ? 200_000 : mostQueries;
                int[] x = new int[n];
                int[][] before = new int[41][kind == 2 ? n + 1 : 0];
                for (int i = 1; i <= n; i++) {
                    int v = kind == 0 ? i : n + 1 - i;
                    if (kind == 2) {
                        v = 1 + random.nextInt(40);
                        for (int j = 1; j <= 40; j++) before[j][i] = before[j][i - 1] + (j == v ? 1 : 0);
                    }
                    x[i - 1] = v * 5000;
                }
                int[][] queries = new int[q][];
                int[] want = new int[q];
                for (int i = 0; i < q; i++) {
                    int[] places = i % 3 == 0 ? new int[] {1 + i % 45, n - i % 5} : pair(random, n);
                    int[] values = pair(random, kind == 2 ? 210_000 : 1_000_000_000);
                    int a = places[0], b = places[1];
                    queries[i] = new int[] {a, b, values[0], values[1]};
                    int low = (values[0] + 4999) / 5000, high = values[1] / 5000;      // the steps v in the range
                    if (kind == 0) want[i] = common(a, b, low, high);
                    if (kind == 1) want[i] = common(n + 1 - b, n + 1 - a, low, high);
                    if (kind == 2) for (int j = Math.max(1, low); j <= Math.min(40, high); j++) want[i] += before[j][b] - before[j][a - 1];
                }
                compare(x, queries, want);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
