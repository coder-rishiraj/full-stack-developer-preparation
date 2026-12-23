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
 * Tests for every "public class Main" on the Network Renovation page (run by `npm run problems:verify`).
 * Every valid answer is accepted: the printed connections are added, and no old connection may be a weak
 * point any more. Small networks are tested by breaking each connection and merging groups, large ones
 * with random marks (each new connection puts the same random number on both ends; a side of an old
 * connection whose marks cancel out is not left by any new one). The number k is compared with the
 * number of leaves, and for up to 6 computers also with a search through all smaller sets.
 * Slow rungs: trying every set (method "choose") gets at most 10 computers and k at most 3. Pairing with
 * repairs (method "repair") is quadratic and gets at most 5,000 computers.
 */
class Tests {
    static int cases = 0;
    static int nodeLimit = Integer.MAX_VALUE;
    static int newLimit = Integer.MAX_VALUE;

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

    /** Checks that the edges form a tree on 1..n, and returns {parents, order from computer 1}. */
    static int[][] root(int n, int[] ends) {
        if (n < 3 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (ends.length != 2 * (n - 1)) throw new IllegalStateException("expected n - 1 connections");
        int[] start = new int[n + 2], place = new int[n + 2], other = new int[ends.length];
        for (int v : ends) {
            if (v < 1 || v > n) throw new IllegalStateException("bad computer: " + v);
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
                if (u == 1 || parent[u] != 0) throw new IllegalStateException("the connections contain a circle");
                parent[u] = order[i];
                order[size++] = u;
            }
        }
        if (size != n) throw new IllegalStateException("not connected");
        return new int[][] {parent, order};
    }

    static int find(int[] group, int v) {
        while (group[v] != v) v = group[v];
        return v;
    }

    /** Small networks: is everything connected after the loss of each old connection? */
    static boolean safe(int n, int[] ends, int[] added) {
        for (int broken = 0; broken < ends.length; broken += 2) {
            int[] group = new int[n + 1];
            for (int v = 1; v <= n; v++) group[v] = v;
            int groups = n;
            for (int i = 0; i < ends.length + added.length; i += 2) {
                if (i == broken) continue;
                int a = i < ends.length ? ends[i] : added[i - ends.length];
                int b = i < ends.length ? ends[i + 1] : added[i + 1 - ends.length];
                a = find(group, a);
                b = find(group, b);
                if (a != b) groups--;
                group[a] = b;
            }
            if (groups != 1) return false;
        }
        return true;
    }

    /** Large networks: the marks of the new connections are combined below each computer. */
    static boolean safeByMarks(int n, int[][] rooted, int[] added) {
        Random r = new Random(7);
        long[] mark = new long[n + 1];
        for (int i = 0; i < added.length; i += 2) {
            long x = r.nextLong();
            mark[added[i]] ^= x;
            mark[added[i + 1]] ^= x;
        }
        for (int i = n - 1; i > 0; i--) {
            int v = rooted[1][i];
            if (mark[v] == 0) return false;
            mark[rooted[0][v]] ^= mark[v];
        }
        return true;
    }

    /** Is there a safe set with exactly k new connections, starting with the pair (x, y)? */
    static boolean possible(int n, int[] ends, int[] added, int k, int x, int y) {
        if (2 * k == added.length) return safe(n, ends, added);
        for (; x < n; x++, y = x + 1) {
            for (; y <= n; y++) {
                added[2 * k] = x;
                added[2 * k + 1] = y;
                if (possible(n, ends, added, k + 1, x, y)) return true;
            }
        }
        return false;
    }

    /** What is wrong with this output, or null. */
    static String judge(int n, int[] ends, int[][] rooted, int want, String output) {
        StringTokenizer tokens = new StringTokenizer(output);
        int[] t = new int[tokens.countTokens()];
        for (int i = 0; i < t.length; i++) t[i] = Integer.parseInt(tokens.nextToken());
        if (t.length == 0 || t[0] != want) return "k should be " + want;
        if (t.length != 1 + 2 * want) return "wrong number of lines";
        int[] added = Arrays.copyOfRange(t, 1, t.length);
        for (int v : added) if (v < 1 || v > n) return "no such computer: " + v;
        boolean ok = safeByMarks(n, rooted, added);
        if (n <= 12 && ok != safe(n, ends, added)) throw new IllegalStateException("references differ");
        return ok ? null : "some old connection is still a weak point";
    }

    static void check(int n, int... ends) throws Exception {
        int[][] rooted = root(n, ends);
        int[] degree = new int[n + 1];
        for (int v : ends) degree[v]++;
        int leaves = 0;
        for (int d : degree) if (d == 1) leaves++;
        int want = (leaves + 1) / 2;
        if (n <= 6 && possible(n, ends, new int[2 * (want - 1)], 0, 1, 2)) throw new IllegalStateException("k is too large");
        if (n > nodeLimit || want > newLimit) return;
        StringBuilder text = new StringBuilder().append(n).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String output = run(text.toString()), wrong = judge(n, ends, rooted, want, output);
        if (wrong != null) {
            throw new AssertionError(wrong + (n <= 30 ? ": " + Arrays.toString(ends) + " gave " + output : ": n = " + n));
        }
        cases++;
    }

