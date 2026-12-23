import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Road Reparation page (run by `npm run problems:verify`).
 * The expected answer comes from Boruvka's algorithm, which no program on the page uses. On maps with at most
 * 12 roads it is compared with a search over all sets of roads.
 * Slow rungs: the program with "tryAllSelections" doubles its work with each road and gets only inputs with at
 * most 15 roads. The program with "searchFinds" searches the map once per road and gets only inputs with
 * n * m up to 5 million. The others also run on 100,000 cities and 200,000 roads.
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
        Set<Long> used = new HashSet<>();
        for (int[] r : roads) {
            if (r[0] < 1 || r[1] < 1 || r[0] > n || r[1] > n || r[0] == r[1]) throw new IllegalStateException("bad road");
            if (r[2] < 1 || r[2] > 1_000_000_000) throw new IllegalStateException("bad cost");
            if (!used.add(Math.min(r[0], r[1]) * 1_000_000L + Math.max(r[0], r[1]))) throw new IllegalStateException("two roads between the same cities");
        }
    }

    /** Boruvka: in each phase, every group picks its cheapest way out. Ties are decided by the road number. */
    static String boruvka(int n, int[][] roads) {
        int[] group = new int[n + 1];
        for (int c = 1; c <= n; c++) group[c] = c;
        int groups = n;
        long total = 0;
        while (groups > 1) {
            int[] pick = new int[n + 1];
            Arrays.fill(pick, -1);
            for (int i = 0; i < roads.length; i++) {
                int x = group[roads[i][0]], y = group[roads[i][1]];
                if (x == y) continue;
                if (pick[x] < 0 || roads[i][2] < roads[pick[x]][2]) pick[x] = i;
                if (pick[y] < 0 || roads[i][2] < roads[pick[y]][2]) pick[y] = i;
            }
            int[] up = new int[n + 1];
            for (int c = 1; c <= n; c++) up[c] = c;
            int before = groups;
            for (int g = 1; g <= n; g++) {
                if (pick[g] < 0) continue;
                int x = group[roads[pick[g]][0]], y = group[roads[pick[g]][1]];
                while (up[x] != x) x = up[x];
                while (up[y] != y) y = up[y];
                if (x == y) continue;
                up[Math.max(x, y)] = Math.min(x, y);
                total += roads[pick[g]][2];
                groups--;
            }
            if (groups == before) return "IMPOSSIBLE";
            for (int c = 1; c <= n; c++) up[c] = up[up[c]];      // smaller numbers are finished already
            for (int c = 1; c <= n; c++) group[c] = up[group[c]];
        }
        return String.valueOf(total);
    }

    /** All sets of roads. A set counts if a depth-first search over it reaches every city. */
    static String allSets(int n, int[][] roads) {
        long best = Long.MAX_VALUE;
        for (int set = 0; set < 1 << roads.length; set++) {
            boolean[] seen = new boolean[n + 1];
            if (reach(1, set, roads, seen) < n) continue;
            long sum = 0;
            for (int i = 0; i < roads.length; i++) if ((set >> i & 1) == 1) sum += roads[i][2];
            best = Math.min(best, sum);
        }
        return best == Long.MAX_VALUE ? "IMPOSSIBLE" : String.valueOf(best);
    }

    static int reach(int city, int set, int[][] roads, boolean[] seen) {
        seen[city] = true;
        int count = 1;
        for (int i = 0; i < roads.length; i++) {
            if ((set >> i & 1) == 0) continue;
            if (roads[i][0] == city && !seen[roads[i][1]]) count += reach(roads[i][1], set, roads, seen);
            if (roads[i][1] == city && !seen[roads[i][0]]) count += reach(roads[i][0], set, roads, seen);
        }
        return count;
    }

    static void check(int n, int[][] roads, String onPage) throws Exception {
        validate(n, roads);
        String want = boruvka(n, roads);
        if (onPage != null && !onPage.equals(want)) throw new IllegalStateException("wrong expectation: " + onPage + ", not " + want);
        if (roads.length <= 12 && !allSets(n, roads).equals(want)) throw new IllegalStateException("the two test methods disagree");
        if (has("tryAllSelections") && roads.length > 15) return;
        if (has("searchFinds") && (long) n * roads.length > 5_000_000) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(roads.length).append('\n');
        for (int[] r : roads) in.append(r[0]).append(' ').append(r[1]).append(' ').append(r[2]).append('\n');
        String got = run(in.toString());
        if (!got.equals(want)) {
            throw new AssertionError("n = " + n + ", m = " + roads.length + (roads.length < 20 ? " " + Arrays.deepToString(roads) : "")
                    + ": expected " + want + ", got " + got);
        }
        cases++;
    }

    static void refuse(int n, int[][] roads) {
        try {
            validate(n, roads);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** m different roads. With "whole", a random tree is part of them, so an answer exists. */
    static int[][] random(Random rnd, int n, int m, int maxCost, boolean whole) {
        Set<Long> used = new HashSet<>();
        List<int[]> roads = new ArrayList<>();
        int[] city = new int[n];
        List<Integer> names = new ArrayList<>();
        for (int i = 1; i <= n; i++) names.add(i);
        Collections.shuffle(names, rnd);
        for (int i = 0; i < n; i++) city[i] = names.get(i);
        m = (int) Math.min(m, (long) n * (n - 1) / 2);
        for (int i = 1; whole && i < n; i++) add(roads, used, city[i], city[rnd.nextInt(i)], 1 + rnd.nextInt(maxCost));
        while (roads.size() < m) add(roads, used, 1 + rnd.nextInt(n), 1 + rnd.nextInt(n), 1 + rnd.nextInt(maxCost));
        Collections.shuffle(roads, rnd);
        return roads.toArray(new int[0][]);
    }

    static void add(List<int[]> roads, Set<Long> used, int a, int b, int cost) {
        if (a != b && used.add(Math.min(a, b) * 1_000_000L + Math.max(a, b))) roads.add(new int[] {a, b, cost});
    }

    public static void main(String[] args) throws Exception {
        check(5, new int[][] {{1, 2, 3}, {2, 3, 5}, {2, 4, 2}, {3, 4, 8}, {5, 1, 7}, {5, 4, 4}}, "14");  // the CSES example
        check(5, new int[][] {{1, 2, 1}, {2, 3, 2}, {1, 3, 2}, {3, 4, 5}, {4, 5, 3}, {2, 5, 5}}, "11");  // the dry run
        // Edge cases of sections 3 and 7
        check(4, new int[][] {{1, 2, 4}, {3, 4, 6}}, "IMPOSSIBLE");
        check(4, new int[][] {{1, 2, 1}, {2, 3, 1}, {1, 3, 1}}, "IMPOSSIBLE");
        check(2, new int[][] {{2, 1, 1_000_000_000}}, "1000000000");
        check(4, new int[][] {{1, 2, 7}, {2, 3, 7}, {3, 4, 7}, {4, 1, 7}, {1, 3, 7}}, "21");
        check(4, new int[][] {{1, 2, 1_000_000_000}, {2, 3, 1_000_000_000}, {3, 4, 1_000_000_000}}, "3000000000");
        // One city needs no road. The statement's rules leave no legal road for it, so this input is outside the guard.
        if (!run("1 0\n").equals("0")) throw new AssertionError("one city without roads must cost 0");
        cases++;

        refuse(1, new int[][] {{1, 1, 5}});
        refuse(3, new int[][] {{1, 2, 5}, {2, 1, 6}});
        refuse(3, new int[][] {{1, 2, 0}});
        refuse(3, new int[][] {{1, 2, 1_000_000_001}});
        refuse(3, new int[][] {{1, 4, 1}});
        refuse(3, new int[0][]);
        refuse(100_001, new int[][] {{1, 2, 1}});

        Random rnd = new Random(1675);
        for (int t = 0; t < 600; t++) {
            int n = 2 + rnd.nextInt(6);
            check(n, random(rnd, n, 1 + rnd.nextInt(11), t % 3 == 0 ? 1_000_000_000 : 4, t % 2 == 0), null);
        }
        for (int t = 0; t < 150; t++) {
            int n = 10 + rnd.nextInt(40);
            check(n, random(rnd, n, n + rnd.nextInt(3 * n), t % 2 == 0 ? 5 : 1000, t % 5 != 0), null);
        }
        check(1_000, random(rnd, 1_000, 5_000, 100, true), null);

        int n = 100_000;
        int[][] chain = new int[n - 1][], star = new int[n - 1][];
        for (int i = 0; i < n - 1; i++) {
            chain[i] = new int[] {i + 1, i + 2, 1_000_000_000};
            star[i] = new int[] {n, i + 1, i + 1};
        }
        check(n, chain, "99999000000000");
        check(n, star, "4999950000");
        check(n, random(rnd, n, 200_000, 1_000_000_000, true), null);
        check(n, random(rnd, n, 200_000, 3, true), null);
        check(n, random(rnd, n, 200_000, 1_000_000_000, false), "IMPOSSIBLE");
        System.out.println("PASS " + cases + " cases");
    }
}
