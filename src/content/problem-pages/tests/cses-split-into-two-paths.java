import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Split into Two Paths page (run by `npm run problems:verify`).
 * Any valid answer is accepted: a YES is checked node by node and edge by edge. Whether two paths exist is
 * known from a brute force over all subsets (up to 11 nodes), from a table over all pairs of path ends in both
 * directions (up to 60 nodes), or from the way in which a large graph was built.
 * Slow rungs: the one with the method "place" (2^n) gets at most 14 nodes, the one with the table "can"
 * (n^2 / 2 entries) at most 3,000.
 */
class Tests {
    static int cases = 0;
    static int nodeLimit = Integer.MAX_VALUE;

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

    static void validate(int n, int[] ends) {
        if (n < 2 || n > 200_000) throw new IllegalStateException("bad n: " + n);
        if (ends.length > 1_000_000 || ends.length % 2 != 0) throw new IllegalStateException("bad m");
        for (int v : ends) if (v < 1 || v > n) throw new IllegalStateException("bad node: " + v);
        if (topological(n, ends) == null) throw new IllegalStateException("the graph has a circle");
    }

    /** rank[v] = place in a topological order, or null if there is a circle. */
    static int[] topological(int n, int[] ends) {
        int[] first = new int[n + 2], in = new int[n + 1], to = new int[ends.length / 2], rank = new int[n + 1];
        for (int i = 0; i < ends.length; i += 2) {
            first[ends[i] + 1]++;
            in[ends[i + 1]]++;
        }
        for (int v = 1; v <= n + 1; v++) first[v] += first[v - 1];
        int[] at = first.clone();
        for (int i = 0; i < ends.length; i += 2) to[at[ends[i]]++] = ends[i + 1];
        int[] stack = new int[n];
        int top = 0, done = 0;
        for (int v = 1; v <= n; v++) if (in[v] == 0) stack[top++] = v;
        while (top > 0) {
            int v = stack[--top];
            rank[v] = done++;
            for (int k = first[v]; k < first[v + 1]; k++) if (--in[to[k]] == 0) stack[top++] = to[k];
        }
        return done == n ? rank : null;
    }

    static boolean[][] matrix(int n, int[] ends) {
        boolean[][] edge = new boolean[n + 1][n + 1];
        for (int i = 0; i < ends.length; i += 2) edge[ends[i]][ends[i + 1]] = true;
        return edge;
    }

    /** Tries every subset as the first path and all other nodes as the second one. */
    static boolean subsets(int n, int[] ends) {
        boolean[][] edge = matrix(n, ends);
        int[] rank = topological(n, ends), order = new int[n];
        for (int v = 1; v <= n; v++) order[rank[v]] = v;
        for (int mask = 0; mask < 1 << n; mask++) {
            int[] last = new int[2];
            boolean fine = true;
            for (int i = 0; i < n && fine; i++) {
                int s = mask >> i & 1;
                fine = last[s] == 0 || edge[last[s]][order[i]];
                last[s] = order[i];
            }
            if (fine) return true;
        }
        return false;
    }

    /** ways[a][b]: the paths can be at a and b, and all nodes before the later one are used. */
    static boolean pairs(int n, int[] ends) {
        boolean[][] edge = matrix(n, ends);
        int[] rank = topological(n, ends), order = new int[n + 1];
        for (int v = 1; v <= n; v++) order[rank[v] + 1] = v;
        boolean[][] ways = new boolean[n + 1][n + 1];
        ways[0][0] = true;
        for (int i = 0; i < n; i++) {                            // the later end is i, the next node is i + 1
            for (int j = 0; j <= i; j++) {
                for (int[] p : new int[][] {{i, j}, {j, i}}) {
                    if (!ways[p[0]][p[1]]) continue;
                    if (p[0] == 0 || edge[order[p[0]]][order[i + 1]]) ways[i + 1][p[1]] = true;
                    if (p[1] == 0 || edge[order[p[1]]][order[i + 1]]) ways[p[0]][i + 1] = true;
                }
            }
        }
        for (int j = 0; j < n; j++) if (ways[n][j] || ways[j][n]) return true;
        return false;
    }

