import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the School Excursion page (run by `npm run problems:verify`).
 * Small inputs (n up to 14) are compared with a brute force that is independent of the page: it tries every
 * way to split the children and keeps the splits that break no wish. Larger inputs are compared with a
 * subset sum that counts the fewest copies used of each size, on groups that the test itself chose.
 * Slow rungs: "choose" doubles its work with every group and gets at most 18 groups. "addGroup" does one pass
 * per group and gets at most 5 million steps (n * groups). The others also run on 100,000 children.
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

    static void validate(int n, int[][] wishes) {
        if (n < 1 || n > 100_000 || wishes.length > 100_000) throw new IllegalStateException("bad size");
        for (int[] w : wishes) {
            if (w.length != 2 || w[0] < 1 || w[1] < 1 || w[0] > n || w[1] > n) throw new IllegalStateException("bad wish");
        }
    }

    /** Tries all 2^n ways to split the children. */
    static String brute(int n, int[][] wishes) {
        boolean[] ok = new boolean[n + 1];
        for (int zoo = 0; zoo < 1 << n; zoo++) {
            boolean good = true;
            for (int[] w : wishes) good &= (zoo >> (w[0] - 1) & 1) == (zoo >> (w[1] - 1) & 1);
            if (good) ok[Integer.bitCount(zoo)] = true;
        }
        return bits(ok);
    }

    static String bits(boolean[] ok) {
        StringBuilder out = new StringBuilder();
        for (int i = 1; i < ok.length; i++) out.append(ok[i] ? '1' : '0');
        return out.toString();
    }

    /** The expected answer for known group sizes: one pass per different size with a counter of used copies. */
    static String expected(int n, int[] sizes) {
        int[] count = new int[n + 1];
        for (int s : sizes) count[s]++;
        boolean[] ok = new boolean[n + 1];
        ok[0] = true;
        for (int s = 1; s <= n; s++) {
            if (count[s] == 0) continue;
            int[] used = new int[n + 1];
            for (int sum = s; sum <= n; sum++) {
                if (!ok[sum] && ok[sum - s] && used[sum - s] < count[s]) {
                    ok[sum] = true;
                    used[sum] = used[sum - s] + 1;
                }
            }
        }
        return bits(ok);
    }

    static boolean tooSlow(int n, int groups) {
        return has("choose") && groups > 18 || has("addGroup") && (long) n * groups > 5_000_000;
    }

    /** Groups in the graph of the wishes, by renaming (for small n). */
    static int groupCount(int n, int[][] wishes) {
        int[] name = new int[n + 1];
        for (int i = 1; i <= n; i++) name[i] = i;
        int groups = n;
        for (int[] w : wishes) {
            int a = name[w[0]], b = name[w[1]];
            if (a == b) continue;
            for (int i = 1; i <= n; i++) if (name[i] == b) name[i] = a;
            groups--;
        }
        return groups;
    }

    static void small(int n, int[][] wishes) throws Exception {
        validate(n, wishes);
        if (tooSlow(n, groupCount(n, wishes))) return;
        String in = text(new int[] {n, wishes.length}, wishes);
        same(brute(n, wishes), run(in), "input " + in.replace('\n', '/'));
    }

    static void example(int n, String wishes, String output) throws Exception {
        int[][] w = rows(wishes);
        if (!brute(n, w).equals(output)) throw new IllegalStateException("the test expects a wrong output: " + output);
        small(n, w);
    }

    /** Children get random numbers. Each group is a random tree plus extra wishes inside of it. */
    static void bySizes(int[] sizes, int extra, long seed) throws Exception {
        int n = 0;
        for (int s : sizes) n += s;
        if (tooSlow(n, sizes.length)) return;
        Random rnd = new Random(seed);
        int[] child = new int[n];
        for (int i = 0; i < n; i++) {
            int j = rnd.nextInt(i + 1);
            child[i] = child[j];
            child[j] = i + 1;
        }
        List<int[]> wishes = new ArrayList<>();
        int start = 0;
        for (int s : sizes) {
            for (int i = 1; i < s; i++) wishes.add(new int[] {child[start + i], child[start + rnd.nextInt(i)]});
            for (int i = 0; i < extra; i++) wishes.add(new int[] {child[start + rnd.nextInt(s)], child[start + rnd.nextInt(s)]});
            start += s;
        }
        int[][] w = wishes.toArray(new int[0][]);
        validate(n, w);
        same(expected(n, sizes), run(text(new int[] {n, w.length}, w)), sizes.length + " groups, n = " + n);
    }

    public static void main(String[] args) throws Exception {
        refused(() -> small(0, new int[0][]));
        refused(() -> small(100_001, new int[0][]));
        refused(() -> small(3, rows("1 4")));
        refused(() -> small(3, rows("0 1")));
        refused(() -> example(5, "1 2, 2 3, 1 5", "10001"));

        // Examples and edge cases on the page
        example(5, "1 2, 2 3, 1 5", "10011");
        example(10, "1 5, 5 8, 2 3, 3 9, 4 7, 10 7", "1011011011");
        example(1, "", "1");
        example(4, "", "1111");
        example(4, "1 2, 2 3, 3 4", "0001");
        example(3, "2 2, 1 3, 3 1", "111");
        example(6, "1 2, 3 4, 5 6", "010101");
        example(4, "1 2, 3 4", "0101");
        example(2, "", "11");
        // Official CSES tests stored with the site
        example(10, "", "1111111111");
        example(10, "9 10, 5 6, 3 4, 1 2, 7 8", "0101010101");
        example(10, "7 8, 1 2, 8 9, 5 6, 3 4, 4 5, 2 3, 6 7, 9 10", "0000000001");
        example(10, "2 3, 4 5, 9 10, 1 2, 3 4, 7 8, 6 7", "0110101101");
        example(10, "7 8, 3 4, 4 5, 1 2, 6 7, 8 9", "1111111111");
        example(10, "1 2, 3 4, 5 6, 6 7, 8 9, 9 10", "0111111101");

        Random rnd = new Random(31);
        for (int t = 0; t < 600; t++) {
            int n = 1 + rnd.nextInt(t < 550 ? 10 : 14);
            int[][] w = new int[rnd.nextInt(n + 2)][];
            for (int i = 0; i < w.length; i++) w[i] = new int[] {1 + rnd.nextInt(n), 1 + rnd.nextInt(n)};
            small(n, w);
        }
        for (int t = 0; t < 150; t++) {
            int[] sizes = new int[1 + rnd.nextInt(t % 2 == 0 ? 15 : 60)];
            int kinds = 1 + rnd.nextInt(4), step = 1 + rnd.nextInt(30);
            for (int i = 0; i < sizes.length; i++) sizes[i] = step * (1 + rnd.nextInt(kinds)) + rnd.nextInt(2);
            bySizes(sizes, rnd.nextInt(2), t);
        }
        // The edges of a 64-bit word
        for (int s : new int[] {63, 64, 65, 127, 128, 129}) {
            bySizes(new int[] {s}, 0, s);
            bySizes(new int[] {s, 1}, 0, s);
            bySizes(new int[] {s, s, 3}, 0, s);
            bySizes(new int[] {s, 64, 64, 64, 5}, 0, s);
        }
        // The largest inputs: single children, one group, pairs, and as many items as possible after carrying
        int[] ones = new int[100_000], pairs = new int[50_000];
        java.util.Arrays.fill(ones, 1);
        java.util.Arrays.fill(pairs, 2);
        bySizes(ones, 1, 1);
        bySizes(new int[] {100_000}, 0, 2);
        bySizes(pairs, 1, 3);
        List<Integer> two = new ArrayList<>();
        int left = 100_000;
        for (int s = 1; 2 * s <= left; s++) {
            two.add(s);
            two.add(s);
            left -= 2 * s;
        }
        two.add(left);
        bySizes(two.stream().mapToInt(Integer::intValue).toArray(), 0, 4);
        bySizes(new int[] {33_333, 33_333, 33_333, 1}, 0, 5);
        bySizes(new int[] {49_999, 50_001}, 0, 6);
        System.out.println("PASS " + cases + " cases");
    }
}
