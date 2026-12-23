import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Tree Matching page (run by `npm run problems:verify`).
 * Small trees are compared with a check of all sets of edges. For all trees the reference is a different
 * problem: in a tree, the largest matching has n minus (size of the largest set of nodes without an edge
 * between them) edges (a theorem of Koenig). That set is found with a table for the nodes.
 * Slow rungs: trying all edges (method "tryEdges") gets at most 25 nodes. The recursion (method
 * "solve") skips trees with more than 3,000 levels, because of the call stack.
 */
class Tests {
    static int cases = 0;
    static int nodeLimit = Integer.MAX_VALUE;
    static int levelLimit = Integer.MAX_VALUE;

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

    /** Checks that the edges form a tree on 1..n, and returns {parents, order from the root}. */
    static int[][] root(int n, int[] ends) {
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad n: " + n);
        if (ends.length != 2 * (n - 1)) throw new IllegalStateException("a tree has n - 1 edges");
        int[] start = new int[n + 2], place = new int[n + 2], other = new int[ends.length];
        for (int v : ends) {
            if (v < 1 || v > n) throw new IllegalStateException("bad node: " + v);
            start[v + 1]++;
        }
        for (int v = 1; v <= n + 1; v++) place[v] = start[v] += start[v - 1];
        for (int i = 0; i < ends.length; i++) other[place[ends[i]]++] = ends[i ^ 1];
        int[] parent = new int[n + 1], order = new int[n];
        order[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            for (int k = start[order[i]]; k < start[order[i] + 1]; k++) {
                int u = other[k];
                if (u == parent[order[i]]) continue;
                if (u == 1 || parent[u] != 0) throw new IllegalStateException("the edges contain a circle");
                parent[u] = order[i];
                order[size++] = u;
            }
        }
        if (size != n) throw new IllegalStateException("not connected");
        return new int[][] {parent, order};
    }

    static int depth(int[][] rooted) {
        int[] level = new int[rooted[0].length];
        int deepest = 0;
        for (int v : rooted[1]) {
            level[v] = v == 1 ? 0 : level[rooted[0][v]] + 1;
            deepest = Math.max(deepest, level[v]);
        }
        return deepest;
    }

    static String text(int n, int[] ends) {
        StringBuilder text = new StringBuilder().append(n).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        return text.toString();
    }

