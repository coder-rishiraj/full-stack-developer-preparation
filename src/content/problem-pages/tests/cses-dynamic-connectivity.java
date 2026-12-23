import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Dynamic Connectivity page (run by `npm run problems:verify`).
 * With up to 300 nodes the test keeps a table of all pairs and floods it after each event; that shares no code with
 * the page. The largest inputs have known answers. If all edges come from one tree, there are n minus (number of
 * edges) components. If all edges come from one ring, there are as many components as missing ring edges, at least 1.
 * If a node of a hub is tied to the hub by two edges, it is alone only when both are missing.
 * Slow rung: the program that counts from scratch (method "recount") only gets inputs with k * (n + m + k) up to
 * 6 million, so its largest cases have 100,000 nodes with a few events, or a few nodes with 2,000 events.
 */
class Tests {
    static int cases = 0;
    static long mostWork = Long.MAX_VALUE;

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

    /** events = {type, a, b}. */
    static void guard(int n, int[][] edges, int[][] events) {
        int m = edges.length, k = events.length;
        if (n < 2 || n > 100_000 || m < 1 || k < 1 || m > 100_000 || k > 100_000) throw new IllegalStateException("bad size");
        java.util.HashSet<String> now = new java.util.HashSet<>();
        for (int i = 0; i < m + k; i++) {
            int[] e = i < m ? edges[i] : new int[] {events[i - m][1], events[i - m][2]};
            int type = i < m ? 1 : events[i - m][0], a = Math.min(e[0], e[1]), b = Math.max(e[0], e[1]);
            if (a < 1 || b > n || a == b) throw new IllegalStateException("bad edge");
            if (type != 1 && type != 2) throw new IllegalStateException("bad type");
            if (type == 1 && !now.add(a + "-" + b)) throw new IllegalStateException("this edge exists already");
            if (type == 2 && !now.remove(a + "-" + b)) throw new IllegalStateException("this edge does not exist");
        }
    }

