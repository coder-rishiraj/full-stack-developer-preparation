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
 * Tests for every "public class Main" on the Towers page (run by `npm run problems:verify`).
 * The largest inputs have n = 2 * 10^5. Two rungs are too slow for them: trying every placement
 * (method "tryAll") gets n up to 9, and the scan over all tops (method "scanTops") gets n up to
 * 20,000. Cases above a rung's size are skipped for it.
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
        return buf.toString("US-ASCII");
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static int[] numbers(String text) {
        StringTokenizer st = new StringTokenizer(text);
        int[] a = new int[st.countTokens()];
        for (int i = 0; i < a.length; i++) a[i] = Integer.parseInt(st.nextToken());
        return a;
    }

    static String line(int[] a) {
        StringBuilder sb = new StringBuilder();
        for (int v : a) sb.append(v).append(' ');
        return sb.append('\n').toString();
    }

    static void inRange(String what, long v, long lo, long hi) {
        if (v < lo || v > hi) throw new IllegalStateException("bad test case: " + what + " = " + v);
    }

    interface Case {
        void run() throws Exception;
    }

    /** The guard must refuse this case before the program sees it. */
    static void refused(Case bad) throws Exception {
        int before = cases;
        try {
            bad.run();
        } catch (IllegalStateException e) {
            cases = before;
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    static int[] range(int from, int to) {
        int step = from <= to ? 1 : -1;
        int[] a = new int[Math.abs(to - from) + 1];
        for (int i = 0; i < a.length; i++) a[i] = from + step * i;
        return a;
    }

    static int[] filled(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    static int most;                                 // the largest n this program gets

    /** Tiny inputs: every way to split the cubes into groups that shrink from bottom to top. */
    static int everySplit(int[] cube, int i, int[] top, int groups) {
        if (i == cube.length) return groups;
        int best = Integer.MAX_VALUE;
        for (int g = 0; g <= groups; g++) {
            if (g < groups && cube[i] >= top[g]) continue;
            int[] next = top.clone();
            next[g] = cube[i];
            best = Math.min(best, everySplit(cube, i + 1, next, Math.max(groups, g + 1)));
        }
        return best;
    }

    /** All sizes: the longest non-decreasing subsequence, with a Fenwick tree of maximums over the values. */
    static int longestNonDecreasing(int[] cube) {
        int[] sorted = cube.clone();
        Arrays.sort(sorted);
        int[] tree = new int[cube.length + 1];
        int longest = 0;
        for (int c : cube) {
            int rank = 0;                            // how many cubes are <= c
            for (int step = 1 << 18; step > 0; step >>= 1) {
                if (rank + step <= sorted.length && sorted[rank + step - 1] <= c) rank += step;
            }
            int length = 1;
            for (int r = rank; r > 0; r -= r & -r) length = Math.max(length, tree[r] + 1);
            for (int r = rank; r < tree.length; r += r & -r) tree[r] = Math.max(tree[r], length);
            longest = Math.max(longest, length);
        }
        return longest;
    }

    static void check(int[] cube) throws Exception {
        inRange("n", cube.length, 1, 200_000);
        for (int k : cube) inRange("k", k, 1, 1_000_000_000);
        if (cube.length > most) return;
        int want = longestNonDecreasing(cube);
        if (cube.length <= 7 && want != everySplit(cube, 0, new int[cube.length], 0)) {
            throw new IllegalStateException("the two references disagree on " + line(cube));
        }
        String got = run(cube.length + "\n" + line(cube)).trim();
        if (!got.equals(String.valueOf(want))) {
            throw new AssertionError((cube.length > 50 ? "n = " + cube.length : line(cube)) + ": want " + want + ", got " + got);
        }
        cases++;
    }

    static void expect(String cubes, int output) throws Exception {
        if (longestNonDecreasing(numbers(cubes)) != output) {
            throw new IllegalStateException("the expected output in the test is wrong: " + cubes);
        }
        check(numbers(cubes));
    }

    static int[] random(Random rnd, int n, int max) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = 1 + rnd.nextInt(max);
        return a;
    }

    public static void main(String[] args) throws Exception {
        most = has("tryAll") ? 9 : has("scanTops") ? 20_000 : 200_000;
        refused(() -> check(new int[0]));
        refused(() -> check(new int[] {0}));
        refused(() -> check(new int[] {1_000_000_001}));
        refused(() -> check(filled(200_001, 1)));

        // Examples and dry runs
        expect("3 8 2 1 5", 2);
        expect("2 2 1", 2);
        expect("3 8 2 5", 2);
        // Edge cases of section 3 and inputs of section 11
        expect("7", 1);
        expect("4 4 4 4", 4);
        expect("1 2 3 4", 4);
        expect("4 3 2 1", 1);
        expect("1000000000 1000000000", 2);
        expect("1000000000 1", 1);
        expect("3 1 2", 2);
        expect("5 5 3 4", 2);
        // Official small tests
        expect("1 1 1 1 1 1 1 1 1 1", 10);
        expect("10 4 5 9 4 10 2 7 4 6", 4);
        expect("1 2 3 4 5 8 7 1 9 1", 7);
        expect("10 9 8 7 6 10 4 3 2 1", 2);
        expect("2 9 2 4", 3);

        Random rnd = new Random(1);
        for (int i = 0; i < 1500; i++) check(random(rnd, 1 + rnd.nextInt(7), 1 + rnd.nextInt(8)));
        for (int i = 0; i < 100; i++) check(random(rnd, 1 + rnd.nextInt(300), 1 + rnd.nextInt(400)));
        check(range(9, 1));
        for (int n : new int[] {20_000, 200_000}) {
            check(random(rnd, n, 1_000_000_000));
            check(random(rnd, n, 5));
            check(range(1, n));                      // one tower per cube
            check(range(n, 1));                      // one tower
            check(filled(n, 1_000_000_000));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
