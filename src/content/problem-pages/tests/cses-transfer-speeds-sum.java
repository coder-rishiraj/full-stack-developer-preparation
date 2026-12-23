import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Transfer Speeds Sum page (run by `npm run problems:verify`).
 * Networks with up to 60 computers are compared with a table of d(a, b) for all pairs. It is filled by
 * "best way over computer k" (as in Floyd-Warshall) and is independent of the page. Large networks have a shape
 * with a known sum: equal speeds, a chain with rising speeds, a star.
 * Slow rungs: "speedsFrom" searches from every computer and "countPiece" can count nearly everything after every
 * cut. They get at most 3,000 computers. The others also run on 200,000.
 * The larger official test (1,000 computers) is not copied here. It was run by hand on every program.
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

    static void validate(int n, int[][] links) {
        if (n < 1 || n > 200_000 || links.length != n - 1) throw new IllegalStateException("bad size");
        int[] name = new int[n + 1], tail = new int[n + 1], next = new int[n + 1], count = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            name[i] = tail[i] = i;
            count[i] = 1;
        }
        for (int[] e : links) {
            if (e[0] < 1 || e[1] < 1 || e[0] > n || e[1] > n || e[2] < 1 || e[2] > 1_000_000) throw new IllegalStateException("bad connection");
            int a = name[e[0]], b = name[e[1]];
            if (a == b) throw new IllegalStateException("not a tree");
            if (count[a] < count[b]) {
                int t = a;
                a = b;
                b = t;
            }
            for (int c = b; c != 0; c = next[c]) name[c] = a;      // rename the smaller group
            next[tail[a]] = b;
            tail[a] = tail[b];
            count[a] += count[b];
        }
    }

    static long brute(int n, int[][] links) {
        int[][] d = new int[n + 1][n + 1];               // 0: no route known yet
        for (int[] e : links) d[e[0]][e[1]] = d[e[1]][e[0]] = e[2];
        for (int k = 1; k <= n; k++) {
            for (int i = 1; i <= n; i++) {
                for (int j = 1; j <= n; j++) d[i][j] = Math.max(d[i][j], Math.min(d[i][k], d[k][j]));
            }
        }
        long sum = 0;
        for (int i = 1; i <= n; i++) for (int j = i + 1; j <= n; j++) sum += d[i][j];
        return sum;
    }

    static void check(int n, int[][] links, long expected) throws Exception {
        validate(n, links);
        if (n > 3_000 && (has("speedsFrom") || has("countPiece"))) return;
        String in = text(new int[] {n}, links);
        same(String.valueOf(expected), run(in), "input " + shorten(in.replace('\n', '/')));
    }

    static void example(int n, String links, long expected) throws Exception {
        int[][] l = rows(links);
        validate(n, l);
        if (brute(n, l) != expected) throw new IllegalStateException("the test expects a wrong sum: " + expected);
        check(n, l, expected);
    }

    /** Computer i + 1 is connected with one of the last "reach" computers before it. The numbers are shuffled. */
    static int[][] randomTree(int n, int reach, int maxSpeed, Random rnd) {
        int[] id = new int[n];
        for (int i = 0; i < n; i++) {
            int j = rnd.nextInt(i + 1);
            id[i] = id[j];
            id[j] = i + 1;
        }
        int[][] links = new int[n - 1][];
        for (int i = 1; i < n; i++) {
            int before = i - 1 - rnd.nextInt(Math.min(i, reach));
            links[i - 1] = new int[] {id[i], id[before], 1 + rnd.nextInt(maxSpeed)};
        }
        return links;
    }

    public static void main(String[] args) throws Exception {
        refused(() -> example(0, "", 0));
        refused(() -> example(3, "1 2 5", 5));
        refused(() -> example(3, "1 2 5, 2 1 4", 5));
        refused(() -> example(2, "1 2 0", 0));
        refused(() -> example(2, "1 2 1000001", 1_000_001));
        refused(() -> example(2, "1 2 7", 8));

        // Examples and edge cases on the page (the first one is also the first official test)
        example(4, "1 2 5, 2 3 1, 2 4 2", 12);
        example(6, "1 2 4, 2 3 7, 2 4 2, 4 5 7, 4 6 3", 46);
        example(1, "", 0);
        example(2, "2 1 1000000", 1_000_000);
        example(4, "1 2 3, 2 3 3, 3 4 3", 18);
        example(4, "1 2 1, 2 3 2, 3 4 3", 10);
        example(5, "3 1 4, 3 2 1, 3 4 9, 3 5 4", 33);

        Random rnd = new Random(3111);
        for (int t = 0; t < 600; t++) {
            int n = 1 + rnd.nextInt(t < 500 ? 9 : 60);
            int[][] links = randomTree(n, t % 2 == 0 ? n : 2, t % 3 == 0 ? 3 : 1_000_000, rnd);
            check(n, links, brute(n, links));
        }
        for (int n : new int[] {3_000, 200_000}) {
            long pairs = (long) n * (n - 1) / 2;
            // The largest sum: all speeds 10^6
            int[][] links = randomTree(n, n, 1, rnd);
            for (int[] e : links) e[2] = 1_000_000;
            check(n, links, pairs * 1_000_000);
            // A chain with the speeds 1, 2, 3, ...: connection i is the slowest one for n - i pairs
            // (from computer i to everything behind it)
            int[][] chain = new int[n - 1][];
            long sum = 0;
            for (int i = 1; i < n; i++) {
                chain[i - 1] = new int[] {i, i + 1, i};
                sum += (long) i * (n - i);
            }
            check(n, chain, sum);
            // A star with the speeds 1, 2, 3, ...: connection i is the slowest one against the middle and all faster ones
            int[][] star = new int[n - 1][];
            for (int i = 1; i < n; i++) star[i - 1] = new int[] {i + 1, 1, i};
            check(n, star, sum);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