    static int flood(int n, boolean[][] tied) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int components = 0;
        for (int s = 1; s <= n; s++) {
            if (seen[s]) continue;
            components++;
            int size = 0;
            queue[size++] = s;
            seen[s] = true;
            for (int i = 0; i < size; i++) {
                for (int v = 1; v <= n; v++) {
                    if (tied[queue[i]][v] && !seen[v]) {
                        seen[v] = true;
                        queue[size++] = v;
                    }
                }
            }
        }
        return components;
    }

    static int[] plain(int n, int[][] edges, int[][] events) {
        boolean[][] tied = new boolean[n + 1][n + 1];
        for (int[] e : edges) tied[e[0]][e[1]] = tied[e[1]][e[0]] = true;
        int[] out = new int[events.length + 1];
        out[0] = flood(n, tied);
        for (int i = 1; i < out.length; i++) {
            int[] g = events[i - 1];
            tied[g[1]][g[2]] = tied[g[2]][g[1]] = g[0] == 1;
            out[i] = flood(n, tied);
        }
        return out;
    }

    static void compare(int n, int[][] edges, int[][] events, int[] want) throws Exception {
        guard(n, edges, events);
        long m = edges.length, k = events.length;
        if (k * (n + m + k) > mostWork) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append(' ').append(k).append('\n');
        for (int[] e : edges) in.append(e[0]).append(' ').append(e[1]).append('\n');
        for (int[] g : events) in.append(g[0]).append(' ').append(g[1]).append(' ').append(g[2]).append('\n');
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("n = " + n + ", after event " + i + ": expected " + want[i] + " but got " + got[i]);
            }
        }
        cases++;
    }

    static int[][] numbers(String text) {
        String[] parts = text.split(", ");
        int[][] out = new int[parts.length][];
        for (int i = 0; i < out.length; i++) {
            String[] t = parts[i].split(" ");
            out[i] = new int[t.length];
            for (int j = 0; j < t.length; j++) out[i][j] = Integer.parseInt(t[j]);
        }
        return out;
    }

    static void check(int n, String edges, String events, int... expected) throws Exception {
        int[][] e = numbers(edges), g = numbers(events);
        guard(n, e, g);
        if (!Arrays.equals(plain(n, e, g), expected)) throw new IllegalStateException("bad expected values: " + events);
        compare(n, e, g, expected);
    }

    static void refuse(int n, String edges, String events, int... expected) throws Exception {
        try {
            check(n, edges, events, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** Starts with m of the given pairs and flips random ones. Returns {edges, events}; present ends as the last state. */
    static int[][][] flips(Random random, int[][] pairs, int m, int k, int among, boolean[] present, int[] ids) {
        int[] order = new int[pairs.length];
        for (int i = 0; i < order.length; i++) {
            int j = random.nextInt(i + 1);
            order[i] = order[j];
            order[j] = i;
        }
        int[][] edges = new int[m][], events = new int[k][];
        for (int i = 0; i < m; i++) {
            edges[i] = pairs[order[i]];
            present[order[i]] = true;
        }
        for (int i = 0; i < k; i++) {
            int id = random.nextInt(among);
            int[] p = pairs[id];
            boolean turn = random.nextBoolean();
            events[i] = new int[] {present[id] ? 2 : 1, turn ? p[1] : p[0], turn ? p[0] : p[1]};
            present[id] = !present[id];
            ids[i] = id;
        }
        return new int[][][] {edges, events};
    }

    static void small(Random random, int n, int m, int k) throws Exception {
        int[][] pairs = new int[n * (n - 1) / 2][];
        int size = 0;
        for (int a = 1; a <= n; a++) for (int b = a + 1; b <= n; b++) pairs[size++] = new int[] {a, b};
        int[][][] g = flips(random, pairs, Math.min(m, size), k, size, new boolean[size], new int[k]);
        compare(n, g[0], g[1], plain(n, g[0], g[1]));
    }

    /** kind 0: random tree, 1: line, 2: ring, 3: hub with two edges to each other node. */
    static void large(Random random, int kind, int n, int m, int k, int among) throws Exception {
        int count = kind == 3 ? 2 * (n - 2) : kind == 2 ? n : n - 1;
        int[][] pairs = new int[count][];
        for (int i = 0; i < count; i++) {
            if (kind == 0) pairs[i] = new int[] {i + 2, 1 + random.nextInt(i + 1)};
            else if (kind == 3) pairs[i] = new int[] {i / 2 + 3, 1 + i % 2};
            else pairs[i] = new int[] {i + 1, i + 1 == n ? 1 : i + 2};
        }
        boolean[] present = new boolean[count];
        int[] ids = new int[k];
        int[][][] g = flips(random, pairs, m, k, among, present, ids);
        int[] want = new int[k + 1];
        boolean[] now = new boolean[count];
        for (int i = 0; i < count; i++) now[i] = present[i];
        for (int i = 0; i < k; i++) now[ids[i]] = !now[ids[i]];             // back to the start
        int here = 0, alone = 0, both = 0;
        for (int i = 0; i < count; i++) if (now[i]) here++;
        if (kind == 3) {
            for (int i = 0; i < count; i += 2) {
                if (!now[i] && !now[i + 1]) alone++;
                if (now[i] && now[i + 1]) both++;
            }
        }
        for (int i = 0; i <= k; i++) {
            if (i > 0) {
                int id = ids[i - 1], other = id ^ 1;
                if (kind == 3) {
                    if (now[other]) both += now[id] ? -1 : 1;
                    else alone += now[id] ? 1 : -1;
                }
                here += now[id] ? -1 : 1;
                now[id] = !now[id];
            }
            // hub: nodes 1 and 2 are joined as soon as one node has both edges
            want[i] = kind == 3 ? alone + (both > 0 ? 1 : 2) : kind == 2 ? Math.max(1, n - here) : n - here;
        }
        compare(n, g[0], g[1], want);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("recount")) mostWork = 6_000_000;
        refuse(3, "1 2", "1 1 2", 2, 2);                    // exists already
        refuse(3, "1 2", "1 2 1", 2, 2);
        refuse(3, "1 2", "2 1 3", 2, 2);                    // does not exist
        refuse(3, "1 2", "3 1 2", 2, 2);
        refuse(3, "1 1", "1 1 2", 3, 2);
        refuse(3, "1 2", "1 2 3", 2, 2);                    // the expected value is wrong

        // Examples, dry runs, edge cases and the inputs of the claimed bugs
        check(5, "1 4, 2 3, 3 5", "1 2 5, 2 3 5, 1 1 2", 2, 2, 2, 1);
        check(4, "1 2, 2 3", "1 3 1, 2 1 2, 1 4 1, 2 3 2, 1 2 1, 2 1 4, 2 1 3", 2, 2, 2, 1, 2, 1, 2, 3);
        check(2, "1 2", "2 1 2", 1, 2);
        check(2, "1 2", "2 2 1, 1 1 2, 2 1 2, 1 2 1", 1, 2, 1, 2, 1);
        check(3, "1 2, 2 3, 3 1", "2 1 2, 2 2 3, 2 3 1", 1, 1, 2, 3);
        check(6, "1 2", "1 3 4, 1 5 6, 1 2 3, 1 4 5", 5, 4, 3, 2, 1);
        check(4, "1 2, 3 4", "2 1 2, 1 1 3", 2, 3, 2);
        // The stored official tests
        check(10, "6 3, 8 3, 5 4, 9 5, 2 1, 9 7, 8 7, 8 6, 4 2, 7 10",
            "2 9 5, 2 7 10, 1 10 8, 1 10 9, 2 2 1, 1 5 10, 1 2 8, 1 9 6, 2 6 3, 2 8 3", 1, 2, 3, 2, 2, 3, 2, 2, 2, 2, 3);
        check(7, "1 5, 2 5, 6 7", "1 1 2, 2 1 5, 1 4 6, 1 5 6, 1 1 4, 2 1 2, 2 4 6, 1 5 7", 4, 4, 4, 3, 2, 2, 2, 3, 3);

        Random random = new Random(2133);
        for (int round = 0; round < 1500; round++) {
            int n = 2 + random.nextInt(round % 10 == 0 ? 25 : 6);
            small(random, n, 1 + random.nextInt(2 * n), 1 + random.nextInt(round % 10 == 0 ? 80 : 20));
        }
        small(random, 300, 250, 400);
        small(random, 300, 600, 400);
        // Large for every program
        large(random, 1, 100_000, 99_000, 20, 99_999);
        large(random, 2, 500, 400, 2000, 500);
        // The largest inputs
        large(random, 0, 100_000, 99_999, 100_000, 99_999);
        large(random, 1, 100_000, 99_999, 100_000, 99_999);
        large(random, 2, 100_000, 100_000, 100_000, 100_000);
        large(random, 2, 100_000, 100_000, 100_000, 3);     // the same three edges again and again
        large(random, 3, 50_002, 100_000, 100_000, 100_000);
        System.out.println("PASS " + cases + " cases");
    }
}
