import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Path Queries II page (run by `npm run problems:verify`).
 * Small trees are compared with a search over an adjacency matrix, which shares no code with the page.
 * Large trees come from a generator that knows every parent. Their answers come from walking up these
 * parents, or, for a line and a caterpillar, from blocks of 500 values along the spine. Both references
 * are themselves checked against the matrix search.
 * Slow rungs: walking up (method "walkMax") and scanning (method "scan") skip an input if its depth times
 * its number of queries is above 3 * 10^8. The jump table (method "rebuildBest") skips an input if n times
 * the number of changes is above 4 * 10^6.
 */
class Tests {
    static int cases = 0;
    static long maxWalk = Long.MAX_VALUE, maxRebuild = Long.MAX_VALUE;

    /** One test: node names 1..n, parent[v] < v before renaming. */
    static final class Case {
        int[] value, parent, type, a, b;
        String input;
    }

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

    static int number(StringTokenizer st, int low, int high) {
        if (!st.hasMoreTokens()) throw new IllegalStateException("the input is too short");
        int x = Integer.parseInt(st.nextToken());
        if (x < low || x > high) throw new IllegalStateException("out of range: " + x);
        return x;
    }

    static int find(int[] group, int v) {
        while (group[v] != v) v = group[v] = group[group[v]];
        return v;
    }

    /** The guard: a legal input has all limits right and its edges form a tree. */
    static void guard(String input) {
        StringTokenizer st = new StringTokenizer(input);
        int n = number(st, 1, 200_000), q = number(st, 1, 200_000);
        for (int v = 1; v <= n; v++) number(st, 1, 1_000_000_000);
        int[] group = new int[n + 1];
        for (int v = 1; v <= n; v++) group[v] = v;
        for (int i = 1; i < n; i++) {
            int a = find(group, number(st, 1, n)), b = find(group, number(st, 1, n));
            if (a == b) throw new IllegalStateException("the edges close a cycle");
            group[a] = b;
        }
        while (q-- > 0) {
            int type = number(st, 1, 2);
            number(st, 1, n);
            number(st, 1, type == 1 ? 1_000_000_000 : n);
        }
        if (st.hasMoreTokens()) throw new IllegalStateException("the input is too long");
    }

    /** Brute force: a depth-first search over an adjacency matrix for each question. */
    static String matrix(String input) {
        guard(input);
        StringTokenizer st = new StringTokenizer(input);
        int n = Integer.parseInt(st.nextToken()), q = Integer.parseInt(st.nextToken());
        int[] value = new int[n];
        for (int v = 0; v < n; v++) value[v] = Integer.parseInt(st.nextToken());
        boolean[][] edge = new boolean[n][n];
        for (int i = 1; i < n; i++) {
            int a = Integer.parseInt(st.nextToken()) - 1, b = Integer.parseInt(st.nextToken()) - 1;
            edge[a][b] = edge[b][a] = true;
        }
        StringBuilder s = new StringBuilder();
        while (q-- > 0) {
            boolean change = st.nextToken().equals("1");
            int a = Integer.parseInt(st.nextToken()) - 1, b = Integer.parseInt(st.nextToken());
            if (change) value[a] = b;
            else s.append(search(edge, value, a, -1, b - 1)).append(' ');
        }
        return s.toString();
    }

    /** The largest value on the way from node to goal, or -1 if goal is not on this side. */
    static int search(boolean[][] edge, int[] value, int node, int from, int goal) {
        if (node == goal) return value[node];
        for (int w = 0; w < edge.length; w++) {
            if (!edge[node][w] || w == from) continue;
            int rest = search(edge, value, w, node, goal);
            if (rest >= 0) return Math.max(rest, value[node]);
        }
        return -1;
    }

    static int[] tree(int n, String shape, Random random) {
        int[] parent = new int[n + 1];
        if (shape.equals("bushy")) {                         // chains of length sqrt, split in two again and again
            int free = 2, open = 0;
            int[] at = new int[100], room = new int[100];
            at[open] = 1;
            room[open++] = n - 1;
            while (open > 0) {
                int node = at[--open], left = room[open], length = (int) Math.sqrt(left);
                for (int i = 0; i < length; i++) {
                    parent[free] = node;
                    node = free++;
                }
                left -= length;
                for (int half : new int[]{left / 2, left - left / 2}) {
                    if (half == 0) continue;
                    at[open] = node;
                    room[open++] = half;
                }
            }
            return parent;
        }
        for (int v = 2; v <= n; v++) {
            switch (shape) {
                case "path": parent[v] = v - 1; break;
                case "star": parent[v] = 1; break;
                case "binary": parent[v] = v / 2; break;
                case "caterpillar": parent[v] = v % 2 == 0 ? Math.max(1, v - 2) : v - 1; break;
                case "deep": parent[v] = Math.max(1, v - 1 - random.nextInt(3)); break;
                default: parent[v] = 1 + random.nextInt(v - 1);
            }
        }
        return parent;
    }

