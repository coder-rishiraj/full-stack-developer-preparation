import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the MST Edge Set Check page (run by `npm run problems:verify`).
 * Small graphs: the expected answers come from the list of all spanning trees (every set of n - 1 edges is tried).
 * Medium graphs: a set is right if growing it with the cheapest joining edge again and again reaches Prim's total.
 * Large graphs: from the way the graph was built.
 * Slow rungs: the programs with "cheapestWith" and "levelFits" look at the whole graph for each set, or for each edge of
 * each set, and get only inputs with (edges in all sets + q) * (n + m) up to 10 million. The others also run on
 * 100,000 nodes, 200,000 edges and 200,000 sets.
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

    /** The limits of the statement: simple, connected, weights from 1 to 10^9. */
    static void validate(int n, int[][] edges) {
        if (n < 1 || n > 100_000 || edges.length < 1 || edges.length > 200_000) throw new IllegalStateException("bad size");
        Set<Long> pairs = new HashSet<>();
        int[] label = new int[n + 1];
        for (int v = 1; v <= n; v++) label[v] = v;
        int components = n;
        for (int[] e : edges) {
            if (e[0] < 1 || e[1] < 1 || e[0] > n || e[1] > n || e[0] == e[1]) throw new IllegalStateException("bad edge");
            if (e[2] < 1 || e[2] > 1_000_000_000) throw new IllegalStateException("bad weight");
            if (!pairs.add((long) Math.min(e[0], e[1]) << 20 | Math.max(e[0], e[1]))) throw new IllegalStateException("edge twice");
            int a = top(label, e[0]), b = top(label, e[1]);
            if (a != b) components--;
            label[a] = b;
        }
        if (components != 1) throw new IllegalStateException("not connected");
    }

    static int top(int[] label, int v) {
        while (label[v] != v) v = label[v] = label[label[v]];
        return v;
    }

    /** All spanning trees as sets of bits, found by trying every set of n - 1 edges. */
    static List<Integer> spanningTrees(int n, int[][] edges) {
        List<Integer> trees = new ArrayList<>();
        for (int set = 0; set < 1 << edges.length; set++) {
            if (Integer.bitCount(set) != n - 1) continue;
            int reached = 1 << 1;                                  // grow from node 1
            for (int round = 1; round < n; round++) {
                for (int i = 0; i < edges.length; i++) {
                    if ((set >> i & 1) == 0) continue;
                    int ends = 1 << edges[i][0] | 1 << edges[i][1];
                    if ((reached & ends) != 0) reached |= ends;
                }
            }
            if (Integer.bitCount(reached) == n) trees.add(set);
        }
        return trees;
    }

    static long cost(int tree, int[][] edges) {
        long sum = 0;
        for (int i = 0; i < edges.length; i++) if ((tree >> i & 1) == 1) sum += edges[i][2];
        return sum;
    }

    /** Straight from the statement: is the set part of some spanning tree of the smallest cost? */
    static String byDefinition(int n, int[][] edges, int[][] sets) {
        List<Integer> trees = spanningTrees(n, edges);
        long best = Long.MAX_VALUE;
        for (int t : trees) best = Math.min(best, cost(t, edges));
        StringBuilder out = new StringBuilder();
        for (int[] set : sets) {
            int bits = 0;
            for (int e : set) bits |= 1 << e - 1;
            boolean possible = false;
            for (int t : trees) possible |= cost(t, edges) == best && (t & bits) == bits;
            out.append(possible ? "YES " : "NO ");
        }
        return out.toString().trim();
    }

    /** The sets as text: "1 2, 3" are the sets {1, 2} and {3}; "-" is an empty set. */
    static void check(int n, String text, String setText, String expected) throws Exception {
        int[][] edges = graph(text);
        String[] parts = setText.split(", ");
        int[][] sets = new int[parts.length][];
        for (int s = 0; s < parts.length; s++) {
            sets[s] = parts[s].equals("-") ? new int[0] : Arrays.stream(parts[s].split(" ")).mapToInt(Integer::parseInt).toArray();
        }
        String answers = byDefinition(n, edges, sets);
        if (!answers.equals(expected)) throw new IllegalStateException("wrong expectation: " + answers);
        execute(n, edges, sets, expected);
    }

    /** The statement's limits, and my assumption that no edge appears twice in one set. */
    static void validateSets(int m, int[][] sets) {
        validateSets(m, sets, m);
    }

    /** The CSES example has 8 edges in its sets although m = 6, so it alone gets a higher limit. */
    static void validateSets(int m, int[][] sets, int most) {
        if (sets.length < 1 || sets.length > 200_000) throw new IllegalStateException("bad q");
        int all = 0;
        for (int[] set : sets) {
            all += set.length;
            Set<Integer> seen = new HashSet<>();
            for (int e : set) if (e < 1 || e > m || !seen.add(e)) throw new IllegalStateException("bad set");
        }
        if (all > most) throw new IllegalStateException("too many edges in all sets");
    }

    /** Runs the program, unless this rung is too slow for the input. */
    static void execute(int n, int[][] edges, int[][] sets, String expected) throws Exception {
        validate(n, edges);
        validateSets(edges.length, sets, isExample(edges, sets) ? 8 : edges.length);
        long m = edges.length, work = sets.length;
        for (int[] set : sets) work += set.length;
        if ((has("cheapestWith") || has("levelFits")) && work * (n + m) > 10_000_000) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append(' ').append(sets.length).append('\n');
        for (int[] e : edges) in.append(e[0]).append(' ').append(e[1]).append(' ').append(e[2]).append('\n');
        for (int[] set : sets) {
            in.append(set.length).append('\n');
            for (int i = 0; i < set.length; i++) in.append(i == 0 ? "" : " ").append(set[i]);
            in.append('\n');
        }
        compare(expected, run(in.toString()), n);
    }

    static void compare(String want, String got, int n) {
        String[] x = want.trim().split("\\s+"), y = got.trim().split("\\s+");
        if (x.length != y.length) throw new AssertionError("n = " + n + ": expected " + x.length + " answers, got " + y.length);
        for (int i = 0; i < x.length; i++) {
            if (!x[i].equals(y[i])) throw new AssertionError("n = " + n + ", answer " + (i + 1) + ": expected " + x[i] + ", got " + y[i]);
        }
        cases++;
    }

    static int[][] randomGraph(Random rnd, int n, int m, int maxWeight) {
        List<int[]> pairs = new ArrayList<>(), chosen = new ArrayList<>();
        for (int a = 1; a <= n; a++) for (int b = a + 1; b <= n; b++) pairs.add(new int[] {a, b});
        for (int v = 2; v <= n; v++) chosen.add(new int[] {1 + rnd.nextInt(v - 1), v});       // connected
        java.util.Collections.shuffle(pairs, rnd);
        for (int[] p : pairs) {
            if (chosen.size() >= m) break;
            boolean used = false;
            for (int[] c : chosen) used |= c[0] == p[0] && c[1] == p[1];
            if (!used) chosen.add(p);
        }
        java.util.Collections.shuffle(chosen, rnd);
        int[][] edges = new int[chosen.size()][];
        for (int i = 0; i < edges.length; i++) {
            int[] c = chosen.get(i);
            boolean turn = rnd.nextBoolean();
            edges[i] = new int[] {turn ? c[1] : c[0], turn ? c[0] : c[1], 1 + rnd.nextInt(maxWeight)};
        }
        return edges;
    }

    /**
     * A chain whose weights grow from node to node, in shuffled order, and extra edges on top of it. The heaviest edge
     * between i < j is the chain edge j - 1, so the answers are known. limit[k] is this weight for edge k.
     */
    static int[][] chain(Random rnd, int n, int m, int step, int[] limit) {
        List<int[]> list = new ArrayList<>();
        for (int i = 1; i < n; i++) list.add(new int[] {i, i + 1, i * step, i * step});
        Set<Long> used = new HashSet<>();
        while (list.size() < m) {
            int i = 1 + rnd.nextInt(n), j = 1 + rnd.nextInt(n);
            if (j - i < 2 || !used.add((long) i << 20 | j)) continue;
            int heaviest = (j - 1) * step;
            list.add(new int[] {i, j, rnd.nextBoolean() ? heaviest : Math.min(1_000_000_000, heaviest + 1 + rnd.nextInt(step)), heaviest});
        }
        return split(rnd, list, limit);
    }

    /**
     * Equal components are joined again and again: 2^k nodes, the deepest trees that union by size can build. The
     * heaviest edge between two nodes is the level of the smallest block that contains both.
     */
    static int[][] blocks(Random rnd, int n, int m, int[] limit) {
        List<int[]> list = new ArrayList<>();
        for (int half = 1, weight = 1; half < n; half *= 2, weight++) {
            for (int s = 0; s < n; s += 2 * half) list.add(new int[] {s + half, s + 2 * half, weight, weight});
        }
        Set<Long> used = new HashSet<>();
        for (int[] e : list) used.add((long) e[0] << 20 | e[1]);
        while (list.size() < m) {
            int i = 1 + rnd.nextInt(n), j = 1 + rnd.nextInt(n);
            if (i >= j || !used.add((long) i << 20 | j)) continue;
            int level = 32 - Integer.numberOfLeadingZeros((i - 1) ^ (j - 1));
            list.add(new int[] {i, j, level + rnd.nextInt(2), level});
        }
        return split(rnd, list, limit);
    }

    static int[][] split(Random rnd, List<int[]> list, int[] limit) {
        java.util.Collections.shuffle(list, rnd);
        int[][] edges = new int[list.size()][];
        for (int k = 0; k < edges.length; k++) {
            int[] e = list.get(k);
            edges[k] = new int[] {e[0], e[1], e[2]};
            limit[k] = e[3];
        }
        return edges;
    }

    /** A wheel-like graph on n nodes with 2n - 3 edges of the same weight: a chain, and node 1 joined to all others. */
    static int[][] fan(int n, int weight) {
        int[][] edges = new int[2 * n - 3][];
        for (int i = 1; i < n; i++) edges[i - 1] = new int[] {i, i + 1, weight};
        for (int v = 3; v <= n; v++) edges[n + v - 4] = new int[] {1, v, weight};
        return edges;
    }

    static void refuse(int n, int[][] edges) {
        try {
            validate(n, edges);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void refuseAll() {
        refuse(1, new int[][] {{1, 1, 5}});                        // an edge from a node to itself
        refuse(2, new int[0][]);
        refuse(3, new int[][] {{1, 2, 1}});                        // not connected
        refuse(2, new int[][] {{1, 2, 1}, {2, 1, 3}});             // the same pair twice
        refuse(2, new int[][] {{1, 2, 0}});
        refuse(2, new int[][] {{1, 2, 1_000_000_001}});
        refuse(2, new int[][] {{1, 3, 1}});
        refuse(100_001, new int[][] {{1, 2, 1}});
    }

    /** heaviest[a][b]: the smallest possible maximum on a route from a to b (like Floyd-Warshall). */
    static int[][] bottleneck(int n, int[][] edges) {
        int[][] d = new int[n + 1][n + 1];
        for (int[] row : d) Arrays.fill(row, Integer.MAX_VALUE);
        for (int[] e : edges) d[e[0]][e[1]] = d[e[1]][e[0]] = e[2];
        for (int k = 1; k <= n; k++) {
            for (int i = 1; i <= n; i++) {
                for (int j = 1; j <= n; j++) d[i][j] = Math.min(d[i][j], Math.max(d[i][k], d[k][j]));
            }
        }
        return d;
    }

    /** The total of a minimum spanning tree with Prim's algorithm and a table. */
    static long prim(int n, int[][] edges) {
        int[][] d = new int[n + 1][n + 1];
        for (int[] row : d) Arrays.fill(row, Integer.MAX_VALUE);
        for (int[] e : edges) d[e[0]][e[1]] = d[e[1]][e[0]] = e[2];
        boolean[] in = new boolean[n + 1];
        int[] near = d[1].clone();
        in[1] = true;
        long total = 0;
        for (int round = 1; round < n; round++) {
            int v = 0;
            for (int u = 1; u <= n; u++) if (!in[u] && (v == 0 || near[u] < near[v])) v = u;
            in[v] = true;
            total += near[v];
            for (int u = 1; u <= n; u++) near[u] = Math.min(near[u], d[v][u]);
        }
        return total;
    }

    static int[][] graph(String text) {
        String[] parts = text.split(", ");
        int[][] edges = new int[parts.length][3];
        for (int i = 0; i < parts.length; i++) {
            String[] numbers = parts[i].split(" ");
            for (int k = 0; k < 3; k++) edges[i][k] = Integer.parseInt(numbers[k]);
        }
        return edges;
    }

    static boolean isExample(int[][] edges, int[][] sets) {
        return Arrays.deepToString(edges).equals("[[1, 2, 4], [1, 3, 2], [2, 4, 2], [3, 4, 1], [3, 5, 3], [4, 5, 3]]")
                && Arrays.deepToString(sets).equals("[[2, 3, 4], [1], [2, 6], [5, 6]]");
    }

    /** Random sets with at most m edges together. A set never contains an edge twice. */
    static int[][] randomSets(Random rnd, int m, int largest, boolean empty) {
        List<int[]> sets = new ArrayList<>();
        int left = m;
        while (left > 0) {
            int k = Math.min(left, (empty && largest > 1 ? 0 : 1) + rnd.nextInt(largest));
            Set<Integer> set = new java.util.LinkedHashSet<>();
            while (set.size() < k) set.add(1 + rnd.nextInt(m));
            sets.add(set.stream().mapToInt(Integer::intValue).toArray());
            left -= k;
        }
        return sets.toArray(new int[0][]);
    }

    /** Medium graphs: merge the set, then add the lightest edge between two components until one is left. */
    static boolean growsToBest(int n, int[][] edges, int[] set, long best) {
        int[] label = new int[n + 1];
        for (int v = 1; v <= n; v++) label[v] = v;
        long total = 0;
        int components = n;
        for (int e : set) {
            int[] x = edges[e - 1];
            if (label[x[0]] == label[x[1]]) return false;
            rename(label, label[x[0]], label[x[1]]);
            total += x[2];
            components--;
        }
        for (; components > 1; components--) {
            int[] lightest = null;
            for (int[] x : edges) if (label[x[0]] != label[x[1]] && (lightest == null || x[2] < lightest[2])) lightest = x;
            rename(label, label[lightest[0]], label[lightest[1]]);
            total += lightest[2];
        }
        return total == best;
    }

    static void rename(int[] label, int from, int to) {
        for (int v = 0; v < label.length; v++) if (label[v] == from) label[v] = to;
    }

    /** For graphs from chain(): a set fails with an edge above its limit, or with two edges of equal allowed weight. */
    static String chainAnswers(int[][] edges, int[] limit, int[][] sets) {
        StringBuilder out = new StringBuilder();
        for (int[] set : sets) {
            boolean possible = true;
            Set<Integer> weights = new HashSet<>();
            for (int e : set) possible &= edges[e - 1][2] <= limit[e - 1] && weights.add(edges[e - 1][2]);
            out.append(possible ? "YES " : "NO ");
        }
        return out.toString();
    }

    static void refuseSets(int m, int[][] sets) {
        try {
            validateSets(m, sets);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid set was accepted");
    }

    public static void main(String[] args) throws Exception {
        String example = "1 2 4, 1 3 2, 2 4 2, 3 4 1, 3 5 3, 4 5 3";
        check(5, example, "2 3 4, 1, 2 6, 5 6", "YES NO YES NO");                                // the CSES example
        check(5, "1 2 1, 3 4 1, 2 3 2, 4 5 2, 5 1 2, 1 4 2, 2 5 3", "3 4, 3 4 5, 2 7", "YES NO NO");   // example 2
        // Edge cases of sections 3 and 7
        check(2, "2 1 1000000000", "1", "YES");
        check(3, "1 2 1, 2 3 1, 1 3 1", "1 2 3", "NO");
        check(3, "1 2 1, 1 3 1, 2 3 1", "3 2", "YES");
        check(6, "1 2 1, 1 3 2, 2 3 2, 4 5 1, 4 6 2, 5 6 2, 3 6 5", "2 3", "NO");
        check(6, "1 2 1, 1 3 2, 2 3 2, 4 5 1, 4 6 2, 5 6 2, 3 6 5", "2 5, 1 4 2 6 7", "YES YES");
        check(5, example, "6, 6, 5", "YES YES YES");
        check(5, example, "-, 1, -", "YES NO YES");
        check(4, "1 2 7, 2 3 1, 3 4 5", "3 1 2", "YES");                                         // a tree
        check(4, "1 2 1, 3 4 1, 2 3 2, 1 4 2, 1 3 3", "3 4, 1 2 3", "NO YES");
        refuseAll();
        refuseSets(3, new int[][] {{1, 4}});
        refuseSets(3, new int[][] {{0}});
        refuseSets(3, new int[][] {{1, 2}, {2, 3}});
        refuseSets(3, new int[][] {{2, 2}});
        refuseSets(3, new int[0][]);

        Random rnd = new Random(33);
        for (int t = 0; t < 700; t++) {
            int n = 2 + rnd.nextInt(5);
            int[][] edges = randomGraph(rnd, n, n - 1 + rnd.nextInt(6), 1 + rnd.nextInt(4));
            int[][] sets = randomSets(rnd, edges.length, 1 + rnd.nextInt(Math.min(4, edges.length)), t % 5 == 0 && edges.length > 2);
            execute(n, edges, sets, byDefinition(n, edges, sets));
        }
        for (int t = 0; t < 40; t++) {
            int n = 20 + rnd.nextInt(41);
            int[][] edges = randomGraph(rnd, n, n + rnd.nextInt(3 * n), 10);
            int[][] sets = randomSets(rnd, edges.length, 1 + rnd.nextInt(6), false);
            long best = prim(n, edges);
            StringBuilder want = new StringBuilder();
            for (int[] set : sets) want.append(growsToBest(n, edges, set, best) ? "YES " : "NO ");
            execute(n, edges, sets, want.toString());
        }
        int[] limit = new int[200_000];
        for (int n : new int[] {500, 100_000}) {
            int[][] edges = chain(rnd, n, 2 * n, 1_000_000_000 / n, limit);
            for (int largest : new int[] {1, 4, n / 10}) {                                       // 1: q = m sets of one edge
                int[][] sets = randomSets(rnd, edges.length, largest, false);
                execute(n, edges, sets, chainAnswers(edges, limit, sets));
            }
        }
        int[][] deep = blocks(rnd, 1 << 16, 1 << 17, limit);                                     // sets of one edge
        int[][] single = new int[deep.length][];
        StringBuilder want = new StringBuilder();
        for (int e = 0; e < deep.length; e++) {
            single[e] = new int[] {e + 1};
            want.append(deep[e][2] <= limit[e] ? "YES " : "NO ");
        }
        execute(1 << 16, deep, single, want.toString());
        int[][] equal = fan(100_000, 1_000_000_000);
        int[] path = new int[99_999], everything = new int[equal.length];
        for (int i = 0; i < path.length; i++) path[i] = i + 1;
        for (int i = 0; i < everything.length; i++) everything[i] = i + 1;
        execute(100_000, equal, new int[][] {path, {1, 2, 100_000}, {1, 2}}, "YES NO YES");      // the largest tree
        execute(100_000, equal, new int[][] {everything}, "NO");
        System.out.println("PASS " + cases + " cases");
    }
}