    static void refuse(int n, int... ends) throws Exception {
        try {
            check(n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    static void reject(String output, int n, int... ends) {
        int[] degree = new int[n + 1];
        for (int v : ends) degree[v]++;
        int leaves = 0;
        for (int d : degree) if (d == 1) leaves++;
        if (judge(n, ends, root(n, ends), (leaves + 1) / 2, output) == null) throw new AssertionError("a wrong output was accepted: " + output);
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

    static int[] star(int n) {
        int[] ends = new int[2 * (n - 1)];
        for (int v = 2; v <= n; v++) {
            ends[2 * v - 4] = 1;
            ends[2 * v - 3] = v;
        }
        return ends;
    }

    /** A centre with m branches, and two leaves on each branch. */
    static int[] forks(int m) {
        int[] ends = new int[6 * m];
        for (int i = 0, at = 0; i < m; i++) {
            for (int v : new int[] {1, 2 + i, 2 + i, 2 + m + i, 2 + i, 2 + 2 * m + i}) ends[at++] = v;
        }
        return ends;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("choose")) {
                nodeLimit = 10;
                newLimit = 3;
            }
            if (m.getName().equals("repair")) nodeLimit = 5_000;
        }
        refuse(2, 1, 2);
        refuse(4, 1, 2, 2, 3);
        refuse(4, 1, 2, 2, 3, 3, 1);
        refuse(3, 1, 2, 2, 4);
        int[] first = {1, 2, 1, 3, 3, 4, 3, 5}, second = {1, 2, 1, 3, 3, 4, 2, 5, 2, 7, 4, 6, 4, 8};
        reject("1\n2 4\n", 5, first);
        reject("2\n4 5\n1 2\n", 5, first);
        reject("3\n2 4\n4 5\n2 5\n", 5, first);
        reject("2\n5 7\n6 8\n", 8, second);

        // Examples, dry runs, edge cases, and the examples for mistakes
        check(5, first);
        check(8, second);
        check(3, 1, 2, 2, 3);
        check(3, 1, 2, 1, 3);
        check(4, 1, 2, 1, 3, 1, 4);
        check(6, star(6));
        check(7, star(7));
        check(6, 1, 2, 1, 4, 1, 3, 4, 5, 4, 6);
        check(9, 1, 2, 1, 3, 2, 4, 2, 5, 3, 6, 3, 7, 5, 8, 7, 9);
        // The official CSES tests stored with this site
        check(10, 4, 5, 3, 4, 2, 3, 9, 10, 8, 9, 5, 6, 7, 8, 6, 7, 1, 2);
        check(10, 1, 8, 1, 3, 3, 5, 5, 7, 6, 9, 1, 2, 4, 6, 4, 10, 3, 4);
        check(10, 1, 5, 3, 7, 2, 10, 3, 8, 1, 6, 2, 3, 2, 4, 1, 2, 7, 9);
        check(10, 1, 2, 1, 3, 3, 4, 3, 5, 5, 6, 1, 7, 7, 8, 8, 9, 9, 10);
        check(7, 1, 2, 2, 3, 2, 4, 1, 5, 5, 6, 5, 7);
        check(6, 1, 2, 1, 3, 1, 4, 4, 5, 4, 6);
        check(7, 1, 2, 1, 3, 2, 4, 2, 5, 3, 6, 3, 7);
        check(10, 8, 4, 3, 4, 4, 6, 2, 3, 1, 5, 1, 2, 3, 9, 4, 7, 5, 10);
        check(7, 1, 2, 1, 5, 2, 3, 2, 6, 5, 4, 5, 7);
        check(8, 1, 2, 1, 3, 2, 4, 2, 5, 2, 6, 2, 7, 3, 8);
        check(10, 2, 1, 3, 1, 4, 2, 5, 4, 6, 5, 7, 1, 8, 4, 9, 5, 10, 1);
        check(8, 1, 3, 7, 5, 4, 3, 5, 1, 8, 1, 6, 3, 2, 4);
        Random r = new Random(43);
        for (int t = 0; t < 300; t++) {
            int n = 3 + r.nextInt(6);
            check(n, random(n, 1 + r.nextInt(8), true, r));
        }
        for (int t = 0; t < 150; t++) {
            int n = 9 + r.nextInt(40);
            check(n, random(n, 1 + r.nextInt(20), true, r));
        }
        for (int t = 0; t < 30; t++) {
            int n = 50 + r.nextInt(3_000);
            check(n, random(n, 1 + r.nextInt(100), t % 2 == 0, r));
        }
        check(4_999, forks(1_666));
        // The largest inputs: chain, shuffled chain, centre, branches, random shapes
        int n = 100_000;
        check(n, random(n, 1, false, r));
        check(n, random(n, 1, true, r));
        check(n, star(n));
        check(n, forks(33_333));
        check(n, random(n, n, true, r));
        check(n - 1, random(n - 1, 3, true, r));
        System.out.println("PASS " + cases + " cases");
    }
}