    static Case make(int n, int q, String shape, int maxValue, boolean shuffled, Random random) {
        Case c = new Case();
        c.parent = tree(n, shape, random);
        c.value = new int[n + 1];
        c.type = new int[q];
        c.a = new int[q];
        c.b = new int[q];
        int[] name = new int[n + 1];
        for (int v = 1; v <= n; v++) name[v] = v;
        for (int v = n; shuffled && v > 1; v--) {
            int w = 1 + random.nextInt(v), t = name[v];
            name[v] = name[w];
            name[w] = t;
        }
        int[] byName = new int[n + 1];
        for (int v = 1; v <= n; v++) byName[name[v]] = c.value[v] = 1 + random.nextInt(maxValue);
        StringBuilder s = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (int v = 1; v <= n; v++) s.append(byName[v]).append(v < n ? ' ' : '\n');
        for (int v = 2; v <= n; v++) {
            int x = name[v], y = name[c.parent[v]];
            boolean swap = random.nextBoolean();
            s.append(swap ? y : x).append(' ').append(swap ? x : y).append('\n');
        }
        for (int i = 0; i < q; i++) {
            c.type[i] = 1 + random.nextInt(2);
            c.a[i] = 1 + random.nextInt(n);
            c.b[i] = 1 + random.nextInt(c.type[i] == 1 ? maxValue : n);
            s.append(c.type[i]).append(' ').append(name[c.a[i]]).append(' ');
            s.append(c.type[i] == 1 ? c.b[i] : name[c.b[i]]).append('\n');
        }
        c.input = s.toString();
        return c;
    }

