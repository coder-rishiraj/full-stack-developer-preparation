import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Course Schedule II page (run by `npm run problems:verify`).
 * There is one right answer. For small n it comes from an independent search over all permutations.
 * Larger inputs have a known answer by construction, or are compared with a second, slow method
 * that decides the last course again and again by looking at all rules.
 * Slow rungs: the search over all orders (method "place") gets n up to 8. The rung that collects
 * prerequisites (method "unfinishedBefore") is quadratic on a chain and gets n up to 1,000.
 * The statement says m >= 1, but the first official test has m = 0, so m = 0 is allowed here.
 */
class Tests {
    static int cases = 0;
    static int limit = Integer.MAX_VALUE;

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
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static String cut(String s) {
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    static String text(int n, int[][] edges) {
        StringBuilder sb = new StringBuilder().append(n).append(' ').append(edges.length).append('\n');
        for (int[] e : edges) sb.append(e[0]).append(' ').append(e[1]).append('\n');
        return sb.toString();
    }

    /** Takes away nodes without incoming edges, round by round. A cycle can never be taken away. */
    static boolean hasCycle(int n, int[][] edges) {
        int[] in = new int[n + 1], first = new int[n + 1], next = new int[edges.length + 1], stack = new int[n + 1];
        for (int i = 0; i < edges.length; i++) {
            in[edges[i][1]]++;
            next[i + 1] = first[edges[i][0]];
            first[edges[i][0]] = i + 1;
        }
        int size = 0, gone = 0;
        for (int v = 1; v <= n; v++) if (in[v] == 0) stack[size++] = v;
        while (size > 0) {
            int u = stack[--size];
            gone++;
            for (int i = first[u]; i != 0; i = next[i]) if (--in[edges[i - 1][1]] == 0) stack[size++] = edges[i - 1][1];
        }
        return gone < n;
    }

    /** m random edges on n nodes along a random hidden order, so there is no cycle. */
    static int[][] randomDag(int n, int m, Random random) {
        int[] name = new int[n];
        for (int i = 0; i < n; i++) name[i] = i + 1;
        for (int i = n - 1; i > 0; i--) {
            int j = random.nextInt(i + 1), t = name[i];
            name[i] = name[j];
            name[j] = t;
        }
        int[][] edges = new int[m][];
        for (int i = 0; i < m; i++) {
            int a = random.nextInt(n), b = random.nextInt(n - 1);
            if (b >= a) b++;
            edges[i] = new int[] {name[Math.min(a, b)], name[Math.max(a, b)]};
        }
        return edges;
    }

    static void validate(int n, int[][] edges) {
        if (n < 1 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (edges.length < 0 || edges.length > 200_000) throw new IllegalStateException("bad m: " + edges.length);
        for (int[] e : edges) {
            if (e[0] < 1 || e[0] > n || e[1] < 1 || e[1] > n) throw new IllegalStateException("no such node");
            if (e[0] == e[1]) throw new IllegalStateException("edge from a node to itself");
        }
        if (hasCycle(n, edges)) throw new IllegalStateException("the graph has a cycle");
    }

    static int[] best;

    /** All permutations of the courses, as positions; keeps the smallest list that obeys the rules. */
    static int[] brute(int n, int[][] edges) {
        best = null;
        permute(new int[n + 1], new boolean[n + 1], 1, n, edges);
        int[] order = new int[n];
        for (int c = 1; c <= n; c++) order[best[c] - 1] = c;
        return order;
    }

    static void permute(int[] position, boolean[] taken, int course, int n, int[][] edges) {
        if (best != null) return;                        // positions are tried in ascending order
        if (course > n) {
            for (int[] e : edges) if (position[e[0]] > position[e[1]]) return;
            best = position.clone();
            return;
        }
        for (int p = 1; p <= n; p++) {
            if (taken[p]) continue;
            taken[p] = true;
            position[course] = p;
            permute(position, taken, course + 1, n, edges);
            taken[p] = false;
        }
    }

    /** From the back: the largest course that no unplaced course needs. O(n * (n + m)). */
    static int[] slow(int n, int[][] edges) {
        int[] order = new int[n];
        boolean[] placed = new boolean[n + 1];
        for (int p = n - 1; p >= 0; p--) {
            boolean[] needed = new boolean[n + 1];
            for (int[] e : edges) if (!placed[e[1]]) needed[e[0]] = true;
            int c = n;
            while (placed[c] || needed[c]) c--;
            placed[c] = true;
            order[p] = c;
        }
        return order;
    }

    static void check(int n, int[][] edges, int... want) throws Exception {
        validate(n, edges);
        if (n <= 6 && !Arrays.equals(brute(n, edges), want)) throw new IllegalStateException("the test is wrong: " + text(n, edges));
        if (n > limit) return;
        String input = text(n, edges);
        StringBuilder expected = new StringBuilder();
        for (int c : want) expected.append(c).append(' ');
        String got = String.join(" ", run(input).trim().split("\\s+"));
        if (!got.equals(expected.toString().trim())) {
            throw new AssertionError(cut(input) + "expected " + cut(expected.toString()) + "but got " + cut(got));
        }
        cases++;
    }

    static void refuse(int n, int[]... edges) throws Exception {
        try {
            check(n, edges, 1);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] e(int a, int b) {
        return new int[] {a, b};
    }

    static int[] upTo(int n) {
        int[] all = new int[n];
        for (int i = 0; i < n; i++) all[i] = i + 1;
        return all;
    }

    public static void main(String[] args) throws Exception {
        if (has("place")) limit = 8;
        if (has("unfinishedBefore")) limit = 1000;
        refuse(0);
        refuse(3, e(1, 4));
        refuse(3, e(2, 2));
        refuse(3, e(1, 2), e(2, 3), e(3, 1));
        refuse(3, e(3, 1));                              // the right order is 3 1 2, not 1

        // Examples, dry runs and edge cases on the page
        check(4, new int[][] {{2, 1}, {2, 3}}, 2, 1, 3, 4);
        check(6, new int[][] {{5, 1}, {4, 2}, {3, 2}, {6, 3}}, 5, 1, 6, 3, 4, 2);
        check(3, new int[][] {{3, 1}}, 3, 1, 2);
        check(4, new int[][] {{3, 1}, {4, 1}, {2, 4}}, 2, 3, 4, 1);
        check(1, new int[0][], 1);
        check(5, new int[0][], 1, 2, 3, 4, 5);
        check(4, new int[][] {{4, 3}, {3, 2}, {2, 1}}, 4, 3, 2, 1);
        check(3, new int[][] {{3, 1}, {3, 1}}, 3, 1, 2);
        check(4, new int[][] {{1, 2}, {3, 4}}, 1, 2, 3, 4);

        Random random = new Random(31);
        for (int t = 0; t < 400; t++) {
            int n = 2 + random.nextInt(5);
            int[][] edges = randomDag(n, random.nextInt(2 * n), random);
            check(n, edges, brute(n, edges));
        }
        for (int t = 0; t < 150; t++) {
            int n = 7 + random.nextInt(limit == 8 ? 2 : 60);
            int[][] edges = randomDag(n, n / 2 + random.nextInt(2 * n), random);
            check(n, edges, slow(n, edges));
        }
        int[][] some = randomDag(1000, 1500, random);
        check(1000, some, slow(1000, some));

        // Chains: n -> ... -> 1, and 1 -> ... -> n
        for (int n : new int[] {1000, 100_000}) {
            int[][] down = new int[n - 1][], up = new int[n - 1][];
            int[] backwards = new int[n];
            for (int i = 1; i < n; i++) {
                down[i - 1] = e(i + 1, i);
                up[i - 1] = e(i, i + 1);
            }
            for (int i = 0; i < n; i++) backwards[i] = n - i;
            check(n, down, backwards);
            check(n, up, upTo(n));
            check(n, new int[0][], upTo(n));
        }
        // Largest input: course n before all others, given twice (199,998 rules)
        int n = 100_000;
        int[][] star = new int[2 * (n - 1)][];
        int[] first = new int[n];
        first[0] = n;
        for (int i = 1; i < n; i++) {
            star[i - 1] = star[n - 2 + i] = e(n, i);
            first[i] = i;
        }
        check(n, star, first);
        System.out.println("PASS " + cases + " cases");
    }
}
