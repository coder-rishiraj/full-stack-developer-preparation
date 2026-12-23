import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Coin Collector page (run by `npm run problems:verify`).
 * Small inputs are compared with a reference that finds out with a table of all pairs who can reach whom, and
 * then takes the best chain of groups. Large inputs are built from known groups, so the answer is known.
 * Slow rungs: the one that tries all walks (method "walk") gets at most 10 rooms. The one that repeats all
 * tunnels until nothing changes is fast on most inputs. Its worst case, a line with the tunnels in the wrong
 * order, is given to all programs with 2,000 rooms only.
 */
class Tests {
    static int cases = 0;
    static int roomLimit = Integer.MAX_VALUE;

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

    /** Refuses input that the statement does not allow. */
    static void valid(int n, int[] ends) {
        int m = ends.length / 2;
        if (n < 1 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (ends.length % 2 != 0 || m < 1 || m > 200_000) throw new IllegalStateException("bad m");
        for (int v : ends) if (v < 1 || v > n) throw new IllegalStateException("bad end: " + v);
    }

    /** reach[a][b], by allowing one more stop in between each time (Warshall). Shares no code with the page. */
    static boolean[][] closure(int n, int[] ends) {
        boolean[][] reach = new boolean[n + 1][n + 1];
        for (int v = 1; v <= n; v++) reach[v][v] = true;
        for (int i = 0; i < ends.length; i += 2) reach[ends[i]][ends[i + 1]] = true;
        for (int k = 1; k <= n; k++) {
            for (int a = 1; a <= n; a++) {
                if (!reach[a][k]) continue;
                for (int b = 1; b <= n; b++) reach[a][b] |= reach[k][b];
            }
        }
        return reach;
    }

    static int[] random(int n, int m, Random r) {
        int[] ends = new int[2 * m];
        for (int i = 0; i < ends.length; i++) ends[i] = 1 + r.nextInt(n);
        return ends;
    }

    /**
     * A graph whose components are known because it is built from them. The numbers 1..n are cut into `blocks`
     * parts. Each part gets a circle through all its members. All other edges stay inside a part or lead from
     * a part to a later one, so no way leads back. names[] hides the parts; block[name] is the answer.
     */
    static int[] planted(int n, int m, int blocks, boolean mix, int[] block, Random r) {
        int[] name = new int[n + 1], part = new int[n + 1], ends = new int[2 * m];
        for (int v = 1; v <= n; v++) name[v] = v;
        for (int v = n; mix && v > 1; v--) {
            int j = 1 + r.nextInt(v), t = name[v];
            name[v] = name[j];
            name[j] = t;
        }
        for (int v = 1; v <= n; v++) part[v] = 1 + (int) ((long) (v - 1) * blocks / n);
        int used = 0;
        for (int v = 1, first = 1; v <= n; v++) {
            block[name[v]] = part[v];
            boolean last = v == n || part[v + 1] != part[v];
            if (!last || v != first) {
                ends[used++] = name[v];
                ends[used++] = name[last ? first : v + 1];
            }
            if (last && v < n && used < ends.length) {          // on to the next part
                ends[used++] = name[v];
                ends[used++] = name[v + 1];
            }
            if (last) first = v + 1;
        }
        while (used < ends.length) {
            int a = 1 + r.nextInt(n), b = 1 + r.nextInt(n);
            boolean swap = part[a] > part[b];
            ends[used++] = name[swap ? b : a];
            ends[used++] = name[swap ? a : b];
        }
        for (int i = m - 1; mix && i > 0; i--) {
            int j = r.nextInt(i + 1);
            for (int k = 0; k < 2; k++) {
                int t = ends[2 * i + k];
                ends[2 * i + k] = ends[2 * j + k];
                ends[2 * j + k] = t;
            }
        }
        return ends;
    }

    /** 1 -> 2 -> ... -> n, or the other way round. */
    static int[] line(int n, boolean down) {
        int[] ends = new int[2 * (n - 1)];
        for (int v = 1; v < n; v++) {
            ends[2 * v - 2] = down ? v + 1 : v;
            ends[2 * v - 1] = down ? v : v + 1;
        }
        return ends;
    }

    static int[] circle(int n) {
        int[] ends = Arrays.copyOf(line(n, false), 2 * n);
        ends[2 * n - 2] = n;
        ends[2 * n - 1] = 1;
        return ends;
    }

    /** The best sum: longest chain of rooms r1, r2, ... in different groups, each reachable from the one before. */
    static long reference(int[] coins, int[] ends) {
        int n = coins.length;
        boolean[][] reach = closure(n, ends);
        long[] sum = new long[n + 1], best = new long[n + 1];
        for (int a = 1; a <= n; a++) for (int b = 1; b <= n; b++) if (reach[a][b] && reach[b][a]) sum[a] += coins[b - 1];
        long answer = 0;
        for (int a = 1; a <= n; a++) answer = Math.max(answer, from(a, reach, sum, best));
        return answer;
    }

    static long from(int a, boolean[][] reach, long[] sum, long[] best) {
        if (best[a] != 0) return best[a];
        long rest = 0;
        for (int b = 1; b < best.length; b++) {
            if (reach[a][b] && !reach[b][a]) rest = Math.max(rest, from(b, reach, sum, best));
        }
        return best[a] = sum[a] + rest;
    }

    static void expect(long want, int[] coins, int... ends) throws Exception {
        int n = coins.length;
        valid(n, ends);
        for (int k : coins) if (k < 1 || k > 1_000_000_000) throw new IllegalStateException("bad coins: " + k);
        if (n <= 300 && reference(coins, ends) != want) throw new IllegalStateException("bad expected value " + want);
        if (n > roomLimit) return;
        StringBuilder text = new StringBuilder().append(n).append(' ').append(ends.length / 2).append('\n');
        for (int k : coins) text.append(k).append(' ');
        text.append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String got = run(text.toString()).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("n = " + n + (n <= 30 ? " " + Arrays.toString(coins) + " " + Arrays.toString(ends) : "")
                    + ": expected " + want + ", got " + got);
        }
        cases++;
    }

