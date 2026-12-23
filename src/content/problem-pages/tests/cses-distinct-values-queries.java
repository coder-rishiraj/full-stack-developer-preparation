import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Distinct Values Queries page (run by `npm run problems:verify`).
 * Small arrays are compared with a count that looks for an earlier equal value in the range, pair by pair.
 * Large arrays have a structure with a known answer: all different, periodic, a mirrored half, or 40 values
 * that are counted with one prefix count per value. None of this shares code with the page.
 * Slow rung: the program with one set per question (method "scan") only gets inputs whose ranges have at most
 * 20 million places together. Its worst case at full size is left out.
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
            if (g.length != 2 || g[0] < 1 || g[0] > g[1] || g[1] > n) throw new IllegalStateException("bad range");
        }
    }

    static int[] plain(int[] x, int[][] queries) {
        int[] out = new int[queries.length];
        for (int k = 0; k < out.length; k++) {
            for (int i = queries[k][0] - 1; i < queries[k][1]; i++) {
                boolean seen = false;
                for (int j = queries[k][0] - 1; j < i; j++) seen |= x[j] == x[i];
                if (!seen) out[k]++;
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

    /** ranges = a1, b1, a2, b2, ... */
    static void check(int[] x, int[] ranges, int... expected) throws Exception {
        int[][] queries = new int[ranges.length / 2][];
        for (int i = 0; i < queries.length; i++) queries[i] = new int[] {ranges[2 * i], ranges[2 * i + 1]};
        guard(x, queries);
        if (!Arrays.equals(plain(x, queries), expected)) throw new IllegalStateException("bad expected values");
        compare(x, queries, expected);
    }

    static void refuse(int[] x, int... ranges) throws Exception {
        try {
            check(x, ranges);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        if (has("scan")) mostWork = 20_000_000;
        refuse(new int[] {1, 2}, 2, 1);
        refuse(new int[] {1, 2}, 0, 1);
        refuse(new int[] {1, 2}, 1, 3);
        refuse(new int[] {0, 2}, 1, 2);
        refuse(new int[] {1, 1_000_000_001}, 1, 2);
        refuse(new int[] {}, 1, 1);
        refuse(new int[] {1});

        // Examples, dry runs and edge cases of the page
        check(new int[] {3, 2, 3, 1, 2}, new int[] {1, 3, 2, 4, 1, 5}, 2, 3, 3);
        check(new int[] {4, 1, 4, 4, 2, 1}, new int[] {2, 5, 1, 6, 3, 4, 1, 3, 5, 5}, 3, 3, 1, 2, 1);
        check(new int[] {7}, new int[] {1, 1}, 1);
        check(new int[] {5, 5, 5, 5}, new int[] {1, 4, 2, 3}, 1, 1);
        check(new int[] {9, 8, 7, 6}, new int[] {1, 4, 3, 3}, 4, 1);
        check(new int[] {1, 2, 1, 2}, new int[] {1, 4, 2, 4, 3, 4, 4, 4}, 2, 2, 2, 1);
        check(new int[] {1_000_000_000, 1, 1_000_000_000}, new int[] {1, 3, 2, 3}, 2, 2);
        check(new int[] {4, 4, 6}, new int[] {1, 2, 1, 2, 1, 3}, 1, 1, 2);
        check(new int[] {9, 9}, new int[] {1, 2}, 1);
        // A stored official test
        check(new int[] {1}, new int[] {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1},
            1, 1, 1, 1, 1, 1, 1, 1, 1, 1);

        Random random = new Random(1734);
        for (int round = 0; round < 1500; round++) {
            int n = 1 + random.nextInt(round % 20 == 0 ? 60 : 12), q = 1 + random.nextInt(round % 20 == 0 ? 200 : 20);
            int most = new int[] {2, 5, 30, 1_000_000_000}[round % 4];
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
            int[][] queries = new int[q][];
            for (int i = 0; i < q; i++) queries[i] = pair(random, n);
            compare(x, queries, plain(x, queries));
        }

        // Large arrays with known answers: 0 all different, 1 all equal, 2 period 700, 3 mirrored, 4 only 40 values
        for (int kind = 0; kind < 5; kind++) {
            for (int size = 0; size < 3; size++) {
                int n = size == 1 ? 50 : 200_000, q = size == 0 ? 90 : 200_000, h = n / 2;
                int[] x = new int[n];
                int[][] before = new int[40][kind == 4 ? n + 1 : 0];
                for (int i = 1; i <= n; i++) {
                    int v = kind == 0 ? i : kind == 1 ? 1 : kind == 2 ? 1 + i % 700 : i <= h ? i : n + 1 - i;
                    if (kind == 4) {
                        v = 1 + random.nextInt(40);
                        for (int j = 0; j < 40; j++) before[j][i] = before[j][i - 1] + (j + 1 == v ? 1 : 0);
                    }
                    x[i - 1] = 1_000_000_001 - v * 4999;
                }
                int[][] queries = new int[q][];
                int[] want = new int[q];
                for (int i = 0; i < q; i++) {
                    queries[i] = i % 3 == 0 ? new int[] {1 + i % Math.min(n, 60), n} : pair(random, n);
                    int a = queries[i][0], b = queries[i][1], length = b - a + 1;
                    if (kind == 0) want[i] = length;
                    if (kind == 1) want[i] = 1;
                    if (kind == 2) want[i] = Math.min(700, length);
                    if (kind == 3) want[i] = b <= h || a > h ? length : Math.max(h - a + 1, b - h);
                    if (kind == 4) for (int j = 0; j < 40; j++) if (before[j][b] > before[j][a - 1]) want[i]++;
                }
                compare(x, queries, want);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
