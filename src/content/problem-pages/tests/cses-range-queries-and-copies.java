import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Range Queries and Copies page (run by `npm run problems:verify`).
 * Small cases are compared with real copies of real arrays. Large ones are compared with an offline method: the
 * sets form a tree, and its states are visited one after another on one array with sums of blocks. Two states
 * that are visited one after the other are joined by undoing sets. It shares no code with the page.
 * Slow rungs: the program that copies whole arrays (method "sumEach") only gets inputs with at most 50 million
 * copied or added numbers. The program that follows chains of sets (method "chain") only gets inputs for which
 * the chains have at most 100 million links in total. All others get every input, also n = q = 200,000.
 */
class Tests {
    static final int MAX = 200_000;
    static int cases = 0;
    static boolean copies, chains;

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
        int[][] arrays = new int[queries.length + 1][];
        arrays[0] = start.clone();
        int count = 1, size = 0;
        long[] answers = new long[queries.length];
        for (int[] g : queries) {
            int[] t = arrays[g[1] - 1];
            if (g[0] == 1) t[g[2] - 1] = g[3];
            if (g[0] == 3) arrays[count++] = Arrays.copyOf(t, t.length);
            if (g[0] == 2) {
                long sum = 0;
                for (int i = g[2] - 1; i < g[3]; i++) sum += t[i];
                answers[size++] = sum;
            }
        }
        return Arrays.copyOf(answers, size);
    }

    static final int WIDTH = 512;

    /** State 0 is the start; every set makes a new state from the state of its array. */
    static long[] offline(int[] start, int[][] queries) {
        int q = queries.length, states = 1, arrays = 1, size = 0;
        int[] parent = new int[q + 1], place = new int[q + 1], value = new int[q + 1], now = new int[q + 1];
        int[] stateOf = new int[q], count = new int[q + 2];
        for (int j = 0; j < q; j++) {
            int[] g = queries[j];
            int k = g[1] - 1;
            if (g[0] == 1) {
                parent[states] = now[k];
                place[states] = g[2] - 1;
                value[states] = g[3];
                now[k] = states++;
            } else if (g[0] == 3) {
                now[arrays++] = now[k];
            }
            stateOf[j] = now[k];
        }
        // Order of the states in a depth-first walk, from the sizes of the subtrees
        int[] under = new int[states], position = new int[states], order = new int[states], used = new int[states];
        for (int s = states - 1; s >= 0; s--) {
            under[s]++;
            if (s > 0) under[parent[s]] += under[s];
        }
        for (int s = 1; s < states; s++) {
            position[s] = position[parent[s]] + 1 + used[parent[s]];
            used[parent[s]] += under[s];
        }
        for (int s = 0; s < states; s++) order[position[s]] = s;
        // Questions sorted by the position of their state
        for (int j = 0; j < q; j++) if (queries[j][0] == 2) count[position[stateOf[j]] + 1]++;
        for (int i = 1; i < count.length; i++) count[i] += count[i - 1];
        int[] sorted = new int[count[q + 1]], next = count.clone();
        for (int j = 0; j < q; j++) if (queries[j][0] == 2) sorted[next[position[stateOf[j]]]++] = j;

        int[] t = start.clone(), old = new int[states];
        long[] block = new long[t.length / WIDTH + 1], byQuery = new long[q], answers = new long[q];
        for (int i = 0; i < t.length; i++) block[i / WIDTH] += t[i];
        int here = 0;
        for (int i = 0; i < states; i++) {
            int s = order[i];
            while (i > 0 && here != parent[s]) {            // back to the parent of the next state
                block[place[here] / WIDTH] += old[here] - t[place[here]];
                t[place[here]] = old[here];
                here = parent[here];
            }
            if (i > 0) {
                old[s] = t[place[s]];
                block[place[s] / WIDTH] += value[s] - old[s];
                t[place[s]] = value[s];
                here = s;
            }
            for (int c = count[i]; c < next[i]; c++) {
                int l = queries[sorted[c]][2] - 1, r = queries[sorted[c]][3];
                long sum = 0;
                for (int w = l / WIDTH; w <= (r - 1) / WIDTH; w++) sum += block[w];
                for (int p = l / WIDTH * WIDTH; p < l; p++) sum -= t[p];
                for (int p = r; p < Math.min(t.length, ((r - 1) / WIDTH + 1) * WIDTH); p++) sum -= t[p];
                byQuery[sorted[c]] = sum;
            }
        }
        for (int j = 0; j < q; j++) if (queries[j][0] == 2) answers[size++] = byQuery[j];
        return Arrays.copyOf(answers, size);
    }

    /** queries = {1, k, a, x}, {2, k, a, b} or {3, k}. */
    static void check(int[] t, int[][] queries) throws Exception {
        int n = t.length, q = queries.length, arrays = 1;
        if (n < 1 || n > MAX || q < 1 || q > MAX) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : t) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        long numbers = 0, links = 0;
        int[] depth = new int[q + 2];
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int v : t) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : queries) {
            boolean good = g[0] >= 1 && g[0] <= 3 && g.length == (g[0] == 3 ? 2 : 4) && g[1] >= 1 && g[1] <= arrays;
            if (good && g[0] == 1) good = g[2] >= 1 && g[2] <= n && g[3] >= 1 && g[3] <= 1_000_000_000;
            if (good && g[0] == 2) good = g[2] >= 1 && g[2] <= g[3] && g[3] <= n;
            if (!good) throw new IllegalStateException("bad query: " + Arrays.toString(g));
            if (g[0] != 3) links += depth[g[1]];
            if (g[0] == 1) depth[g[1]]++;
            if (g[0] == 2) numbers += g[3] - g[2] + 1;
            if (g[0] == 3) {
                depth[++arrays] = depth[g[1]];
                numbers += n;
            }
            for (int i = 0; i < g.length; i++) in.append(g[i]).append(i + 1 < g.length ? ' ' : '\n');
        }
        if (copies && numbers > 50_000_000 || chains && links > 100_000_000) return;
        long[] want = offline(t, queries);
        if (n <= 200 && q <= 2000 && !Arrays.equals(want, plain(t, queries))) {
            throw new IllegalStateException("the reference is wrong");
        }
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

    /** Of ten queries, "sets" are sets and "copy" are copies, the rest questions. newest: mostly use the last array. */
    static int[][] randomQueries(Random random, int n, int q, int most, int sets, int copy, boolean newest) {
        int[][] g = new int[q][];
        int arrays = 1;
        for (int j = 0; j < q; j++) {
            int kind = random.nextInt(10), a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            int k = newest && random.nextInt(10) > 0 ? arrays : 1 + random.nextInt(arrays);
            if (kind < sets) {
                g[j] = new int[] {1, k, a, 1 + random.nextInt(most)};
            } else if (kind < sets + copy) {
                g[j] = new int[] {3, k};
                arrays++;
            } else {
                g[j] = new int[] {2, k, Math.min(a, b), Math.max(a, b)};
            }
        }
        return g;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("sumEach")) copies = true;
            if (m.getName().equals("chain")) chains = true;
        }
        int big = 1_000_000_000;
        refuse(new int[] {1, 2}, new int[][] {{2, 1, 2, 1}});
        refuse(new int[] {1, 2}, new int[][] {{2, 2, 1, 1}});
        refuse(new int[] {1, 2}, new int[][] {{3, 2}, {3, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1, 3, 1}});
        refuse(new int[] {1, 2}, new int[][] {{1, 1, 1, 0}});
        refuse(new int[] {1, 2}, new int[][] {{3, 1, 1}});
        refuse(new int[] {big + 1}, new int[][] {{2, 1, 1, 1}});
        refuse(new int[] {1}, new int[0][]);

        // Examples, dry runs and edge cases of the page
        int[] cses = {2, 3, 1, 2, 5};
        check(cses, new int[][] {{3, 1}, {2, 1, 1, 5}, {2, 2, 1, 5}, {1, 2, 2, 5}, {2, 1, 1, 5}, {2, 2, 1, 5}}, 13, 13, 13, 15);
        check(new int[] {4, 1, 3, 2}, new int[][] {{1, 1, 2, 6}, {3, 1}, {1, 1, 4, 9}, {1, 2, 2, 5}, {3, 2}, {1, 3, 1, 7},
                {2, 1, 1, 4}, {2, 2, 1, 4}, {2, 3, 1, 2}}, 22, 14, 12);
        check(new int[] {7}, new int[][] {{3, 1}, {1, 1, 1, 4}, {2, 1, 1, 1}, {2, 2, 1, 1}}, 4, 7);
        check(new int[] {1, 2}, new int[][] {{3, 1}, {3, 2}, {1, 1, 1, 5}, {2, 3, 1, 2}, {2, 1, 1, 2}}, 3, 7);
        check(new int[] {1, 2, 3}, new int[][] {{1, 1, 2, 9}, {1, 1, 2, 4}, {2, 1, 1, 3}, {2, 1, 2, 2}}, 8, 4);
        check(new int[] {1, 2, 3}, new int[][] {{3, 1}, {1, 1, 3, 8}, {1, 2, 1, 8}, {2, 1, 1, 3}, {2, 2, 1, 3}}, 11, 13);
        check(new int[] {big, big, big}, new int[][] {{3, 1}, {1, 2, 1, 1}, {2, 1, 1, 3}, {2, 2, 1, 3}}, 3_000_000_000L, 2_000_000_001L);
        check(new int[] {1, 2}, new int[][] {{3, 1}, {1, 2, 1, 5}});

        Random random = new Random(1737);
        // Every range of every array after a few sets and copies
        for (int n = 1; n <= 12; n++) {
            for (int round = 0; round < 20; round++) {
                int[][] first = randomQueries(random, n, 12, 9, 6, 4, round % 2 == 0);
                int arrays = 1, size = 12;
                for (int[] g : first) if (g[0] == 3) arrays++;
                int[][] g = Arrays.copyOf(first, 12 + arrays * n * (n + 1) / 2);
                for (int k = 1; k <= arrays; k++) {
                    for (int a = 1; a <= n; a++) for (int b = a; b <= n; b++) g[size++] = new int[] {2, k, a, b};
                }
                check(randomValues(random, n, 9), g);
            }
        }
        for (int n : new int[] {33, 100, 200, 1000, 1023, 1024, 1025}) {
            check(randomValues(random, n, big), randomQueries(random, n, 2000, big, 4, 2, false));
            check(randomValues(random, n, big), randomQueries(random, n, 2000, big, 4, 2, true));
        }
        // Largest inputs: random, long chains, sets on one array, only copies, only questions
        check(randomValues(random, 131_072, big), randomQueries(random, 131_072, MAX, big, 4, 2, false));
        check(randomValues(random, MAX, big), randomQueries(random, MAX, MAX, big, 4, 2, false));
        check(randomValues(random, MAX, big), randomQueries(random, MAX, MAX, big, 5, 1, true));
        check(randomValues(random, MAX, big), randomQueries(random, MAX, MAX, big, 5, 0, false));
        check(randomValues(random, MAX, big), randomQueries(random, MAX, MAX, big, 0, 10, false));
        check(randomValues(random, MAX, big), randomQueries(random, MAX, MAX, big, 0, 0, false));
        int[] t = new int[MAX];
        Arrays.fill(t, big);
        int[][] sets = new int[MAX][];
        for (int j = 0; j < MAX; j++) {
            sets[j] = j < MAX - 1 ? new int[] {1, 1, 1 + j, big} : new int[] {2, 1, 1, MAX};
        }
        check(t, sets);                                     // 2 * 10^14, and nearly the largest number of new nodes
        System.out.println("PASS " + cases + " cases");
    }
}