    static void refuse(long want, int[] coins, int... ends) throws Exception {
        try {
            expect(want, coins, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(coins) + " " + Arrays.toString(ends));
    }

    static int[] coins(int n, int most, Random r) {
        int[] coins = new int[n];
        for (int i = 0; i < n; i++) coins[i] = 1 + r.nextInt(most);
        return coins;
    }

    /** The parts of a planted graph are chained 1 -> 2 -> ... -> blocks, so a walk can take all coins. */
    static long all(int[] coins) {
        long sum = 0;
        for (int k : coins) sum += k;
        return sum;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("walk")) roomLimit = 10;
        }
        refuse(0, new int[0], 1, 1);
        refuse(5, new int[] {5});
        refuse(5, new int[] {5}, 1, 2);
        refuse(0, new int[] {0}, 1, 1);
        refuse(1_000_000_001, new int[] {1_000_000_001}, 1, 1);
        refuse(3, new int[] {1, 1}, 1, 2);                  // wrong expected value

        // Examples, dry runs, edge cases
        expect(16, new int[] {4, 5, 2, 7}, 1, 2, 2, 1, 1, 3, 2, 4);
        expect(17, new int[] {3, 1, 1, 6, 2, 4, 6}, 5, 1, 1, 2, 2, 1, 2, 4, 1, 3, 3, 6, 6, 7, 7, 6);
        expect(7, new int[] {7}, 1, 1);
        expect(9, new int[] {1, 9, 3}, 1, 3);
        expect(6, new int[] {1, 2, 3}, 1, 2, 2, 3, 3, 1);
        expect(6, new int[] {1, 2, 3}, 3, 2, 2, 1);
        expect(3, new int[] {1, 2}, 1, 2, 1, 2, 2, 2);
        expect(11, new int[] {5, 6, 9}, 1, 2, 2, 1, 3, 3);
        expect(3_000_000_000L, new int[] {1_000_000_000, 1_000_000_000, 1_000_000_000}, 1, 2, 2, 3);
        expect(9, new int[] {1, 5, 1, 1, 3, 1}, 1, 2, 1, 3, 3, 4, 4, 5, 3, 5, 2, 5);
        // The official CSES tests stored with this site
        expect(47, new int[] {3, 10, 2, 1, 4, 7, 2, 7, 10, 4}, 9, 5, 3, 8, 10, 8, 10, 9, 8, 4, 5, 2, 9, 10, 8, 6, 6, 7, 8, 3, 2, 9, 8, 7, 8, 10, 10, 2, 9, 7, 7, 9, 7, 6, 2, 6, 6, 8, 7, 10);
        expect(46, new int[] {7, 3, 5, 8, 7, 3, 3, 1, 2, 10}, 9, 8, 5, 9, 1, 3, 3, 6, 10, 8, 7, 9, 6, 7, 9, 10, 5, 8, 8, 10, 5, 7, 4, 8, 10, 5, 6, 1, 10, 6, 8, 7, 2, 3, 4, 10, 7, 6, 10, 7);
        expect(40, new int[] {2, 5, 7, 2, 1, 4, 6, 7, 5, 5}, 6, 10, 9, 2, 9, 5, 10, 9, 9, 7, 9, 1, 5, 1, 9, 8, 10, 5, 8, 10, 1, 9, 8, 2, 2, 8, 10, 8, 3, 1, 7, 4, 8, 7, 2, 10, 6, 4, 4, 5);
        expect(47, new int[] {2, 2, 6, 3, 1, 5, 9, 8, 7, 4}, 10, 4, 2, 8, 9, 8, 10, 8, 9, 6, 1, 10, 10, 2, 4, 7, 10, 6, 6, 8, 9, 10, 8, 9, 8, 1, 4, 8, 7, 10, 2, 5, 10, 9, 7, 5, 3, 6, 1, 8);
        expect(54, new int[] {5, 7, 4, 5, 10, 1, 8, 6, 4, 9}, 10, 3, 9, 7, 2, 6, 8, 6, 9, 10, 6, 7, 9, 8, 8, 3, 3, 10, 8, 9, 7, 1, 7, 6, 6, 9, 3, 6, 7, 10, 10, 7, 6, 5, 3, 5, 5, 8, 8, 4);
        expect(2, new int[] {1, 1}, 1, 2);
        expect(16, new int[] {4, 5, 2, 7}, 1, 2, 2, 1, 1, 3, 2, 4);
        expect(250789097, new int[] {250789096, 1}, 1, 2);

