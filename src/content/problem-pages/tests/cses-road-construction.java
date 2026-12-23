import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Road Construction page (run by `npm run problems:verify`).
 * The expected lines for small maps come from a reachability table (Warshall) that is built again for every day.
 * For large maps they come from a recount of the finished map (depth-first search) on a few chosen days, or from
 * the way the map was built.
 * Slow rungs: the program with "survey" walks through the whole map every day and gets only inputs with
 * m * (n + m) up to 3 million. The program with "renameEverywhere" looks at n cities per merge and gets only
 * inputs with n * min(n, m) up to 30 million. The others also run on 100,000 cities and 200,000 roads.
 */
class Tests {
    static int cases = 0;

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
        return buf.toString("US-ASCII").trim();
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static void validate(int n, int[][] roads) {
        if (n < 1 || n > 100_000 || roads.length < 1 || roads.length > 200_000) throw new IllegalStateException("bad size");
        for (int[] r : roads) {
            if (r[0] < 1 || r[1] < 1 || r[0] > n || r[1] > n || r[0] == r[1]) throw new IllegalStateException("bad road");
        }
    }

    /** All expected lines, one table of reachable cities per day. */
    static String[] byTable(int n, int[][] roads) {
        String[] lines = new String[roads.length];
        for (int day = 0; day < roads.length; day++) {
            boolean[][] reach = new boolean[n + 1][n + 1];
            for (int i = 1; i <= n; i++) reach[i][i] = true;
            for (int k = 0; k <= day; k++) reach[roads[k][0]][roads[k][1]] = reach[roads[k][1]][roads[k][0]] = true;
            for (int k = 1; k <= n; k++) {
                for (int i = 1; i <= n; i++) {
                    if (!reach[i][k]) continue;
                    for (int j = 1; j <= n; j++) reach[i][j] |= reach[k][j];
                }
            }
            int components = 0, largest = 0;
            for (int i = 1; i <= n; i++) {
                int members = 0, smallest = 0;
                for (int j = n; j >= 1; j--) {
                    if (reach[i][j]) {
                        members++;
                        smallest = j;
                    }
                }
                if (smallest == i) components++;
                largest = Math.max(largest, members);
            }
            lines[day] = components + " " + largest;
        }
        return lines;
    }

    /** The expected line after the given number of days, by a search over the finished map. */
    static String recount(int n, int[][] roads, int days) {
        List<List<Integer>> adj = new ArrayList<>();
        for (int i = 0; i <= n; i++) adj.add(new ArrayList<>());
        for (int k = 0; k < days; k++) {
            adj.get(roads[k][0]).add(roads[k][1]);
            adj.get(roads[k][1]).add(roads[k][0]);
        }
        boolean[] seen = new boolean[n + 1];
        int[] stack = new int[n];
        int components = 0, largest = 0;
        for (int s = 1; s <= n; s++) {
            if (seen[s]) continue;
            components++;
            int top = 0, members = 0;
            stack[top++] = s;
            seen[s] = true;
            while (top > 0) {
                int c = stack[--top];
                members++;
                for (int next : adj.get(c)) {
                    if (!seen[next]) {
                        seen[next] = true;
                        stack[top++] = next;
                    }
                }
            }
            largest = Math.max(largest, members);
        }
        return components + " " + largest;
    }