    /** Walks up the generator's parents. A parent has a smaller number, so the larger number moves. */
    static String walk(Case c) {
        int[] value = c.value.clone();
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < c.type.length; i++) {
            int a = c.a[i], b = c.b[i];
            if (c.type[i] == 1) {
                value[a] = b;
                continue;
            }
            int best = Math.max(value[a], value[b]);
            while (a != b) {
                if (a > b) a = c.parent[a];
                else b = c.parent[b];
                best = Math.max(best, Math.max(value[a], value[b]));
            }
            s.append(best).append(' ');
        }
        return s.toString();
    }

    /** For a line (step 1) or a caterpillar (step 2: the spine is 1, 2, 4, 6, ... and v odd hangs at v - 1). */
    static String blocks(Case c, int step) {
        int n = c.parent.length - 1, size = 500;
        int[] value = c.value.clone(), spine = new int[n + 1], block = new int[n / size + 1];
        for (int v = 1; v <= n; v++) {
            if (step == 1) spine[v] = value[v];
            else if (v == 1 || v % 2 == 0) spine[v / 2] = value[v];
        }
        for (int i = 0; i <= n; i++) block[i / size] = Math.max(block[i / size], spine[i]);
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < c.type.length; i++) {
            int a = c.a[i], b = c.b[i];
            if (c.type[i] == 1) {
                value[a] = b;
                if (step == 2 && a > 1 && a % 2 == 1) continue;
                int p = a / step, from = p / size * size;
                spine[p] = b;
                block[p / size] = 0;
                for (int j = from; j < from + size && j <= n; j++) block[p / size] = Math.max(block[p / size], spine[j]);
                continue;
            }
            int best = Math.max(value[a], value[b]);
            if (a != b) {
                int from = Math.min(a / step, b / step), end = Math.max(a / step, b / step);
                while (from <= end) {
                    if (from % size == 0 && from + size - 1 <= end) {
                        best = Math.max(best, block[from / size]);
                        from += size;
                    } else {
                        best = Math.max(best, spine[from++]);
                    }
                }
            }
            s.append(best).append(' ');
        }
        return s.toString();
    }

    static boolean same(String a, String b) {
        StringTokenizer x = new StringTokenizer(a), y = new StringTokenizer(b);
        if (x.countTokens() != y.countTokens()) return false;
        while (x.hasMoreTokens()) if (!x.nextToken().equals(y.nextToken())) return false;
        return true;
    }

    static String brief(String s) {
        return s.length() <= 300 ? s : s.substring(0, 300) + "...";
    }

    static void check(String input, String expected) throws Exception {
        String got = run(input);
        if (!same(got, expected)) {
            throw new AssertionError("input " + brief(input) + ": expected " + brief(expected) + " but got " + brief(got));
        }
        cases++;
    }

    static void known(String input, String expected) throws Exception {
        if (!same(matrix(input), expected)) throw new IllegalStateException("bad expected value for " + brief(input));
        check(input, expected);
    }

    static void generated(int n, int q, String shape, int maxValue, boolean shuffled, Random random) throws Exception {
        Case c = make(n, q, shape, maxValue, shuffled, random);
        guard(c.input);
        long changes = 0, deepest = 0;
        int[] depth = new int[n + 1];
        for (int v = 2; v <= n; v++) deepest = Math.max(deepest, depth[v] = depth[c.parent[v]] + 1);
        for (int t : c.type) if (t == 1) changes++;
        if (deepest * q > maxWalk || changes * n > maxRebuild) return;
        String expected = shape.equals("path") ? blocks(c, 1) : shape.equals("caterpillar") ? blocks(c, 2) : walk(c);
        if (n <= 60 && !(same(matrix(c.input), expected) && same(walk(c), expected))) {
            throw new IllegalStateException("the reference is wrong: " + c.input);
        }
        check(c.input, expected);
    }

    static void refuse(String input) {
        try {
            guard(input);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + input);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            switch (m.getName()) {
                case "walkMax": case "scan": maxWalk = 300_000_000L; break;
                case "rebuildBest": maxRebuild = 4_000_000L; break;
                default: break;
            }
        }
        refuse("0 1\n");
        refuse("1 0\n5\n");
        refuse("2 1\n5 5\n1 2\n3 1 1\n");                   // no such type
        refuse("2 1\n5 0\n1 2\n2 1 1\n");                   // a value below 1
        refuse("2 1\n5 5\n1 2\n2 1 3\n");                   // no such node
        refuse("3 1\n5 5 5\n1 2\n2 1\n2 1 1\n");            // node 3 is not connected
        refuse("4 1\n5 5 5 5\n1 2\n2 3\n3 1\n2 1 1\n");     // a cycle
        refuse("2 1\n5 5\n1 2\n1 1 1000000001\n");

        // Examples, dry runs and edge cases
        String ten = "1 2\n1 3\n2 4\n2 5\n4 6\n4 7\n3 8\n6 9\n5 10\n";
        known("5 3\n2 4 1 3 3\n1 2\n1 3\n2 4\n2 5\n2 3 5\n1 2 2\n2 3 5\n", "4 3");
        known("10 4\n3 5 2 4 6 1 2 9 7 4\n" + ten + "2 10 7\n1 5 1\n2 10 7\n2 9 8\n", "6 5 9");
        known("10 1\n10 5 2 4 6 1 2 9 7 4\n" + ten + "2 9 10\n", "7");
        known("1 3\n5\n2 1 1\n1 1 9\n2 1 1\n", "5 9");
        known("1 1\n5\n1 1 9\n", "");                       // no question at all
        known("2 3\n1 1000000000\n2 1\n2 1 2\n1 2 1\n2 1 2\n", "1000000000 1");
        known("4 2\n9 1 2 3\n1 2\n1 3\n1 4\n2 2 3\n2 3 3\n", "9 2");
        known("5 3\n5 4 3 2 1\n1 2\n2 3\n3 4\n4 5\n2 5 2\n1 2 1\n2 2 5\n", "4 3");
        known("3 2\n1 2 3\n1 3\n3 2\n2 2 1\n2 1 1\n", "3 1"); // a parent with a larger number

        Random random = new Random(2134);
        String[] shapes = {"path", "star", "binary", "caterpillar", "deep", "bushy", "random"};
        for (int n = 1; n <= 12; n++) {
            for (String shape : shapes) generated(n, 40, shape, n % 2 == 0 ? 10 : 1_000_000_000, true, random);
        }
        for (int t = 0; t < 200; t++) generated(1 + random.nextInt(60), 60, shapes[t % 7], 50, true, random);
        for (String shape : shapes) {
            generated(1_000, 1_000, shape, 1_000_000_000, true, random);
            generated(200_000, 1_000, shape, 1_000_000_000, true, random);
            if (!shape.equals("deep")) generated(200_000, 200_000, shape, 1_000_000_000, !shape.equals("path"), random);
        }
        generated(131_071, 50_000, "binary", 1_000_000_000, true, random);
        System.out.println("PASS " + cases + " cases");
    }
}