    /** Null if the output is right. */
    static String problem(int n, int[] ends, String output, boolean possible) {
        StringTokenizer t = new StringTokenizer(output);
        if (!t.hasMoreTokens()) return "no output";
        String word = t.nextToken();
        if (word.equals("NO")) return possible ? "two paths exist, but got NO" : t.hasMoreTokens() ? "text after NO" : null;
        if (!word.equals("YES")) return "bad first word " + word;
        if (!possible) return "expected NO, but got YES";
        Set<Long> edges = new HashSet<>();
        for (int i = 0; i < ends.length; i += 2) edges.add(ends[i] * 1_000_000L + ends[i + 1]);
        boolean[] seen = new boolean[n + 1];
        int count = 0;
        for (int p = 0; p < 2; p++) {
            if (!t.hasMoreTokens()) return "path " + (p + 1) + " is missing";
            int length = Integer.parseInt(t.nextToken()), last = 0;
            for (int i = 0; i < length; i++) {
                if (!t.hasMoreTokens()) return "path " + (p + 1) + " is too short";
                int v = Integer.parseInt(t.nextToken());
                if (v < 1 || v > n || seen[v]) return "node " + v + " is not allowed here";
                if (last != 0 && !edges.contains(last * 1_000_000L + v)) return "no edge from " + last + " to " + v;
                seen[v] = true;
                last = v;
                count++;
            }
        }
        return t.hasMoreTokens() ? "too much output" : count < n ? "only " + count + " nodes are used" : null;
    }

    static void compare(int n, int[] ends, boolean possible) throws Exception {
        if (n > nodeLimit) return;
        validate(n, ends);
        StringBuilder input = new StringBuilder().append(n).append(' ').append(ends.length / 2).append('\n');
        for (int i = 0; i < ends.length; i += 2) input.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String wrong = problem(n, ends, run(input.toString()), possible);
        if (wrong != null) throw new AssertionError("n = " + n + (n <= 14 ? " " + Arrays.toString(ends) : "") + ": " + wrong);
        cases++;
    }

    static void check(int n, int... ends) throws Exception {
        validate(n, ends);
        boolean want = pairs(n, ends);
        if (n <= 11 && want != subsets(n, ends)) throw new IllegalStateException("the references differ");
        compare(n, ends, want);
    }

    static void expect(boolean want, int n, int... ends) throws Exception {
        validate(n, ends);
        if (pairs(n, ends) != want) throw new IllegalStateException("bad expected value");
        check(n, ends);
    }

