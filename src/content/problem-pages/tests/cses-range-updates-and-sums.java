import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Range Updates and Sums page (run by `npm run problems:verify`).
 * Small cases are compared with a plain array. Large ones are compared with a batch method: 800 queries at a time,
 * the array is cut at all their ends, and each piece keeps only its length and sum. It shares no code with the page.
 * Slow rung: the program that visits every value (method "sumEach") only gets inputs for which this takes at most
 * 100 million steps. All others get every input, also n = q = 200,000 with the longest ranges.
 */
class Tests {
    static final int MAX = 200_000;
    static int cases = 0;
    static boolean slow;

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
        long[] t = new long[start.length + 1];
        for (int i = 0; i < start.length; i++) t[i + 1] = start[i];
        long[] answers = new long[queries.length];
        int size = 0;
        for (int[] g : queries) {
            long sum = 0;
            for (int i = g[1]; i <= g[2]; i++) {
                if (g[0] == 1) t[i] += g[3];
                if (g[0] == 2) t[i] = g[3];
                sum += t[i];
            }
            if (g[0] == 3) answers[size++] = sum;
        }
        return Arrays.copyOf(answers, size);
    }

    /** Each piece between two neighbouring cuts is treated as one thing: value = keep * old value + plus. */
    static long[] batches(int[] start, int[][] queries) {
        int n = start.length, size = 0;
        long[] t = new long[n + 1], answers = new long[queries.length];
        for (int i = 0; i < n; i++) t[i] = start[i];
        for (int lo = 0; lo < queries.length; lo += 800) {
            int hi = Math.min(queries.length, lo + 800);
            boolean[] cut = new boolean[n + 1];
            cut[0] = true;
            for (int j = lo; j < hi; j++) {
                cut[queries[j][1] - 1] = true;
                cut[queries[j][2]] = true;
            }
            int[] piece = new int[n + 1];
            int pieces = 0;
            for (int i = 0; i <= n; i++) piece[i] = cut[i] ? pieces++ : pieces - 1;
            long[] sum = new long[pieces], length = new long[pieces], plus = new long[pieces];
            boolean[] forget = new boolean[pieces];
            for (int i = 0; i < n; i++) {
                sum[piece[i]] += t[i];
                length[piece[i]]++;
            }
            for (int j = lo; j < hi; j++) {
                int[] g = queries[j];
                int end = g[2] == n ? pieces - (cut[n] ? 1 : 0) : piece[g[2]];
                long total = 0;
                for (int p = piece[g[1] - 1]; p < end; p++) {
                    if (g[0] == 3) {
                        total += sum[p];
                    } else if (g[0] == 1) {
                        plus[p] += g[3];
                        sum[p] += g[3] * length[p];
                    } else {
                        forget[p] = true;
                        plus[p] = g[3];
                        sum[p] = g[3] * length[p];
                    }
                }
                if (g[0] == 3) answers[size++] = total;
            }
            for (int i = 0; i < n; i++) t[i] = (forget[piece[i]] ? 0 : t[i]) + plus[piece[i]];
        }
        return Arrays.copyOf(answers, size);
    }

    /** queries = {1, a, b, x}, {2, a, b, x} or {3, a, b}. */
    static void check(int[] t, int[][] queries) throws Exception {
        int n = t.length, q = queries.length;
        if (n < 1 || n > MAX || q < 1 || q > MAX) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : t) if (v < 1 || v > 1_000_000) throw new IllegalStateException("bad value: " + v);
        long steps = 0;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int v : t) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : queries) {
            boolean good = g[0] >= 1 && g[0] <= 3 && g.length == (g[0] == 3 ? 3 : 4)
                    && g[1] >= 1 && g[1] <= g[2] && g[2] <= n && (g[0] == 3 || g[3] >= 1 && g[3] <= 1_000_000);
            if (!good) throw new IllegalStateException("bad query: " + Arrays.toString(g));
            steps += g[2] - g[1] + 1;
            for (int i = 0; i < g.length; i++) in.append(g[i]).append(i + 1 < g.length ? ' ' : '\n');
        }
        if (slow && steps > 100_000_000) return;
        long[] want = batches(t, queries);
        if (n <= 200 && !Arrays.equals(want, plain(t, queries))) throw new IllegalStateException("the reference is wrong");
        compare(in.toString(), want);
    }

    static void check(int[] t, int[][] queries, long... expected) throws Exception {
        if (!Arrays.equals(plain(t, queries), expected)) throw new IllegalStateException("bad expected values");
        check(t, queries);
    }

    static void refuse(int[] t, int[][] queries) throws Exception {
        try {
            check(t, queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] randomValues(Random random, int n, int most) {
        int[] t = new int[n];
        for (int i = 0; i < n; i++) t[i] = 1 + random.nextInt(most);
        return t;
    }

    /** sumsOfTen: how many of ten queries are questions; far: ranges reach nearly from end to end. */
    static int[][] randomQueries(Random random, int n, int q, int most, int sumsOfTen, boolean far) {
        int[][] g = new int[q][];
        for (int k = 0; k < q; k++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            if (far) {
                a = 1 + random.nextInt(Math.min(n, 3));
                b = n - random.nextInt(Math.min(n, 3));
            }
            int l = Math.min(a, b), r = Math.max(a, b);
            g[k] = random.nextInt(10) < sumsOfTen
                    ? new int[] {3, l, r} : new int[] {1 + random.nextInt(2), l, r, 1 + random.nextInt(most)};
        }
        return g;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("sumEach")) slow = true;
        int big = 1_000_000;
        refuse(new int[] {1, 2}, new int[][] {{3, 2, 1}});
        refuse(new int[] {1, 2}, new int[][] {{3, 0, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1, 3, 1}});
        refuse(new int[] {1, 2}, new int[][] {{2, 1, 2, 0}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1, 2, big + 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1, 2}});
        refuse(new int[] {1, 2}, new int[][] {{4, 1, 2}});
        refuse(new int[] {big + 1}, new int[][] {{3, 1, 1}});
        refuse(new int[] {1}, new int[0][]);

        // Examples, dry runs and edge cases of the page
        int[] cses = {2, 3, 1, 1, 5, 3};
        check(cses, new int[][] {{3, 3, 5}, {1, 2, 4, 2}, {3, 3, 5}, {2, 2, 4, 5}, {3, 3, 5}}, 7, 11, 15);
        check(cses, new int[][] {{1, 1, 6, 1}, {2, 1, 3, 4}, {1, 1, 6, 2}, {3, 2, 5}}, 24);
        check(new int[] {7}, new int[][] {{3, 1, 1}, {1, 1, 1, 2}, {3, 1, 1}, {2, 1, 1, 5}, {3, 1, 1}}, 7, 9, 5);
        check(new int[] {1, 1, 1, 1}, new int[][] {{1, 1, 4, 5}, {2, 1, 4, 2}, {3, 1, 1}, {3, 1, 4}}, 2, 8);
        check(new int[] {1, 1, 1, 1}, new int[][] {{2, 1, 4, 2}, {1, 1, 4, 5}, {3, 1, 1}, {3, 1, 4}}, 7, 28);
        check(new int[] {1, 2, 3, 4}, new int[][] {{2, 1, 4, 9}, {2, 2, 2, 1}, {3, 1, 4}, {3, 1, 1}, {3, 3, 3}}, 28, 9, 9);
        int[] many = new int[3000];
        Arrays.fill(many, big);
        check(many, new int[][] {{3, 1, 3000}, {1, 1, 3000, big}, {3, 1, 3000}}, 3_000_000_000L, 6_000_000_000L);
        check(new int[] {1, 2}, new int[][] {{1, 1, 2, 3}, {2, 1, 1, 4}});

        Random random = new Random(1735);
        // Every range of small arrays after a few changes
        for (int n = 1; n <= 33; n++) {
            for (int round = 0; round < 6; round++) {
                int changes = 1 + random.nextInt(6), size = changes;
                int[][] g = new int[changes + n * (n + 1) / 2][];
                System.arraycopy(randomQueries(random, n, changes, 9, 0, false), 0, g, 0, changes);
                for (int a = 1; a <= n; a++) for (int b = a; b <= n; b++) g[size++] = new int[] {3, a, b};
                check(randomValues(random, n, 9), g);
            }
            check(randomValues(random, n, big), randomQueries(random, n, 300, big, 4, false));
        }
        for (int n : new int[] {200, 1000, 1023, 1024, 1025}) {
            check(randomValues(random, n, big), randomQueries(random, n, 2000, big, 4, false));
        }
        // Largest inputs: random, nearly the whole array, only questions, only adds of 10^6 and one question
        for (int n : new int[] {131_072, MAX}) {
            check(randomValues(random, n, big), randomQueries(random, n, MAX, big, 5, false));
        }
        check(randomValues(random, MAX, big), randomQueries(random, MAX, MAX, big, 5, true));
        check(randomValues(random, MAX, big), randomQueries(random, MAX, MAX, big, 10, true));
        int[] t = new int[MAX];
        Arrays.fill(t, big);
        int[][] adds = new int[MAX][];
        for (int k = 0; k < MAX; k++) adds[k] = k < MAX - 1 ? new int[] {1, 1, MAX, big} : new int[] {3, 1, MAX};
        check(t, adds);                                     // 200,000 * 200,000 * 10^6 = 4 * 10^16
        System.out.println("PASS " + cases + " cases");
    }
}
