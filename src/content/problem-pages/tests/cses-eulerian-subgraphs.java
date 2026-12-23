import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Eulerian Subgraphs page (run by `npm run problems:verify`).
 * Reference for small graphs: edge by edge, a table counts the choices for each set of odd nodes. For large graphs
 * the parts are counted by spreading the smallest number of each part, and the power is computed with BigInteger.
 * Slow rungs: the one that tests every choice (method "allEven") gets at most 12 edges. The one that decides only
 * the edges outside the trees (method "canBeCompleted") gets at most 12 such edges.
 */
class Tests {
    static final BigInteger MOD = BigInteger.valueOf(1_000_000_007);
    static int cases = 0;
    static int nodeLimit = Integer.MAX_VALUE, edgeLimit = Integer.MAX_VALUE, freeLimit = Integer.MAX_VALUE;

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

    static long key(int a, int b) {
        return Math.min(a, b) * 1_000_000L + Math.max(a, b);
    }

    /** Refuses input that the statement does not allow. */
    static void valid(int n, int[] ends) {
        if (n < 1 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (ends.length % 2 != 0 || ends.length > 400_000) throw new IllegalStateException("bad m");
        Set<Long> edges = new HashSet<>();
        for (int i = 0; i < ends.length; i += 2) {
            int a = ends[i], b = ends[i + 1];
            if (a < 1 || a > n || b < 1 || b > n) throw new IllegalStateException("bad node");
            if (a == b) throw new IllegalStateException("an edge from a node to itself");
            if (!edges.add(key(a, b))) throw new IllegalStateException("the same edge twice");
        }
    }

    /** m - n + the number of connected parts. */
    static int circles(int n, int[] ends) {
        int[] start = new int[n + 2], to = new int[ends.length], place = new int[n + 2], list = new int[n];
        for (int v : ends) start[v + 1]++;
        for (int v = 1; v <= n + 1; v++) place[v] = start[v] += start[v - 1];
        for (int i = 0; i < ends.length; i++) to[place[ends[i]]++] = ends[i ^ 1];
        boolean[] seen = new boolean[n + 1];
        int parts = 0;
        for (int v = 1; v <= n; v++) {
            if (seen[v]) continue;
            parts++;
            seen[v] = true;
            int size = 1;
            list[0] = v;
            while (size > 0) {
                int u = list[--size];
                for (int k = start[u]; k < start[u + 1]; k++) {
                    if (seen[to[k]]) continue;
                    seen[to[k]] = true;
                    list[size++] = to[k];
                }
            }
        }
        return ends.length / 2 - n + parts;
    }

    /** ways[s] = choices of the edges so far for which exactly the nodes in s are odd. */
    static long byTable(int n, int[] ends) {
        long[] ways = new long[1 << n];
        ways[0] = 1;
        for (int i = 0; i < ends.length; i += 2) {
            int flip = 1 << ends[i] - 1 | 1 << ends[i + 1] - 1;
            long[] after = ways.clone();
            for (int s = 0; s < ways.length; s++) after[s ^ flip] += ways[s];
            ways = after;
        }
        return ways[0];
    }

    static void check(long expected, int n, int[] ends) throws Exception {
        valid(n, ends);
        int m = ends.length / 2, free = circles(n, ends);
        if (BigInteger.TWO.modPow(BigInteger.valueOf(free), MOD).longValue() != expected) {
            throw new IllegalStateException("bad expected value");
        }
        if (n <= 10 && m <= 45 && byTable(n, ends) % MOD.longValue() != expected) {
            throw new IllegalStateException("references differ");
        }
        if (n > nodeLimit || m > edgeLimit || free > freeLimit) return;
        StringBuilder text = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String got = run(text.toString()).trim();
        if (!got.equals("" + expected)) {
            throw new AssertionError((m > 20 ? "n = " + n + ", m = " + m : text) + " expected " + expected + ", got " + got);
        }
        cases++;
    }

    static void expect(long expected, int n, int... ends) throws Exception {
        check(expected, n, ends);
    }

    static void refuse(long expected, int n, int... ends) throws Exception {
        try {
            check(expected, n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    static long power(int exponent) {
        return BigInteger.TWO.modPow(BigInteger.valueOf(exponent), MOD).longValue();
    }

    /** m random edges between the nodes 1 to n, after the given ones. */
    static int[] random(int n, int m, Random r, int... first) {
        Set<Long> edges = new HashSet<>();
        int[] all = Arrays.copyOf(first, 2 * m);
        for (int i = 0; i < first.length; i += 2) edges.add(key(first[i], first[i + 1]));
        for (int used = first.length; used < 2 * m; ) {
            int a = 1 + r.nextInt(n), b = 1 + r.nextInt(n);
            if (a == b || !edges.add(key(a, b))) continue;
            all[used++] = a;
            all[used++] = b;
        }
        return all;
    }

    /** A tree: node v is connected to a node at most `reach` before it. */
    static int[] tree(int n, int reach, Random r) {
        int[] ends = new int[2 * (n - 1)];
        for (int v = 2; v <= n; v++) {
            ends[2 * v - 4] = v;
            ends[2 * v - 3] = v - 1 - r.nextInt(Math.min(reach, v - 1));
        }
        return ends;
    }

    static int[] complete(int n) {
        int[] ends = new int[n * (n - 1)];
        int used = 0;
        for (int a = 1; a <= n; a++) {
            for (int b = a + 1; b <= n; b++) {
                ends[used++] = a;
                ends[used++] = b;
            }
        }
        return ends;
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("canBeCompleted")) freeLimit = 12;
            if (method.getName().equals("allEven")) {
                nodeLimit = 3_000;
                edgeLimit = 12;
            }
        }
        refuse(1, 0);
        refuse(1, 2, 1, 1);
        refuse(2, 2, 1, 2, 2, 1);
        refuse(1, 2, 1, 3);
        refuse(1, 3, 1, 2, 2, 3, 1, 3);                     // wrong expected value

        // Examples, dry runs, edge cases, the official CSES tests stored with this site
        expect(2, 4, 1, 2, 1, 3, 2, 3);
        expect(4, 4, 1, 2, 1, 3, 2, 3, 2, 4, 3, 4);
        expect(1, 5);
        expect(1, 1);
        expect(1, 100_000);
        expect(1, 2, 1, 2);
        expect(1, 5, 1, 2, 2, 3, 3, 4, 4, 5);
        expect(4, 6, 1, 2, 2, 3, 1, 3, 4, 5, 5, 6, 4, 6);
        expect(8, 4, complete(4));
        expect(719_476_260, 10, complete(10));
        expect(8, 10, 1, 2, 1, 3, 2, 4, 3, 4, 3, 5, 4, 5, 6, 7, 6, 8, 7, 8);
        expect(4, 6, 1, 2, 1, 3, 2, 3, 4, 5, 4, 6, 5, 6);
        Random r = new Random(47);
        for (int t = 0; t < 1500; t++) {
            int n = 2 + r.nextInt(8), most = n * (n - 1) / 2;
            int[] ends = random(n, r.nextInt(Math.min(most, 13) + 1), r);
            check(byTable(n, ends), n, ends);
        }
        for (int t = 0; t < 200; t++) {
            int n = 7 + r.nextInt(60), more = r.nextInt(13);
            check(power(more), n, random(n, n - 1 + more, r, tree(n, 1 + r.nextInt(n), r)));
            int m = r.nextInt(3 * n);
            int[] ends = random(n, m, r);
            check(power(circles(n, ends)), n, ends);
        }
        // The largest inputs
        int n = 100_000, m = 200_000;
        check(1, n, tree(n, 1, r));                         // a line
        check(1, n, tree(n, n, r));
        check(2, n, random(n, n, r, tree(n, 1, r)));
        check(power(100_001), n, random(n, m, r, tree(n, 1, r)));
        check(power(100_001), n, random(n, m, r, tree(n, n, r)));
        check(power(m - 632), 633, random(633, m, r, tree(633, 5, r)));
        int[] loose = random(n, m, r);
        check(power(circles(n, loose)), n, loose);
        System.out.println("PASS " + cases + " cases");
    }
}