    static void refuse(int n, int... ends) throws Exception {
        try {
            check(n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    /** Each new node hangs on one of the last `reach` nodes. With mix: random names, order and direction. */
    static int[] random(int n, int reach, boolean mix, Random r) {
        int[] name = new int[n], ends = new int[2 * (n - 1)];
        for (int i = 0; i < n; i++) name[i] = i + 1;
        for (int i = n - 1; mix && i > 0; i--) {
            int j = r.nextInt(i + 1), t = name[i];
            name[i] = name[j];
            name[j] = t;
        }
        for (int i = 1; i < n; i++) {
            int a = name[i], b = name[i - 1 - r.nextInt(Math.min(i, reach))];
            boolean swap = mix && r.nextBoolean();
            ends[2 * i - 2] = swap ? a : b;
            ends[2 * i - 1] = swap ? b : a;
        }
        for (int i = n - 2; mix && i > 0; i--) {
            int j = r.nextInt(i + 1);
            for (int k = 0; k < 2; k++) {
                int t = ends[2 * i + k];
                ends[2 * i + k] = ends[2 * j + k];
                ends[2 * j + k] = t;
            }
        }
        return ends;
    }

    static int[] star(int n, int centre) {
        int[] ends = new int[2 * (n - 1)];
        for (int v = 1, i = 0; v <= n; v++) {
            if (v == centre) continue;
            ends[i++] = centre;
            ends[i++] = v;
        }
        return ends;
    }

    /** Goes through all sets of edges. */
    static int byAllSets(int n, int[] ends) {
        int best = 0;
        for (int set = 0; set < 1 << (n - 1); set++) {
            int seen = 0;
            boolean good = true;
            for (int i = 0; i < n - 1 && good; i++) {
                if ((set >> i & 1) == 0) continue;
                int pair = 1 << ends[2 * i] | 1 << ends[2 * i + 1];
                good = (seen & pair) == 0;
                seen |= pair;
            }
            if (good) best = Math.max(best, Integer.bitCount(set));
        }
        return best;
    }

    static int byIndependentSet(int n, int[][] rooted) {
        int[] in = new int[n + 1], out = new int[n + 1];
        for (int i = n - 1; i >= 0; i--) {
            int v = rooted[1][i], p = rooted[0][v];
            in[v]++;
            in[p] += out[v];
            out[p] += Math.max(in[v], out[v]);
        }
        return n - Math.max(in[1], out[1]);
    }

    static void check(int n, int[] ends) throws Exception {
        int[][] rooted = root(n, ends);
        int want = byIndependentSet(n, rooted);
        if (n <= 11 && want != byAllSets(n, ends)) throw new IllegalStateException("references differ");
        if (n > nodeLimit || depth(rooted) > levelLimit) return;
        String got = run(text(n, ends)).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("n = " + n + (n <= 30 ? " " + Arrays.toString(ends) : "") + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(int pairs, int n, int... ends) throws Exception {
        if (byIndependentSet(n, root(n, ends)) != pairs) throw new IllegalStateException("bad expected value " + pairs);
        check(n, ends);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("tryEdges")) nodeLimit = 25;
            if (m.getName().equals("solve")) levelLimit = 3_000;
        }
        refuse(0);
        refuse(3, 1, 2);
        refuse(3, 1, 2, 2, 1);
        refuse(4, 1, 2, 2, 3, 3, 1);
        refuse(2, 1, 3);
        refuse(2, 1, 1);

        // Examples, dry runs, edge cases
        expect(2, 5, 1, 2, 1, 3, 3, 4, 3, 5);
        expect(3, 7, 1, 2, 1, 3, 2, 4, 2, 5, 3, 6, 6, 7);
        expect(0, 1);
        expect(1, 2, 1, 2);
        expect(1, 3, 1, 2, 2, 3);
        expect(2, 4, 1, 2, 2, 3, 3, 4);
        expect(2, 4, 2, 3, 1, 2, 3, 4);
        expect(2, 5, 1, 2, 2, 3, 3, 4, 4, 5);
        expect(1, 5, 1, 2, 1, 3, 1, 4, 1, 5);
        // The official CSES tests stored with this site
        expect(5, 10, 5, 8, 4, 6, 9, 1, 10, 4, 1, 3, 2, 3, 7, 9, 6, 2, 5, 10);
        expect(4, 10, 6, 3, 2, 8, 10, 8, 4, 10, 7, 3, 8, 7, 1, 5, 5, 9, 10, 9);
        expect(4, 10, 8, 9, 10, 9, 1, 4, 7, 1, 8, 3, 10, 5, 4, 2, 3, 7, 6, 4);
        expect(5, 10, 7, 5, 5, 3, 7, 4, 1, 9, 9, 2, 10, 1, 8, 1, 8, 6, 4, 8);
        expect(3, 10, 10, 9, 3, 6, 5, 10, 10, 3, 1, 3, 3, 2, 4, 2, 7, 10, 8, 3);
        expect(0, 1);
        expect(1, 2, 1, 2);
        Random r = new Random(41);
        for (int t = 0; t < 400; t++) {
            int n = 1 + r.nextInt(11);
            check(n, random(n, 1 + r.nextInt(11), true, r));
        }
        for (int t = 0; t < 40; t++) {
            int n = 1 + r.nextInt(2_000);
            check(n, random(n, 1 + r.nextInt(50), t % 2 == 0, r));
        }
        check(3_000, random(3_000, 1, false, r));           // 2,999 levels
        // The largest inputs: flat random, a direct chain, a shuffled chain, narrow and deep, stars
        int n = 200_000;
        check(n, random(n, n, true, r));
        expect(100_000, n, random(n, 1, false, r));
        expect(99_999, n - 1, random(n - 1, 1, true, r));
        check(n, random(n, 3, true, r));
        expect(1, n, star(n, 1));
        expect(1, n, star(n, n));
        System.out.println("PASS " + cases + " cases");
    }
}
