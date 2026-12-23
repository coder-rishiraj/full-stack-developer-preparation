import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Network Breakdown page (run by `npm run problems:verify`).
 * Small networks are compared with a brute force that is independent of the page: after every breakdown it
 * builds a table that says which computer reaches which one (Warshall). Large networks have a shape for which
 * the answer is known: in a network without circles every breakdown adds one component, and in a ring the first one adds none.
 * Large random networks are compared with labels that are recomputed after every breakdown (few breakdowns).
 * Slow rungs: "countGroups" and "reaches" may search the whole network after every breakdown. They get
 * only inputs with k * (n + m) up to 20 million. The others also run on n = 100,000 and m = k = 200,000.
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

    interface Attempt {
        void go() throws Exception;
    }

    /** The guard must refuse this input. */
    static void refused(Attempt attempt) throws Exception {
        try {
            attempt.go();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    static String text(int[] first, int[][]... parts) {
        StringBuilder out = new StringBuilder();
        line(out, first);
        for (int[][] part : parts) for (int[] row : part) line(out, row);
        return out.toString();
    }

    static void line(StringBuilder out, int[] row) {
        for (int i = 0; i < row.length; i++) out.append(i == 0 ? "" : " ").append(row[i]);
        out.append('\n');
    }

    /** "1 2, 2 3" becomes {{1, 2}, {2, 3}}. */
    static int[][] rows(String s) {
        if (s.isEmpty()) return new int[0][];
        String[] parts = s.split(", ");
        int[][] rows = new int[parts.length][];
        for (int i = 0; i < parts.length; i++) {
            StringTokenizer st = new StringTokenizer(parts[i]);
            rows[i] = new int[st.countTokens()];
            for (int j = 0; j < rows[i].length; j++) rows[i][j] = Integer.parseInt(st.nextToken());
        }
        return rows;
    }

    static void same(String expected, String got, String what) {
        if (!expected.equals(got)) {
            throw new AssertionError(what + ": expected " + shorten(expected) + " but got " + shorten(got));
        }
        cases++;
    }

    static String shorten(String s) {
        return s.length() > 200 ? s.substring(0, 200) + "..." : s;
    }

    static void validate(int n, int[][] links, int[][] breaks) {
        int m = links.length, k = breaks.length;
        if (n < 1 || n > 100_000 || m < 1 || m > 200_000 || k < 1 || k > m) throw new IllegalStateException("bad size");
        Set<Long> known = new HashSet<>();
        for (int[] e : links) {
            if (e[0] < 1 || e[1] < 1 || e[0] > n || e[1] > n || e[0] == e[1]) throw new IllegalStateException("bad connection");
            if (!known.add(pair(e))) throw new IllegalStateException("a connection is given twice");
        }
        for (int[] e : breaks) {
            if (!known.remove(pair(e))) throw new IllegalStateException("this connection does not exist or broke before");
        }
    }

    static long pair(int[] e) {
        return Math.max(e[0], e[1]) * 200_003L + Math.min(e[0], e[1]);
    }

    static int components(int n, List<int[]> links) {
        boolean[][] reach = new boolean[n + 1][n + 1];
        for (int i = 1; i <= n; i++) reach[i][i] = true;
        for (int[] e : links) reach[e[0]][e[1]] = reach[e[1]][e[0]] = true;
        for (int k = 1; k <= n; k++) {
            for (int i = 1; i <= n; i++) {
                if (!reach[i][k]) continue;
                for (int j = 1; j <= n; j++) reach[i][j] |= reach[k][j];
            }
        }
        int count = 0;
        for (int i = 1; i <= n; i++) {
            boolean first = true;
            for (int j = 1; j < i; j++) first &= !reach[i][j];
            if (first) count++;
        }
        return count;
    }

    /** For large networks: spread the smallest number along the connections until nothing changes. */
    static int componentsByLabels(int n, List<int[]> links) {
        int[] label = new int[n + 1];
        for (int i = 1; i <= n; i++) label[i] = i;
        for (boolean changed = true; changed; ) {
            changed = false;
            for (int[] e : links) {
                int low = Math.min(label[e[0]], label[e[1]]);
                if (label[e[0]] != low || label[e[1]] != low) {
                    label[e[0]] = label[e[1]] = low;
                    changed = true;
                }
            }
        }
        int count = 0;
        for (int i = 1; i <= n; i++) if (label[i] == i) count++;
        return count;
    }

    static String brute(int n, int[][] links, int[][] breaks) {
        List<int[]> left = new ArrayList<>(List.of(links));
        StringBuilder out = new StringBuilder();
        for (int[] b : breaks) {
            left.removeIf(e -> pair(e) == pair(b));
            out.append(n <= 40 ? components(n, left) : componentsByLabels(n, left)).append(' ');
        }
        return out.toString().trim();
    }

    static void check(int n, int[][] links, int[][] breaks, String expected) throws Exception {
        validate(n, links, breaks);
        boolean slow = has("countGroups") || has("reaches");
        if (slow && (long) breaks.length * (n + links.length) > 20_000_000) return;
        String in = text(new int[] {n, links.length, breaks.length}, links, breaks);
        same(expected, run(in), "input " + shorten(in.replace('\n', '/')));
    }

    static void example(int n, String links, String breaks, String output) throws Exception {
        int[][] l = rows(links), b = rows(breaks);
        validate(n, l, b);
        if (!brute(n, l, b).equals(output)) throw new IllegalStateException("the test expects a wrong output: " + output);
        check(n, l, b, output);
    }

    /** k of the connections in random order, half of them turned round. */
    static int[][] pick(int[][] links, int k, Random rnd) {
        List<int[]> all = new ArrayList<>();
        for (int[] e : links) all.add(rnd.nextBoolean() ? new int[] {e[1], e[0]} : e.clone());
        Collections.shuffle(all, rnd);
        return all.subList(0, k).toArray(new int[0][]);
    }

    static int[][] randomLinks(int n, int m, Random rnd) {
        Set<Long> known = new HashSet<>();
        List<int[]> links = new ArrayList<>();
        while (links.size() < m) {
            int[] e = {1 + rnd.nextInt(n), 1 + rnd.nextInt(n)};
            if (e[0] != e[1] && known.add(pair(e))) links.add(e);
        }
        return links.toArray(new int[0][]);
    }

    static String counting(int from, int to) {
        StringBuilder out = new StringBuilder();
        for (int i = from; i <= to; i++) out.append(i).append(' ');
        return out.toString().trim();
    }

    public static void main(String[] args) throws Exception {
        refused(() -> example(1, "", "", ""));
        refused(() -> example(2, "1 2", "1 2, 2 1", "2 2"));
        refused(() -> example(3, "1 2, 2 1", "1 2", "2"));
        refused(() -> example(3, "1 2", "1 3", "2"));
        refused(() -> example(3, "2 2", "2 2", "3"));
        refused(() -> example(3, "1 2, 2 3", "1 2", "3"));

        // Examples and edge cases on the page
        example(5, "1 2, 1 3, 2 3, 3 4, 4 5", "3 4, 2 3, 4 5", "2 2 3");
        example(6, "1 2, 2 3, 3 1, 4 5, 5 6", "2 1, 6 5, 3 2, 4 5", "2 3 4 5");
        example(2, "1 2", "2 1", "2");
        example(3, "1 2, 2 3, 3 1", "1 2", "1");
        example(3, "1 2, 2 3, 3 1", "1 2, 2 3, 3 1", "1 2 3");
        example(5, "2 4", "2 4", "5");
        example(4, "1 2, 2 3, 3 4", "2 3, 1 2, 3 4", "2 3 4");
        // Official CSES tests stored with the site
        example(10, "8 7, 10 8, 5 6, 5 10, 7 1, 8 3, 2 3, 3 9, 4 10, 10 1",
            "3 9, 2 3, 10 8, 7 1, 5 6", "2 3 3 4 5");
        example(10, "7 9, 3 7, 3 4, 4 5, 2 3, 9 10, 1 7, 9 8, 6 8, 6 3",
            "3 7, 2 3, 9 8, 6 3, 7 9", "1 2 3 4 5");
        example(10, "8 5, 7 9, 5 1, 9 10, 3 5, 9 1, 4 1, 7 8, 5 9, 3 10",
            "3 10, 3 5, 9 1, 9 10, 7 8", "3 4 4 5 5");
        example(10, "9 2, 8 1, 3 4, 8 9, 3 6, 3 9, 4 8, 2 1, 9 7, 5 8",
            "3 4, 9 7, 8 9, 3 9, 5 8", "2 3 3 4 5");
        example(10, "10 3, 7 3, 9 7, 4 9, 8 1, 10 5, 7 4, 10 8, 2 8, 8 7",
            "9 7, 7 4, 10 3, 2 8, 4 9", "2 3 3 4 5");
        example(5, "1 2, 1 3, 2 3, 3 4, 4 5",
            "4 3, 2 3, 4 5", "2 2 3");
        Random rnd = new Random(1677);
        for (int t = 0; t < 700; t++) {
            int n = 2 + rnd.nextInt(t < 600 ? 7 : 25);
            int m = 1 + rnd.nextInt(Math.min(n * (n - 1) / 2, 2 * n));
            int[][] links = randomLinks(n, m, rnd);
            int[][] breaks = pick(links, t % 3 == 0 ? m : 1 + rnd.nextInt(m), rnd);
            check(n, links, breaks, brute(n, links, breaks));
        }
        for (int t = 0; t < 4; t++) {
            int[][] links = randomLinks(20_000, 15_000 + 5_000 * t, rnd);
            int[][] breaks = pick(links, 40, rnd);
            check(20_000, links, breaks, brute(20_000, links, breaks));
        }

        // Chains and rings: the answer is known. The small ones are for the slow programs.
        for (int n : new int[] {1_500, 100_000}) {
            int[][] chain = new int[n - 1][], ring = new int[n][];
            for (int i = 1; i < n; i++) chain[i - 1] = ring[i - 1] = new int[] {i, i + 1};
            ring[n - 1] = new int[] {n, 1};
            check(n, chain, pick(chain, n - 1, rnd), counting(2, n));
            check(n, chain, chain, counting(2, n));
            check(n, ring, pick(ring, n, rnd), "1 " + counting(2, n));
        }
        // The largest numbers of connections and breakdowns: a double ring (i to i + 1 and i to i + 2)
        int n = 100_000;
        int[][] full = new int[2 * n][], order = new int[2 * n][];
        for (int i = 0; i < n; i++) {
            full[2 * i] = new int[] {i + 1, (i + 1) % n + 1};
            full[2 * i + 1] = new int[] {i + 1, (i + 2) % n + 1};
            order[i] = full[2 * i + 1];                  // first the long ones: nothing falls apart
            order[n + i] = full[2 * i];                  // then the ring
        }
        check(n, full, order, "1 ".repeat(n) + "1 " + counting(2, n));
        // Every pair differs only in the last bit: a ^ b == 1 for all of them
        int[][] twins = new int[n / 2 - 1][];
        for (int i = 0; i < twins.length; i++) twins[i] = new int[] {2 * i + 2, 2 * i + 3};
        check(n, twins, pick(twins, twins.length, rnd), counting(n - twins.length + 1, n));
        System.out.println("PASS " + cases + " cases");
    }
}
