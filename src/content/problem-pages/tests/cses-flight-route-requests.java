import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Flight Route Requests page (run by `npm run problems:verify`).
 * For up to 5 cities the true minimum comes from a table over ALL sets of flights: which requests does a set
 * fulfil, and what is the smallest set that fulfils at least these? It does not use the formula of the page.
 * All 4,095 sets of requests between 4 cities are tested. Larger inputs are built from groups with a known answer.
 * Slow rungs: "reachable" tries every set of flights and gets at most 4 cities, and a few inputs with 5.
 * "comesBack" searches from every city and gets only n * (n + m) up to 20 million.
 * The others also run on 100,000 cities and 200,000 requests, chains included.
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

    static void validate(int n, int[][] requests) {
        if (n < 1 || n > 100_000 || requests.length < 1 || requests.length > 200_000) throw new IllegalStateException("bad size");
        Set<Long> known = new HashSet<>();
        for (int[] r : requests) {
            if (r[0] < 1 || r[1] < 1 || r[0] > n || r[1] > n) throw new IllegalStateException("bad request");
            if (!known.add(r[0] * 1_000_003L + r[1])) throw new IllegalStateException("a request is given twice");
        }
    }

    static int bit(int n, int a, int b) {
        return a * (n - 1) + (b > a ? b - 1 : b);
    }

    /** need[R] = fewest flights that make at least the routes in R possible. Bit(a, b) is the pair a to b. */
    static byte[] table(int n) {
        int pairs = n * (n - 1);
        byte[] need = new byte[1 << pairs];
        Arrays.fill(need, (byte) 100);
        int[] row = new int[n];
        for (int set = 0; set < 1 << pairs; set++) {
            for (int a = 0; a < n; a++) {
                row[a] = 1 << a;
                for (int b = 0; b < n; b++) if (a != b && (set >> bit(n, a, b) & 1) == 1) row[a] |= 1 << b;
            }
            for (int k = 0; k < n; k++) for (int a = 0; a < n; a++) if ((row[a] >> k & 1) == 1) row[a] |= row[k];
            int routes = 0;
            for (int a = 0; a < n; a++) for (int b = 0; b < n; b++) if (a != b && (row[a] >> b & 1) == 1) routes |= 1 << bit(n, a, b);
            need[routes] = (byte) Math.min(need[routes], Integer.bitCount(set));
        }
        for (int p = 0; p < pairs; p++) {                // a set with more routes also fulfils fewer requests
            for (int r = 0; r < 1 << pairs; r++) if ((r >> p & 1) == 0) need[r] = (byte) Math.min(need[r], need[r | 1 << p]);
        }
        return need;
    }

    static int lookUp(byte[] need, int n, int[][] requests) {
        int set = 0;
        for (int[] r : requests) if (r[0] != r[1]) set |= 1 << bit(n, r[0] - 1, r[1] - 1);
        return need[set];
    }

    static void check(int n, int[][] requests, int expected) throws Exception {
        validate(n, requests);
        if (has("reachable") && n > 5) return;
        if (has("comesBack") && (long) n * (n + requests.length) > 20_000_000) return;
        String in = text(new int[] {n, requests.length}, requests);
        same(String.valueOf(expected), run(in), "input " + shorten(in.replace('\n', '/')));
    }

    static void example(int n, String requests, int expected) throws Exception {
        check(n, rows(requests), expected);
    }

    /** Groups on shuffled city numbers. Positive size: requests go forward only. Negative: a cycle as well. */
    static void groups(int[] sizes, int extra, int alone, long seed) throws Exception {
        Random rnd = new Random(seed);
        int n = alone, expected = 0;
        for (int s : sizes) n += Math.abs(s);
        int[] city = new int[n];
        for (int i = 0; i < n; i++) {
            int j = rnd.nextInt(i + 1);
            city[i] = city[j];
            city[j] = i + 1;
        }
        List<int[]> requests = new ArrayList<>();
        Set<Long> known = new HashSet<>();
        int start = 0;
        for (int size : sizes) {
            int k = Math.abs(size);
            for (int i = 1; i < k; i++) add(requests, known, city[start + rnd.nextInt(i)], city[start + i]);
            for (int i = 0; i < extra; i++) {
                int x = rnd.nextInt(k), y = rnd.nextInt(k);
                if (x != y) add(requests, known, city[start + Math.min(x, y)], city[start + Math.max(x, y)]);
            }
            if (size < 0) {                              // x to y and back
                int x = rnd.nextInt(k - 1), y = x + 1 + rnd.nextInt(k - 1 - x);
                add(requests, known, city[start + x], city[start + y]);
                add(requests, known, city[start + y], city[start + x]);
            }
            expected += size < 0 ? k : k - 1;
            start += k;
        }
        for (int i = requests.size() - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int[] t = requests.get(i);
            requests.set(i, requests.get(j));
            requests.set(j, t);
        }
        check(n, requests.toArray(new int[0][]), expected);
    }

    static void add(List<int[]> requests, Set<Long> known, int a, int b) {
        if (known.add(a * 1_000_003L + b)) requests.add(new int[] {a, b});
    }

    public static void main(String[] args) throws Exception {
        refused(() -> example(2, "", 0));
        refused(() -> example(2, "1 3", 1));
        refused(() -> example(2, "1 2, 1 2", 1));
        refused(() -> example(0, "1 1", 0));

        // Examples and edge cases on the page
        example(4, "1 2, 2 3, 2 4, 3 1, 3 4", 4);
        example(5, "1 2, 1 3, 2 3, 4 5, 5 4", 4);
        example(1, "1 1", 0);
        example(3, "2 2, 1 2", 1);
        example(2, "1 2, 2 1", 2);
        example(4, "1 2, 1 3, 2 4, 3 4", 3);
        example(4, "1 2, 3 4", 2);
        example(5, "2 4", 1);
        example(4, "1 2, 2 3, 3 2, 3 4", 4);
        // Official CSES tests stored with the site
        example(2, "1 2", 1);
        example(3, "1 2, 2 3, 1 3", 2);
        example(3, "1 2, 2 3, 3 1", 3);
        example(4, "1 2, 1 3, 4 3, 4 1, 4 2", 3);
        example(4, "1 2, 3 4", 2);
        example(3, "2 3", 1);
        example(6, "1 2, 2 3, 3 1, 4 5, 6 4, 6 5", 5);
        example(6, "1 2, 2 3, 3 1, 4 5, 5 6, 6 4", 6);
        example(4, "1 2, 2 3, 2 4, 3 1, 3 4", 4);
        example(3, "1 2, 2 3", 2);
        example(7, "1 2, 2 3", 2);
        example(4, "1 2, 1 3, 2 4, 3 4", 3);
        // Every set of requests between 2, 3 and 4 cities, with and without a request from a city to itself
        for (int n = 2; n <= 4; n++) {
            byte[] need = table(n);
            for (int set = 1; set < need.length; set++) {
                List<int[]> requests = new ArrayList<>();
                for (int a = 0; a < n; a++) {
                    for (int b = 0; b < n; b++) if (a != b && (set >> bit(n, a, b) & 1) == 1) requests.add(new int[] {a + 1, b + 1});
                }
                if (set % 7 == 0) requests.add(new int[] {1 + set % n, 1 + set % n});
                check(n, requests.toArray(new int[0][]), need[set]);
            }
        }
        // Random requests between 5 cities
        Random rnd = new Random(1699);
        byte[] need = table(5);
        for (int t = 0; t < (has("reachable") ? 3 : 2_000); t++) {
            List<int[]> requests = new ArrayList<>();
            Set<Long> known = new HashSet<>();
            int m = 1 + rnd.nextInt(7);
            for (int i = 0; i < m; i++) add(requests, known, 1 + rnd.nextInt(5), 1 + rnd.nextInt(5));
            int[][] r = requests.toArray(new int[0][]);
            check(5, r, lookUp(need, 5, r));
        }
        // Larger inputs with a known answer
        for (int t = 0; t < 300; t++) {
            int[] sizes = new int[1 + rnd.nextInt(6)];
            for (int i = 0; i < sizes.length; i++) sizes[i] = (2 + rnd.nextInt(12)) * (rnd.nextBoolean() ? 1 : -1);
            groups(sizes, rnd.nextInt(8), rnd.nextInt(4), t);
        }
        groups(new int[] {900, -900, 200}, 300, 50, 1);
        groups(new int[] {100_000}, 100_000, 0, 2);
        groups(new int[] {-100_000}, 99_000, 0, 3);
        int[] many = new int[25_000];
        for (int i = 0; i < many.length; i++) many[i] = i % 2 == 0 ? 4 : -4;
        groups(many, 2, 0, 4);
        // Chains in both directions, a ring, a star
        for (int n : new int[] {2_000, 100_000}) {
            int[][] up = new int[n - 1][], down = new int[n - 1][], ring = new int[n][], star = new int[n - 1][];
            for (int i = 1; i < n; i++) {
                up[i - 1] = ring[i - 1] = new int[] {i, i + 1};
                down[i - 1] = new int[] {i + 1, i};
                star[i - 1] = new int[] {i + 1, 1};
            }
            ring[n - 1] = new int[] {n, 1};
            check(n, up, n - 1);
            check(n, down, n - 1);
            check(n, ring, n);
            check(n, star, n - 1);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
