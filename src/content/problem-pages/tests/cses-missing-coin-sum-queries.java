import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Missing Coin Sum Queries page (run by `npm run problems:verify`).
 * Small cases are compared with a table of all sums that can be made, or with the sorted greedy for larger values.
 * Large ones are compared with a reference that raises all queries at the same time, round by round, with a Fenwick
 * tree over the places; it shares no code with the page and is itself checked against the greedy.
 * Slow rungs: the programs that look at every coin of a range (methods "sortAndWalk" and "sumUpTo") skip inputs whose
 * ranges have more than 20 million coins together. All others also get n = q = 200,000 with the longest ranges, and
 * Fibonacci coins, which need the largest number of rounds.
 */
class Tests {
    static final int MOST = 1_000_000_000;
    static int cases = 0;
    static boolean slow = false;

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

    /** The greedy with sorted coins; for small totals it is checked with a table of all sums. */
    static long plain(int[] x, int a, int b) {
        int[] coins = Arrays.copyOfRange(x, a - 1, b);
        Arrays.sort(coins);
        long missing = 1, total = 0;
        for (int coin : coins) {
            if (coin <= missing) missing += coin;
            total += coin;
        }
        if (total <= 200) {
            boolean[] possible = new boolean[(int) total + 2];
            possible[0] = true;
            for (int coin : coins) for (int s = (int) total; s >= coin; s--) possible[s] |= possible[s - coin];
            int s = 1;
            while (possible[s]) s++;
            if (s != missing) throw new IllegalStateException("the greedy is wrong");
        }
        return missing;
    }

    /** One round for all open queries: coins by value, queries by limit, a Fenwick tree over the places. */
    static long[] fast(int[] x, int[][] queries) {
        int n = x.length;
        long[] coins = new long[n], answers = new long[queries.length];
        for (int i = 0; i < n; i++) coins[i] = ((long) x[i] << 20) + i + 1;
        Arrays.sort(coins);
        Arrays.fill(answers, 1);
        long[] open = new long[queries.length];
        for (int k = 0; k < open.length; k++) open[k] = k;
        while (open.length > 0) {
            for (int k = 0; k < open.length; k++) {
                int query = (int) (open[k] & (1 << 20) - 1);
                open[k] = (Math.min(answers[query], MOST) << 20) + query;
            }
            Arrays.sort(open);
            long[] tree = new long[n + 1];
            int used = 0, left = 0;
            for (long entry : open) {
                int query = (int) (entry & (1 << 20) - 1);
                for (; used < n && coins[used] >> 20 <= entry >> 20; used++) {
                    for (int i = (int) (coins[used] & (1 << 20) - 1); i <= n; i += i & -i) tree[i] += coins[used] >> 20;
                }
                long sum = 1;
                for (int i = queries[query][1]; i > 0; i -= i & -i) sum += tree[i];
                for (int i = queries[query][0] - 1; i > 0; i -= i & -i) sum -= tree[i];
                if (sum > answers[query]) {
                    answers[query] = sum;
                    open[left++] = entry;
                }
            }
            open = Arrays.copyOf(open, left);
        }
        return answers;
    }

