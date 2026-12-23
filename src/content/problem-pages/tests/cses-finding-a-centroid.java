import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Finding a Centroid page (run by `npm run problems:verify`).
 * Any centroid is accepted: the printed node is taken out, and the parts that remain are measured. For
 * small trees all centroids are found with groups that are merged, which shares no code with the page.
 * Slow rungs: the two that measure again and again (methods "isCentroid" and "bigPart") get at most
 * 2,000 nodes. The recursion (method "measure") skips trees with more than 3,000 levels.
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

    static int find(int[] group, int v) {
        while (group[v] != v) v = group[v];
        return v;
    }

    /** Takes c out, merges the ends of all other edges, and returns the size of the largest group. */
    static int largestGroup(int n, int[] ends, int c) {
        int[] group = new int[n + 1], members = new int[n + 1];
        for (int v = 1; v <= n; v++) group[v] = v;
        for (int i = 0; i < ends.length; i += 2) {
            if (ends[i] != c && ends[i + 1] != c) group[find(group, ends[i])] = find(group, ends[i + 1]);
        }
        int largest = 0;
        for (int v = 1; v <= n; v++) if (v != c) largest = Math.max(largest, ++members[find(group, v)]);
        return largest;
    }

    /** All centroids, from the sizes of the subtrees below node 1. */
    static boolean[] centroids(int n, int[][] rooted) {
        int[] size = new int[n + 1], largest = new int[n + 1];
        for (int i = n - 1; i >= 0; i--) {
            int v = rooted[1][i], p = rooted[0][v];
            size[v]++;
            size[p] += size[v];
            largest[p] = Math.max(largest[p], size[v]);
            largest[v] = Math.max(largest[v], n - size[v]);
        }
        boolean[] good = new boolean[n + 1];
        for (int v = 1; v <= n; v++) good[v] = largest[v] <= n / 2;
        return good;
    }

    static void check(int n, int[] ends) throws Exception {
        int[][] rooted = root(n, ends);
        boolean[] good = centroids(n, rooted);
        int count = 0;
        for (boolean g : good) if (g) count++;
        if (count < 1 || count > 2 || n % 2 == 1 && count != 1) throw new IllegalStateException(count + " centroids");
        if (n <= 12) {
            for (int v = 1; v <= n; v++) {
                if (good[v] != (largestGroup(n, ends, v) <= n / 2)) throw new IllegalStateException("references differ");
            }
        }
        if (n > nodeLimit || depth(rooted) > levelLimit) return;
        String got = run(text(n, ends)).trim();
        if (!got.matches("[0-9]{1,6}") || Integer.parseInt(got) < 1 || Integer.parseInt(got) > n || !good[Integer.parseInt(got)]) {
            throw new AssertionError("n = " + n + (n <= 30 ? " " + Arrays.toString(ends) : "") + ": no centroid: " + got);
        }
        cases++;
    }

    /** wanted = one centroid that is known from elsewhere. The program may print another one. */
    static void expect(String wanted, int n, int... ends) throws Exception {
        if (!centroids(n, root(n, ends))[Integer.parseInt(wanted)]) throw new IllegalStateException("bad expected value " + wanted);
        check(n, ends);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("isCentroid") || m.getName().equals("bigPart")) nodeLimit = 2_000;
            if (m.getName().equals("measure")) levelLimit = 3_000;
        }
        refuse(0);
        refuse(3, 1, 2);
        refuse(3, 1, 2, 2, 1);
        refuse(4, 1, 2, 2, 3, 3, 1);
        refuse(2, 1, 3);
        refuse(2, 1, 1);

        // Examples, dry runs, edge cases
        expect("3", 5, 1, 2, 2, 3, 3, 4, 3, 5);
        expect("3", 8, 1, 6, 6, 3, 6, 8, 3, 4, 3, 5, 5, 2, 5, 7);
        expect("1", 1);
        expect("1", 2, 1, 2);
        expect("2", 2, 1, 2);
        expect("2", 3, 1, 2, 2, 3);
        expect("3", 6, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6);
        expect("4", 6, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6);
        expect("6", 6, 6, 1, 6, 2, 6, 3, 6, 4, 6, 5);
        expect("1", 8, 1, 2, 1, 3, 1, 4, 1, 5, 1, 6, 6, 7, 7, 8);
        expect("5", 10, 1, 2, 1, 3, 1, 4, 1, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10);
        // The official CSES tests stored with this site
        expect("10", 10, 4, 1, 6, 5, 7, 2, 6, 3, 1, 7, 2, 10, 10, 9, 3, 8, 8, 9);
        expect("6", 10, 8, 5, 7, 4, 2, 6, 3, 9, 6, 8, 4, 1, 3, 10, 5, 10, 1, 2);
        expect("5", 10, 6, 4, 1, 3, 10, 8, 9, 3, 2, 7, 5, 4, 2, 4, 8, 5, 9, 5);
        expect("4", 10, 3, 6, 9, 1, 4, 5, 2, 9, 7, 6, 8, 4, 3, 5, 10, 1, 4, 1);
        expect("3", 10, 3, 1, 9, 8, 6, 5, 2, 9, 4, 7, 3, 4, 3, 9, 5, 3, 6, 10);
        expect("1", 2, 1, 2);
        expect("1", 1);
        expect("3", 5, 1, 2, 2, 3, 3, 4, 4, 5);
        expect("4", 5, 1, 5, 5, 4, 4, 3, 3, 2);
        expect("2", 9, 1, 2, 2, 3, 1, 4, 4, 5, 5, 6, 2, 7, 2, 8, 2, 9);
        Random r = new Random(42);
        for (int t = 0; t < 400; t++) {
            int n = 1 + r.nextInt(12);
            check(n, random(n, 1 + r.nextInt(12), true, r));
        }
        for (int t = 0; t < 40; t++) {
            int n = 1 + r.nextInt(2_000);
            check(n, random(n, 1 + r.nextInt(50), t % 2 == 0, r));
        }
        check(3_000, random(3_000, 1, false, r));           // 2,999 levels
        // The largest inputs: flat random, a direct chain, a shuffled chain, narrow and deep, stars
        int n = 200_000;
        check(n, random(n, n, true, r));
        expect("100000", n, random(n, 1, false, r));
        check(n - 1, random(n - 1, 1, true, r));
        check(n, random(n, 3, true, r));
        expect("1", n, star(n, 1));
        expect("" + n, n, star(n, n));
        System.out.println("PASS " + cases + " cases");
    }
}
