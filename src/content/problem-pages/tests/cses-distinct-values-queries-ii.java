import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Distinct Values Queries II page (run by `npm run problems:verify`).
 * Small arrays are compared with a check of every pair in the range. One kind of large input has only different
 * values except for one pair, so the answer is known: NO exactly if the range contains both places. The other
 * kind repeats 500 values, and the test checks short ranges with a table of time stamps.
 * Slow rungs: the program with one set per question (method "allDifferent") only gets inputs whose ranges have at
 * most 20 million places together. The program that prepares all limits again (method "prepare") only gets inputs
 * with at most 10 million places in all these preparations. Their worst cases at full size are left out.
 */
class Tests {
    static int cases = 0;
    static long mostWork = Long.MAX_VALUE, mostPrepared = Long.MAX_VALUE;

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
            if (g.length != 3 || g[0] != 1 && g[0] != 2 || g[1] < 1 || g[1] > n) throw new IllegalStateException("bad query");
            if (g[0] == 1 && (g[2] < 1 || g[2] > 1_000_000_000)) throw new IllegalStateException("bad new value");
            if (g[0] == 2 && (g[2] < g[1] || g[2] > n)) throw new IllegalStateException("bad range");
        }
    }

    static String[] plain(int[] start, int[][] queries) {
        int[] x = start.clone();
        StringBuilder out = new StringBuilder();
        for (int[] g : queries) {
            if (g[0] == 1) {
                x[g[1] - 1] = g[2];
            } else {
                boolean good = true;
                for (int i = g[1]; i <= g[2]; i++) for (int j = i + 1; j <= g[2]; j++) good &= x[i - 1] != x[j - 1];
                out.append(good ? "YES " : "NO ");
            }
        }
        return out.length() == 0 ? new String[0] : out.toString().split(" ");
    }

    static void compare(int[] x, int[][] queries, String[] want) throws Exception {
        guard(x, queries);
        long work = 0, prepared = 0;
        boolean fresh = false;
        for (int[] g : queries) {
            if (g[0] == 2) {
                work += g[2] - g[1] + 1;
                if (!fresh) prepared += x.length;
            }
            fresh = g[0] == 2;
        }
        if (work > mostWork || prepared > mostPrepared) return;
        sameTokens(x, run(text(x, queries)), want);
    }

    /** numbers = three per query; expected = "YES NO ..." */
    static void check(int[] x, String expected, int... numbers) throws Exception {
        int[][] queries = new int[numbers.length / 3][];
        for (int i = 0; i < queries.length; i++) queries[i] = Arrays.copyOfRange(numbers, 3 * i, 3 * i + 3);
        guard(x, queries);
        String[] want = expected.isEmpty() ? new String[0] : expected.split(" ");
        if (!Arrays.equals(plain(x, queries), want)) throw new IllegalStateException("bad expected values");
        compare(x, queries, want);
    }

    static void refuse(int[] x, int... numbers) throws Exception {
        try {
            check(x, "YES", numbers);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** All values differ, except that place k sometimes gets the value of place j. */
    static void onePair(Random random, int n, int q) throws Exception {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 1_000_000_000 - i * 4999;
        int[][] queries = new int[q][];
        StringBuilder want = new StringBuilder();
        int j = -1, k = -1;                                         // the pair, -1 = none
        for (int i = 0; i < q; i++) {
            if (i % 2 == 1) {
                int[] g = i % 4 == 1 ? new int[] {1, n} : pair(random, n);
                queries[i] = new int[] {2, g[0], g[1]};
                want.append(j > 0 && g[0] <= Math.min(j, k) && Math.max(j, k) <= g[1] ? "NO " : "YES ");
            } else if (j > 0) {
                queries[i] = new int[] {1, k, x[k - 1]};
                j = k = -1;
            } else {
                j = 1 + random.nextInt(n);
                k = 1 + (j + random.nextInt(n - 1)) % n;            // a different place
                queries[i] = new int[] {1, k, x[j - 1]};
            }
        }
        compare(x, queries, want.toString().split(" "));
    }

    /** 500 values again and again; short ranges. */
    static void repeated(Random random, int n, int q) throws Exception {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 1 + i % 500;
        int[] now = x.clone(), stamp = new int[701];
        int[][] queries = new int[q][];
        StringBuilder want = new StringBuilder();
        for (int i = 0; i < q; i++) {
            if (i % 4 != 0) {
                int k = 1 + random.nextInt(n), u = 1 + random.nextInt(700);
                queries[i] = new int[] {1, k, u};
                now[k - 1] = u;
            } else {
                int length = i % 8 == 0 ? 1 + random.nextInt(40) : 1 + random.nextInt(600), a = 1 + random.nextInt(n - length);
                queries[i] = new int[] {2, a, a + length - 1};
                boolean good = true;
                for (int p = a; p < a + length; p++) {
                    if (stamp[now[p - 1]] == i + 1) good = false;
                    stamp[now[p - 1]] = i + 1;
                }
                want.append(good ? "YES " : "NO ");
            }
        }
        compare(x, queries, want.toString().split(" "));
    }

    public static void main(String[] args) throws Exception {
        if (has("allDifferent")) mostWork = 20_000_000;
        if (has("prepare")) mostPrepared = 10_000_000;
        refuse(new int[] {1, 2}, 2, 2, 1);
        refuse(new int[] {1, 2}, 2, 0, 1);
        refuse(new int[] {1, 2}, 2, 1, 3);
        refuse(new int[] {1, 2}, 1, 3, 1);
        refuse(new int[] {1, 2}, 1, 1, 0);
        refuse(new int[] {1, 2}, 3, 1, 1);
        refuse(new int[] {0, 2}, 2, 1, 1);
        refuse(new int[] {1, 2});

        // Examples, dry runs, edge cases and the inputs for the mistakes on the page
        check(new int[] {3, 2, 7, 2, 8}, "YES NO YES", 2, 3, 5, 2, 2, 5, 1, 2, 9, 2, 2, 5);
        check(new int[] {4, 1, 4, 2, 1, 6}, "NO YES NO NO YES NO",
            2, 1, 3, 2, 2, 4, 1, 3, 1, 2, 2, 3, 2, 3, 5, 1, 5, 9, 2, 3, 6, 2, 1, 6);
        check(new int[] {7}, "YES YES", 2, 1, 1, 1, 1, 5, 2, 1, 1);
        check(new int[] {4, 4, 5}, "NO NO", 2, 1, 2, 1, 2, 4, 2, 1, 2);
        check(new int[] {5, 5, 5, 5}, "NO YES YES NO", 2, 1, 4, 2, 3, 3, 1, 2, 6, 2, 1, 2, 2, 1, 3);
        check(new int[] {1, 2, 3}, "NO YES", 1, 3, 1, 2, 1, 3, 1, 3, 3, 2, 1, 3);
        check(new int[] {1_000_000_000, 1}, "YES NO", 2, 1, 2, 1, 2, 1_000_000_000, 2, 1, 2);
        check(new int[] {4, 8}, "", 1, 1, 8);
        check(new int[] {16385, 16385}, "NO", 2, 1, 2);
        check(new int[] {1, 2, 3}, "YES", 1, 2, 5, 1, 1, 2, 2, 1, 2);
        // The small stored official test (the first one is Example 1)
        check(new int[] {7, 3, 3, 9, 9, 4, 7, 6, 5, 5}, "YES NO YES YES NO",
            2, 3, 4, 2, 3, 5, 1, 4, 6, 1, 3, 4, 1, 5, 2, 2, 1, 3, 2, 1, 4, 1, 2, 1, 1, 2, 5, 2, 9, 10);

        Random random = new Random(3356);
        for (int round = 0; round < 2000; round++) {
            int n = 1 + random.nextInt(round % 20 == 0 ? 70 : 12), q = 1 + random.nextInt(round % 20 == 0 ? 300 : 30);
            int most = new int[] {3, 12, 40, 1_000_000_000}[round % 4];
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
            int[][] queries = new int[q][];
            for (int i = 0; i < q; i++) {
                int[] g = pair(random, n);
                if (random.nextBoolean()) queries[i] = new int[] {1, 1 + random.nextInt(n), 1 + random.nextInt(most)};
                else queries[i] = new int[] {2, g[0], random.nextBoolean() ? g[1] : Math.min(n, g[0] + random.nextInt(4))};
            }
            compare(x, queries, plain(x, queries));
        }
        onePair(random, 200_000, 60);
        onePair(random, 50, 200_000);
        onePair(random, 200_000, 200_000);
        repeated(random, 1_000, 5_000);
        repeated(random, 200_000, 200_000);
        System.out.println("PASS " + cases + " cases");
    }
}