    /** Checks the limits of the statement, then compares the program with the reference (or with expected). */
    static void check(int[] x, int[][] queries, long... expected) throws Exception {
        int n = x.length, q = queries.length;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : x) if (v < 1 || v > MOST) throw new IllegalStateException("bad value: " + v);
        long steps = 0;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int v : x) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : queries) {
            if (g.length != 2 || g[0] < 1 || g[0] > g[1] || g[1] > n) {
                throw new IllegalStateException("bad query: " + Arrays.toString(g));
            }
            steps += g[1] - g[0] + 1;
            in.append(g[0]).append(' ').append(g[1]).append('\n');
        }
        long[] want = expected;
        if (steps <= 2_000_000) {
            long[] plain = new long[q];
            for (int k = 0; k < q; k++) plain[k] = plain(x, queries[k][0], queries[k][1]);
            if (expected.length > 0 && !Arrays.equals(plain, expected)) throw new IllegalStateException("bad expected values");
            if (n <= 300 && !Arrays.equals(plain, fast(x, queries))) throw new IllegalStateException("the reference is wrong");
            want = plain;
        } else if (expected.length == 0) {
            want = fast(x, queries);
        }
        if (slow && steps > 20_000_000) return;
        compare(in.toString(), want);
    }

    static void refuse(int[] x, int[][] queries) throws Exception {
        try {
            check(x, queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] values(Random random, int n, int most) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
        return x;
    }

    static int[][] ranges(Random random, int n, int q) {
        int[][] g = new int[q][];
        for (int k = 0; k < q; k++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            g[k] = new int[] {Math.min(a, b), Math.max(a, b)};
        }
        return g;
    }

    /** Ranges that leave out at most 100 places at each end. */
    static int[][] longRanges(Random random, int n, int q) {
        int[][] g = new int[q][];
        for (int k = 0; k < q; k++) g[k] = new int[] {1 + random.nextInt(100), n - random.nextInt(100)};
        return g;
    }

    static int[][] allRanges(int n) {
        int[][] g = new int[n * (n + 1) / 2][];
        int size = 0;
        for (int a = 1; a <= n; a++) for (int b = a; b <= n; b++) g[size++] = new int[] {a, b};
        return g;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("sortAndWalk") || m.getName().equals("sumUpTo")) slow = true;
        }
        refuse(new int[] {1, 2}, new int[][] {{2, 1}});
        refuse(new int[] {1, 2}, new int[][] {{0, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 3}});
        refuse(new int[] {0}, new int[][] {{1, 1}});
        refuse(new int[] {MOST + 1}, new int[][] {{1, 1}});
        refuse(new int[] {1}, new int[0][]);
        refuse(new int[200_000 + 1], new int[][] {{1, 1}});
        // Examples, dry runs and edge cases of the page
        check(new int[] {2, 9, 1, 2, 7}, new int[][] {{2, 4}, {4, 4}, {1, 5}}, 4, 1, 6);
        check(new int[] {6, 1, 20, 3, 1, 2, 9, 4}, new int[][] {{2, 8}, {4, 7}, {1, 3}, {3, 3}}, 41, 7, 2, 1);
        check(new int[] {1}, new int[][] {{1, 1}}, 2);
        check(new int[] {5, 2, 3}, new int[][] {{1, 3}}, 1);
        check(new int[] {1, 1, 1, 1}, new int[][] {{1, 4}, {2, 3}}, 5, 3);
        check(new int[] {8, 4, 2, 1}, new int[][] {{1, 4}, {1, 3}, {3, 4}}, 16, 1, 4);
        check(new int[] {1, 3}, new int[][] {{1, 2}}, 2);
        check(new int[] {1, 2, 3, 7, 14}, new int[][] {{1, 5}, {1, 4}, {1, 3}}, 28, 14, 7);
        check(new int[] {MOST}, new int[][] {{1, 1}}, 1);

        Random random = new Random(2184);
        for (int n = 1; n <= 40; n++) {
            for (int most : new int[] {2, 5, n + 3, 1000}) check(values(random, n, most), allRanges(n));
            int[] x = new int[n];                           // values of all sizes, so that some ranges get far
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(1 << random.nextInt(29));
            check(x, allRanges(n));
        }
        for (int n : new int[] {63, 64, 65, 300}) {
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(1 << random.nextInt(29));
            check(x, ranges(random, n, 5000));
        }
        // Largest inputs
        int n = 200_000;
        for (int size : new int[] {131_071, 131_072, n}) {
            int[] x = new int[size];
            for (int i = 0; i < size; i++) x[i] = Math.min(MOST, 1 + random.nextInt(1 << random.nextInt(31)));
            check(x, ranges(random, size, n));
        }
        // The coins 1, 2, 3, 5, 8, ... once in the middle, 10^9 everywhere else
        int[] fibonacci = new int[n], same = new int[n];
        Arrays.fill(fibonacci, MOST);
        for (int i = n / 2, now = 1, next = 2; now <= MOST; i++) {
            fibonacci[i] = now;
            int sum = now + next;
            now = next;
            next = sum;
        }
        Arrays.fill(same, MOST);
        check(fibonacci, new int[][] {{100_001, 100_043}, {1, n}}, 1_836_311_902L, 1_836_311_902L + 199_957L * MOST);
        long[] long1 = new long[n], long2 = new long[n];
        int[][] wide = longRanges(random, n, n);
        for (int k = 0; k < n; k++) {
            long1[k] = 1_836_311_902L + (wide[k][1] - wide[k][0] + 1 - 43L) * MOST;
            long2[k] = 1;
        }
        check(fibonacci, wide, long1);
        check(same, wide, long2);
        same[n / 2] = 1;
        check(same, new int[][] {{1, n}}, 2);
        int[] ones = new int[n];
        Arrays.fill(ones, 1);
        check(ones, wide);
        System.out.println("PASS " + cases + " cases");
    }
}