    static void refuse(int n, int... ends) throws Exception {
        try {
            check(n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    static void mustFail(int n, int[] ends, String output, boolean possible) {
        if (problem(n, ends, output, possible) == null) throw new AssertionError("a wrong output was accepted: " + output);
    }

    static int[] names(int n, Random r) {
        int[] name = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            int j = 1 + r.nextInt(i);
            name[i] = name[j];
            name[j] = i;
        }
        return name;
    }

    /** Two hidden paths over all nodes, switching with probability 1 / turn, plus random edges that go forward. */
    static int[] hidden(int n, int m, int turn, int reach, Random r) {
        int[] name = names(n, r), ends = new int[2 * m], last = new int[2];
        int k = 0, s = 0;
        for (int i = 1; i <= n; i++) {
            if (r.nextInt(turn) == 0) s = 1 - s;
            if (last[s] != 0) {
                ends[k++] = name[last[s]];
                ends[k++] = name[i];
            }
            last[s] = i;
        }
        while (k < ends.length) {
            int a = 1 + r.nextInt(n - 1);
            ends[k++] = name[a];
            ends[k++] = name[Math.min(n, a + 1 + r.nextInt(reach))];
        }
        for (int i = m - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            for (int c = 0; c < 2; c++) {
                int x = ends[2 * i + c];
                ends[2 * i + c] = ends[2 * j + c];
                ends[2 * j + c] = x;
            }
        }
        return ends;
    }

    /** For i = 1..n - gap: an edge from i to i + step for each given step. */
    static int[] steps(int n, int... step) {
        int[] ends = new int[2 * n * step.length];
        int k = 0;
        for (int i = 1; i <= n; i++) {
            for (int s : step) {
                if (i + s > n) continue;
                ends[k++] = i;
                ends[k++] = i + s;
            }
        }
        return Arrays.copyOf(ends, k);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("place")) nodeLimit = 14;
        boolean slowTable = false;
        for (Field f : Main.class.getDeclaredFields()) if (f.getName().equals("can")) slowTable = true;
        if (slowTable) nodeLimit = 3_000;
        refuse(1);
        refuse(3, 1, 4);
        refuse(3, 1, 2, 2, 3, 3, 1);
        refuse(2, 1, 1);
        int[] example = {1, 2, 1, 4, 3, 4, 4, 5};
        mustFail(5, example, "YES 2 1 2 3 3 5 4", true);
        mustFail(5, example, "YES 2 1 2 2 3 4", true);
        mustFail(5, example, "YES 3 1 2 4 2 3 5", true);
        mustFail(5, example, "NO", true);

        // Examples, dry runs, edge cases, and the examples for mistakes
        expect(true, 5, example);
        expect(false, 5, 1, 2, 1, 3, 1, 4, 1, 5);
        expect(true, 7, 3, 5, 1, 3, 3, 4, 6, 7, 4, 6, 2, 7, 1, 4, 2, 3);
        expect(true, 2);
        expect(false, 3);
        expect(true, 2, 2, 1);
        expect(true, 4, 4, 3, 3, 2, 2, 1);
        expect(true, 4, 1, 3, 2, 3, 2, 4);
        expect(true, 3, 1, 2);
        expect(true, 6, 1, 2, 2, 3, 2, 5, 4, 5, 5, 6);
        expect(false, 5, 1, 3, 2, 3, 3, 4, 3, 5);
        expect(true, 4, 1, 2, 1, 2, 3, 4, 3, 4, 1, 4);
        // The two smallest official CSES tests stored with this site
        expect(true, 2);
        expect(true, 5, 3, 4, 2, 4, 2, 5, 1, 3, 2, 4, 1, 3, 4, 5, 4, 5);
        Random r = new Random(46);
        for (int t = 0; t < 2_500; t++) {
            int n = 2 + r.nextInt(8), m = r.nextInt(2 * n + 1);
            int[] name = names(n, r), ends = new int[2 * m];
            for (int i = 0; i < m; i++) {
                int a = 1 + r.nextInt(n - 1), b = a + 1 + r.nextInt(Math.min(n - a, 1 + r.nextInt(n)));
                ends[2 * i] = name[a];
                ends[2 * i + 1] = name[b];
            }
            check(n, ends);
        }
        for (int t = 0; t < 600; t++) {
            int n = 2 + r.nextInt(t % 3 == 0 ? 55 : 10);
            int[] ends = hidden(n, n + r.nextInt(n + 1), 1 + r.nextInt(5), 1 + r.nextInt(6), r);
            check(n, ends);
            if (ends.length > 4) check(n, Arrays.copyOf(ends, ends.length - 2 * (1 + r.nextInt(2))));
        }
        // Large graphs, for the table with 3,000 nodes and for the fast programs with 200,000
        for (int n : new int[] {3_000, 200_000}) {
            compare(n, hidden(n, 5 * n / 2, 2, 5, r), true);
            compare(n, hidden(n, 5 * n / 2, 50, 200, r), true);
            compare(n, hidden(n, 3 * n / 2, n / 4, n, r), true);
            compare(n, steps(n, 1), true);                   // one path
            compare(n, steps(n, 1, 2), true);
            compare(n, steps(n, 2), true);                   // odd and even numbers
            compare(n, steps(n, 3), false);                  // three separate paths
            compare(n, new int[0], false);
            // Three nodes in the middle without an edge between them, and no edge around them
            int half = n / 2;
            int[] all = steps(n, 1, 2), kept = new int[all.length];
            int k = 0;
            for (int i = 0; i < all.length; i += 2) {
                if (all[i] >= half && all[i + 1] <= half + 2) continue;
                kept[k++] = all[i];
                kept[k++] = all[i + 1];
            }
            compare(n, Arrays.copyOf(kept, k), false);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