        Random r = new Random(43);
        for (int t = 0; t < 1500; t++) {
            int n = 1 + r.nextInt(8);
            int[] coins = coins(n, 1 + r.nextInt(20), r), ends = random(n, 1 + r.nextInt(2 * n), r);
            expect(reference(coins, ends), coins, ends);
        }
        for (int t = 0; t < 60; t++) {
            int n = 2 + r.nextInt(80);
            int[] coins = coins(n, 1_000_000_000, r), ends = random(n, 1 + r.nextInt(2 * n), r);
            expect(reference(coins, ends), coins, ends);
        }
        int[] ones = new int[2_000];
        Arrays.fill(ones, 1);
        int[] wrongOrder = new int[2 * 1_999];
        for (int i = 0; i < 1_999; i++) {                   // the last tunnel of the line comes first
            wrongOrder[2 * i] = 1_999 - i;
            wrongOrder[2 * i + 1] = 2_000 - i;
        }
        expect(2_000, ones, wrongOrder);
        // The largest inputs
        int n = 100_000, m = 200_000;
        int[] rich = new int[n];
        Arrays.fill(rich, 1_000_000_000);
        expect(100_000_000_000_000L, rich, circle(n));
        expect(100_000_000_000_000L, rich, line(n, false));
        for (int blocks : new int[] {1, 2, 300}) {
            int[] coins = coins(n, 1_000_000_000, r);
            expect(all(coins), coins, planted(n, m, blocks, true, new int[n + 1], r));
            expect(all(coins), coins, planted(n, m, blocks, false, new int[n + 1], r));
        }
        int[] coins = coins(n, 1_000_000_000, r);
        expect(all(coins), coins, planted(n, m, 40_000, false, new int[n + 1], r));
        int[] loops = new int[2 * m];
        Arrays.fill(loops, 1);
        long most = 0;
        for (int k : coins) most = Math.max(most, k);
        expect(most, coins, loops);
        System.out.println("PASS " + cases + " cases");
    }
}
