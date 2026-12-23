import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Distinct Colors page (run by `npm run problems:verify`).
 * Small trees are compared with a brute force over an "is above" matrix, which shares no code with the page.
 * Large trees come from a generator that knows every parent. Their reference takes one color after the other:
 * each node of the color climbs up and leaves a stamp, until it meets a stamp of the same color. A node then has
 * as many colors as stamps. This reference is itself checked against the brute force. If all colors differ, the
 * answer is the size of the subtree, which gives a second reference for very deep trees.
 * Slow rungs: a walk for every node (method "colorsBelow") gets trees of up to 2,000 nodes. Pouring every set
 * into the parent's (method "pourIntoParent") skips inputs whose answers add up to more than 3 * 10^7.
 */
class Tests {
    static int cases = 0;
    static int maxNodes = 200_000;
    static long maxTotal = Long.MAX_VALUE;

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
        int n = number(st, 1, 200_000);
        for (int v = 1; v <= n; v++) number(st, 1, 1_000_000_000);
        int[] group = new int[n + 1];
        for (int v = 1; v <= n; v++) group[v] = v;
        for (int i = 1; i < n; i++) {
            int a = find(group, number(st, 1, n)), b = find(group, number(st, 1, n));
            if (a == b) throw new IllegalStateException("the edges close a cycle");
            group[a] = b;
        }
        if (st.hasMoreTokens()) throw new IllegalStateException("the input is too long");
    }

    /** Brute force: w is in the subtree of v if the distances from node 1 add up over v (Floyd-Warshall). */
    static String brute(String input) {
        guard(input);
        StringTokenizer st = new StringTokenizer(input);
        int n = Integer.parseInt(st.nextToken());
        int[] color = new int[n];
        for (int v = 0; v < n; v++) color[v] = Integer.parseInt(st.nextToken());
        int[][] d = new int[n][n];
        for (int v = 0; v < n; v++) {
            Arrays.fill(d[v], 1_000_000);
            d[v][v] = 0;
        }
        for (int i = 1; i < n; i++) {
            int a = Integer.parseInt(st.nextToken()) - 1, b = Integer.parseInt(st.nextToken()) - 1;
            d[a][b] = d[b][a] = 1;
        }
        for (int k = 0; k < n; k++) {
            for (int a = 0; a < n; a++) {
                for (int b = 0; b < n; b++) d[a][b] = Math.min(d[a][b], d[a][k] + d[k][b]);
            }
        }
        StringBuilder s = new StringBuilder();
        for (int v = 0; v < n; v++) {
            int distinct = 0;
            for (int w = 0; w < n; w++) {
                if (d[0][w] != d[0][v] + d[v][w]) continue;
                boolean isNew = true;
                for (int u = 0; u < w; u++) {
                    if (color[u] == color[w] && d[0][u] == d[0][v] + d[v][u]) isNew = false;
                }
                if (isNew) distinct++;
            }
            s.append(distinct).append(' ');
        }
        return s.toString();
    }

    static int[] tree(int n, String shape, Random random) {
        int[] parent = new int[n + 1];
        for (int v = 2; v <= n; v++) {
            switch (shape) {
                case "path": parent[v] = v - 1; break;
                case "star": parent[v] = 1; break;
                case "binary": parent[v] = v / 2; break;
                case "caterpillar": parent[v] = v % 2 == 0 ? Math.max(1, v - 2) : v - 1; break;
                case "broom": parent[v] = v <= n / 2 ? v - 1 : Math.max(1, n / 2); break;
                case "deep": parent[v] = Math.max(1, v - 1 - random.nextInt(3)); break;
                default: parent[v] = 1 + random.nextInt(v - 1);
            }
        }
        return parent;
    }

    /** colors = 0: all colors differ. Otherwise colors are drawn from so many values, spread up to 10^9. */
    static void generated(int n, String shape, int colors, boolean shuffled, Random random) throws Exception {
        int[] parent = tree(n, shape, random), name = new int[n + 1], color = new int[n + 1];
        for (int v = 1; v <= n; v++) name[v] = v;
        for (int v = n; shuffled && v > 2; v--) {            // the root keeps the number 1
            int w = 2 + random.nextInt(v - 1), t = name[v];
            name[v] = name[w];
            name[w] = t;
        }
        int step = 1_000_000_000 / Math.max(colors, n);
        for (int v = 1; v <= n; v++) color[v] = step * (colors == 0 ? v : 1 + random.nextInt(colors));
        int[] shown = new int[n + 1];
        for (int v = 1; v <= n; v++) shown[name[v]] = color[v];
        StringBuilder s = new StringBuilder().append(n).append('\n');
        for (int v = 1; v <= n; v++) s.append(shown[v]).append(v < n ? ' ' : '\n');
        for (int v = 2; v <= n; v++) {
            int x = name[v], y = name[parent[v]];
            boolean swap = random.nextBoolean();
            s.append(swap ? y : x).append(' ').append(swap ? x : y).append('\n');
        }
        String input = s.toString();
        guard(input);

        long[] count = new long[n + 1];
        if (colors == 0) {
            for (int v = n; v >= 1; v--) count[parent[v]] += ++count[v];        // subtree sizes
        } else {
            stamps(parent, color, step, colors, count);
        }
        long total = 0;
        long[] byName = new long[n + 1];
        for (int v = 1; v <= n; v++) {
            byName[name[v]] = count[v];
            total += count[v];
        }
        StringBuilder expected = new StringBuilder();
        for (int v = 1; v <= n; v++) expected.append(byName[v]).append(' ');
        if (n <= 40 && !same(brute(input), expected.toString())) {
            throw new IllegalStateException("the reference is wrong: " + input);
        }
        if (total <= maxTotal) check(input, expected.toString());
    }

    static void stamps(int[] parent, int[] color, int step, int colors, long[] count) {
        int n = parent.length - 1;
        int[] newest = new int[colors + 1], before = new int[n + 1], stamp = new int[n + 1];
        for (int v = 1; v <= n; v++) {
            before[v] = newest[color[v] / step];
            newest[color[v] / step] = v;
        }
        for (int c = 1; c <= colors; c++) {
            for (int start = newest[c]; start != 0; start = before[start]) {
                for (int v = start; v != 0 && stamp[v] != c; v = parent[v]) {
                    stamp[v] = c;
                    count[v]++;
                }
            }
        }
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
        if (Integer.parseInt(new StringTokenizer(input).nextToken()) > maxNodes) return;
        String got = run(input);
        if (!same(got, expected)) {
            throw new AssertionError("input " + brief(input) + ": expected " + brief(expected) + " but got " + brief(got));
        }
        cases++;
    }

    static void known(String input, String expected) throws Exception {
        if (!same(brute(input), expected)) throw new IllegalStateException("bad expected value for " + brief(input));
        check(input, expected);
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
                case "colorsBelow": maxNodes = 2_000; break;
                case "pourIntoParent": maxTotal = 30_000_000L; break;
                default: break;
            }
        }
        refuse("0\n");
        refuse("2\n5 0\n1 2\n");                            // a color below 1
        refuse("2\n5 1000000001\n1 2\n");
        refuse("2\n5 5\n1 3\n");                            // no such node
        refuse("3\n5 5 5\n1 2\n2 1\n");                     // node 3 is not connected
        refuse("4\n5 5 5 5\n1 2\n2 3\n3 1\n");              // a cycle

        // Examples, dry runs and edge cases
        known("5\n2 3 2 2 1\n1 2\n1 3\n3 4\n3 5\n", "3 1 2 1 1");
        known("8\n5 7 5 9 7 4 9 6\n1 3\n1 2\n2 5\n2 4\n4 6\n4 7\n3 8\n", "5 3 2 2 1 1 1 1");
        known("1\n1000000000\n", "1");
        known("4\n7 7 7 7\n1 2\n1 3\n1 4\n", "1 1 1 1");
        known("4\n1 2 3 4\n1 2\n1 3\n1 4\n", "4 1 1 1");
        known("5\n1 2 1 2 3\n1 2\n2 3\n3 4\n4 5\n", "3 3 3 2 1");
        known("3\n1 2 3\n1 3\n3 2\n", "3 1 2");             // a parent with a larger number than its child

        Random random = new Random(1139);
        String[] shapes = {"path", "star", "binary", "caterpillar", "broom", "deep", "random"};
        for (int n = 1; n <= 12; n++) {
            for (String shape : shapes) {
                generated(n, shape, 0, true, random);
                generated(n, shape, 3, true, random);
            }
        }
        for (int t = 0; t < 300; t++) {
            generated(1 + random.nextInt(40), shapes[t % 7], 1 + random.nextInt(20), true, random);
        }
        for (String shape : shapes) {
            generated(1_500, shape, 0, true, random);
            generated(1_500, shape, 30, true, random);
            generated(200_000, shape, 0, true, random);
            generated(200_000, shape, 1, true, random);
            generated(200_000, shape, 100, false, random);
        }
        generated(200_000, "random", 100_000, true, random);
        generated(131_071, "binary", 50_000, true, random);
        System.out.println("PASS " + cases + " cases");
    }
}