    /** Runs the program, or returns null if this rung is too slow for the input. */
    static String[] output(int n, int[][] roads) throws Exception {
        validate(n, roads);
        long m = roads.length;
        if (has("survey") && m * (n + m) > 3_000_000) return null;
        if (has("renameEverywhere") && n * Math.min(n, m) > 30_000_000) return null;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int[] r : roads) in.append(r[0]).append(' ').append(r[1]).append('\n');
        String[] lines = run(in.toString()).split("\\s*\n\\s*");
        if (lines.length != m) throw new AssertionError("n = " + n + ": expected " + m + " lines, got " + lines.length);
        cases++;
        return lines;
    }

    static void check(int n, int[][] roads, String... expected) throws Exception {
        String[] table = byTable(n, roads);
        if (expected.length > 0 && !String.join("|", expected).equals(String.join("|", table))) {
            throw new IllegalStateException("wrong expectation: " + String.join("|", table));
        }
        String[] got = output(n, roads);
        if (!String.join("|", table).equals(String.join("|", got))) {
            throw new AssertionError("n = " + n + ": expected " + String.join("|", table) + ", got " + String.join("|", got));
        }
    }

    static void checkLarge(int n, int[][] roads, String last) throws Exception {
        int m = roads.length;
        if (last != null && !recount(n, roads, m).equals(last)) throw new IllegalStateException("wrong expectation: " + last);
        String[] got = output(n, roads);
        if (got == null) return;
        for (int day : new int[] {1, m / 7 + 1, m / 3 + 1, m / 2 + 1, m}) {
            String want = recount(n, roads, day);
            if (!want.equals(got[day - 1])) throw new AssertionError("n = " + n + ", day " + day + ": expected " + want + ", got " + got[day - 1]);
        }
    }

    static void refuse(int n, int[][] roads) {
        try {
            validate(n, roads);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[][] randomRoads(Random rnd, int n, int m) {
        int[][] roads = new int[m][];
        for (int i = 0; i < m; i++) {
            int a = 1 + rnd.nextInt(n), b = 1 + rnd.nextInt(n - 1);
            roads[i] = new int[] {a, b < a ? b : b + 1};      // two different cities, repeated roads are possible
        }
        return roads;
    }

    /** Neighbouring groups of 1, 2, 4, ... cities are joined at their last cities: the deepest trees. */
    static int[][] pairs(int n) {
        List<int[]> roads = new ArrayList<>();
        for (int half = 1; 2 * half <= n; half *= 2) {
            for (int s = 0; s + 2 * half <= n; s += 2 * half) roads.add(new int[] {s + half, s + 2 * half});
        }
        return roads.toArray(new int[0][]);
    }

    public static void main(String[] args) throws Exception {
        check(5, new int[][] {{1, 2}, {1, 3}, {4, 5}}, "4 2", "3 3", "2 3");                       // the CSES example
        check(6, new int[][] {{1, 2}, {3, 4}, {4, 5}, {2, 5}, {1, 3}},                             // the dry run
                "5 2", "4 2", "3 3", "2 5", "2 5");
        // Edge cases of sections 3 and 7
        check(2, new int[][] {{2, 1}}, "1 2");
        check(3, new int[][] {{1, 2}, {2, 1}, {1, 2}}, "2 2", "2 2", "2 2");
        check(4, new int[][] {{1, 2}, {2, 3}, {3, 1}, {3, 4}}, "3 2", "2 3", "2 3", "1 4");
        check(6, new int[][] {{1, 2}, {3, 4}, {5, 6}}, "5 2", "4 2", "3 2");
        check(5, new int[][] {{4, 5}, {3, 4}, {2, 3}, {1, 2}}, "4 2", "3 3", "2 4", "1 5");
        check(8, pairs(8), "7 2", "6 2", "5 2", "4 2", "3 4", "2 4", "1 8");

        refuse(1, new int[][] {{1, 1}});
        refuse(3, new int[][] {{1, 4}});
        refuse(3, new int[][] {{0, 1}});
        refuse(3, new int[0][]);
        refuse(100_001, new int[][] {{1, 2}});

        Random rnd = new Random(31);
        for (int t = 0; t < 700; t++) {
            int n = 2 + rnd.nextInt(t < 500 ? 8 : 24);
            check(n, randomRoads(rnd, n, 1 + rnd.nextInt(2 * n)));
        }

        for (int n : new int[] {1_000, 5_000, 100_000}) {
            int[][] chain = new int[n - 1][], backwards = new int[n - 1][], star = new int[n - 1][];
            for (int i = 0; i < n - 1; i++) {
                chain[i] = new int[] {i + 1, i + 2};
                backwards[n - 2 - i] = new int[] {i + 1, i + 2};
                star[i] = new int[] {i + 1, n};
            }
            checkLarge(n, chain, "1 " + n);
            checkLarge(n, backwards, "1 " + n);
            checkLarge(n, star, "1 " + n);
            checkLarge(n, pairs(n), null);
            checkLarge(n, randomRoads(rnd, n, 2 * n), null);
        }
        int[][] same = new int[200_000][];
        for (int i = 0; i < same.length; i++) same[i] = new int[] {99_999, 100_000};
        checkLarge(100_000, same, "99999 2");
        System.out.println("PASS " + cases + " cases");
    }
}
