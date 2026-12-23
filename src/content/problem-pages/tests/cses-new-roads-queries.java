import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the New Roads Queries page (run by `npm run problems:verify`).
 * With up to 1,500 cities, the test keeps a name per city and renames a whole group for each useful road. When two
 * groups meet, it writes the day into a table for each pair. That shares no code with the page. For 200,000 cities
 * the inputs have known answers: roads along a line in a random order (the answer is the largest day between the
 * two cities, taken from a table of maximums), and groups that double again and again.
 * Slow rungs: the program that spreads for each question and day (method "canTravel") only gets inputs with
 * q * m * m up to 200,000. The program that asks all open questions each day (method "askOpen") only gets inputs
 * with q * m up to 20 million.
 */
class Tests {
    static int cases = 0;
    static long mostSquares = Long.MAX_VALUE, mostAsks = Long.MAX_VALUE;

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

    static void guard(int n, int[][] roads, int[][] queries) {
        int m = roads.length, q = queries.length;
        if (n < 1 || n > 200_000 || m < 1 || m > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size");
        for (int[][] pairs : new int[][][] {roads, queries}) {
            for (int[] p : pairs) {
                if (p.length != 2 || Math.min(p[0], p[1]) < 1 || Math.max(p[0], p[1]) > n) throw new IllegalStateException("bad city");
            }
        }
    }

    /** day[a][b] for all pairs, by renaming groups. */
    static int[] plain(int n, int[][] roads, int[][] queries) {
        int[][] day = new int[n + 1][n + 1];
        int[] name = new int[n + 1];
        for (int c = 1; c <= n; c++) {
            Arrays.fill(day[c], -1);
            day[c][c] = 0;
            name[c] = c;
        }
        for (int d = 1; d <= roads.length; d++) {
            int s = name[roads[d - 1][0]], t = name[roads[d - 1][1]];
            if (s == t) continue;
            for (int a = 1; a <= n; a++) {
                if (name[a] != s) continue;
                for (int b = 1; b <= n; b++) if (name[b] == t) day[a][b] = day[b][a] = d;
            }
            for (int c = 1; c <= n; c++) if (name[c] == s) name[c] = t;
        }
        int[] out = new int[queries.length];
        for (int i = 0; i < out.length; i++) out[i] = day[queries[i][0]][queries[i][1]];
        return out;
    }

    static void compare(int n, int[][] roads, int[][] queries, int[] want) throws Exception {
        guard(n, roads, queries);
        long m = roads.length, q = queries.length;
        if (q * m * m > mostSquares || q * m > mostAsks) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append(' ').append(q).append('\n');
        for (int[] p : roads) in.append(p[0]).append(' ').append(p[1]).append('\n');
        for (int[] p : queries) in.append(p[0]).append(' ').append(p[1]).append('\n');
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " lines, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("n = " + n + ", question " + (i + 1) + ": expected " + want[i] + " but got " + got[i]);
            }
        }
        cases++;
    }

    static int[][] pairs(String text) {
        String[] parts = text.split(", ");
        int[][] out = new int[parts.length][];
        for (int i = 0; i < out.length; i++) {
            String[] t = parts[i].split(" ");
            out[i] = new int[] {Integer.parseInt(t[0]), Integer.parseInt(t[1])};
        }
        return out;
    }

    static void check(int n, String roads, String queries, int... expected) throws Exception {
        int[][] r = pairs(roads), q = pairs(queries);
        guard(n, r, q);
        if (!Arrays.equals(plain(n, r, q), expected)) throw new IllegalStateException("bad expected values: " + roads);
        compare(n, r, q, expected);
    }

    static void refuse(int n, String roads, String queries, int... expected) throws Exception {
        try {
            check(n, roads, queries, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] randomPairs(Random random, int n, int count) {
        int[][] out = new int[count][];
        for (int i = 0; i < count; i++) out[i] = new int[] {1 + random.nextInt(n), 1 + random.nextInt(n)};
        return out;
    }

    /** Roads i - i+1 in the given order of days; an answer is the largest day between the two cities. */
    static void line(Random random, int n, int[] order, int[][] queries) throws Exception {
        int[][] roads = new int[n - 1][], max = new int[18][n + 1];
        for (int d = 1; d < n; d++) {
            int i = order[d - 1];
            roads[d - 1] = random.nextBoolean() ? new int[] {i, i + 1} : new int[] {i + 1, i};
            max[0][i] = d;
        }
        for (int j = 1; j < 18; j++) {
            for (int i = 1; i + (1 << j) <= n; i++) max[j][i] = Math.max(max[j - 1][i], max[j - 1][i + (1 << (j - 1))]);
        }
        int[] want = new int[queries.length];
        for (int k = 0; k < want.length; k++) {
            int a = Math.min(queries[k][0], queries[k][1]), b = Math.max(queries[k][0], queries[k][1]);
            if (a == b) continue;
            int j = 31 - Integer.numberOfLeadingZeros(b - a);
            want[k] = Math.max(max[j][a], max[j][b - (1 << j)]);
        }
        compare(n, roads, queries, want);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("canTravel")) mostSquares = 200_000;
            if (m.getName().equals("askOpen")) mostAsks = 20_000_000;
        }
        refuse(2, "1 3", "1 2", -1);
        refuse(2, "1 2", "0 2", -1);
        refuse(0, "1 1", "1 1", 0);
        refuse(2, "1 2", "1 2", 2);                         // the expected value is wrong

        // Examples, dry runs, edge cases and the inputs of the claimed bugs
        check(5, "1 2, 2 3, 1 3, 2 5", "1 3, 3 4, 3 5", 2, -1, 4);
        String roads2 = "1 2, 3 4, 5 6, 2 1, 2 4, 6 3";
        check(7, roads2, "1 4, 5 1, 3 4, 2 2, 7 1", 5, 6, 2, 0, -1);
        check(1, "1 1", "1 1", 0);
        check(2, "1 1, 1 2, 2 1", "1 2, 2 1, 2 2", 2, 2, 0);
        check(3, "1 1, 1 2", "1 3, 3 3, 2 1", -1, 0, 2);
        check(4, "1 2, 2 3, 3 4", "4 1, 1 4, 2 3, 1 2", 3, 3, 2, 1);
        check(4, "3 4, 2 3, 1 2", "4 1, 3 4", 3, 1);
        check(4, "1 2, 3 4", "1 3, 2 4", -1, -1);
        check(8, "1 2, 3 4, 5 6, 7 8, 1 3, 5 7, 1 5", "2 8, 2 4, 8 6, 4 3", 7, 5, 6, 2);

        Random random = new Random(2101);
        for (int round = 0; round < 1500; round++) {
            int n = 1 + random.nextInt(round % 10 == 0 ? 40 : 9), m = 1 + random.nextInt(round % 10 == 0 ? 60 : 14);
            int[][] roads = randomPairs(random, n, m), queries = randomPairs(random, n, 1 + random.nextInt(20));
            guard(n, roads, queries);
            compare(n, roads, queries, plain(n, roads, queries));
        }
        // Medium: names per city are still fast enough
        for (int m : new int[] {700, 1500, 6000}) {
            int[][] roads = randomPairs(random, 1500, m), queries = randomPairs(random, 1500, 3000);
            compare(1500, roads, queries, plain(1500, roads, queries));
        }
        int[][] many = randomPairs(random, 1500, 200_000), ask = randomPairs(random, 1500, 200_000);
        compare(1500, many, ask, plain(1500, many, ask));

        // Large: a line, built from left to right, from right to left, and in random order
        int n = 200_000;
        int[] order = new int[n - 1];
        for (int i = 0; i < n - 1; i++) order[i] = i + 1;
        line(random, n, order, randomPairs(random, n, 200_000));
        for (int i = 0; i < n - 1; i++) order[i] = n - 1 - i;
        line(random, n, order, randomPairs(random, n, 200_000));
        for (int i = n - 2; i > 0; i--) {
            int j = random.nextInt(i + 1), h = order[i];
            order[i] = order[j];
            order[j] = h;
        }
        line(random, n, order, randomPairs(random, n, 200_000));

        // Large: groups double 17 times. Cities a and b meet on the day of the block that joins them.
        int p = 1 << 17, day = 0;
        int[][] roads = new int[p - 1][], queries = randomPairs(random, p, 200_000);
        int[] firstOfRound = new int[17], want = new int[queries.length];
        for (int j = 0; j < 17; j++) {
            firstOfRound[j] = day + 1;
            for (int s = 0; s < p; s += 2 << j) roads[day++] = new int[] {s + 1, s + (1 << j) + 1};
        }
        for (int k = 0; k < want.length; k++) {
            int a = queries[k][0] - 1, b = queries[k][1] - 1;
            if (a == b) continue;
            int j = 0;
            while (a >> (j + 1) != b >> (j + 1)) j++;
            want[k] = firstOfRound[j] + (a >> (j + 1));
        }
        compare(p, roads, queries, want);
        System.out.println("PASS " + cases + " cases");
    }
}
