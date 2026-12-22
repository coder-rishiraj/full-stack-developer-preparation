import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Nested Ranges Count page (run by `npm run problems:verify`).
 * Small inputs are compared with a check of all pairs written straight from the definition. For large
 * random inputs, 60 ranges are compared with all others, and shapes with a known answer are checked in full.
 * The check of all pairs (method "holds") gets at most 4000 ranges. The sorted list with insertion (method
 * "insert") gets 100,000 random ranges, and 40,000 in the shape that makes it move the most numbers. The other
 * programs get 200,000.
 */
class Tests {
    static final int MAX_N = 200_000, MAX = 1_000_000_000;
    static int cases = 0;
    static int most = MAX_N;                     // largest n for the program under test
    static int onionSize = MAX_N;                // the onion makes the sorted list move the most numbers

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

    static void requireValid(int[][] ranges) {
        boolean ok = ranges.length >= 1 && ranges.length <= MAX_N;
        Set<Long> seen = new HashSet<>();
        for (int[] r : ranges) {
            ok &= r.length == 2 && 1 <= r[0] && r[0] < r[1] && r[1] <= MAX;
            ok &= seen.add((long) r[0] << 32 | r[1]);        // no range twice
        }
        if (!ok) throw new IllegalStateException("bad test case with " + ranges.length + " ranges");
    }

    static void refuse(int[][] ranges) {
        try {
            requireValid(ranges);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(ranges));
    }

    /** {what range i holds, what holds range i}, from the definition. */
    static int[] byDefinition(int[][] ranges, int i) {
        int in = 0, around = 0;
        for (int j = 0; j < ranges.length; j++) {
            if (j == i) continue;
            if (ranges[i][0] <= ranges[j][0] && ranges[j][1] <= ranges[i][1]) in++;
            if (ranges[j][0] <= ranges[i][0] && ranges[i][1] <= ranges[j][1]) around++;
        }
        return new int[] {in, around};
    }

    /** Runs the program and returns its two lines as numbers. */
    static int[][] answer(int[][] ranges) throws Exception {
        requireValid(ranges);
        int n = ranges.length;
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int[] r : ranges) in.append(r[0]).append(' ').append(r[1]).append('\n');
        String[] lines = run(in.toString()).split("\n");
        if (lines.length != 2) throw new AssertionError("expected 2 lines, got " + lines.length);
        int[][] got = new int[2][n];
        for (int line = 0; line < 2; line++) {
            StringTokenizer st = new StringTokenizer(lines[line]);
            if (st.countTokens() != n) throw new AssertionError("line " + line + " has " + st.countTokens() + " numbers, not " + n);
            for (int i = 0; i < n; i++) got[line][i] = Integer.parseInt(st.nextToken());
        }
        cases++;
        return got;
    }

    static void compare(int[][] ranges, int i, int[] want, int[][] got) {
        if (got[0][i] == want[0] && got[1][i] == want[1]) return;
        String where = ranges.length > 12 ? ranges.length + " ranges" : Arrays.deepToString(ranges);
        throw new AssertionError(where + ", range " + i + ": expected " + want[0] + " and " + want[1]
                + " but got " + got[0][i] + " and " + got[1][i]);
    }

    /** Every range against all others. */
    static void check(int[][] ranges) throws Exception {
        int[][] got = answer(ranges);
        for (int i = 0; i < ranges.length; i++) compare(ranges, i, byDefinition(ranges, i), got);
    }

    /** The numbers shown on the page. */
    static void expect(int[][] ranges, int[] first, int[] second) throws Exception {
        int[][] got = answer(ranges);
        for (int i = 0; i < ranges.length; i++) {
            int[] want = {first[i], second[i]};
            if (!Arrays.equals(want, byDefinition(ranges, i))) throw new IllegalStateException("the page's numbers are wrong");
            compare(ranges, i, want, got);
        }
    }

    static int[] list(int... values) {
        return values;
    }

    static int[][] random(Random random, int n, int max) {
        Set<Long> seen = new HashSet<>();
        int[][] ranges = new int[n][];
        for (int i = 0; i < n; ) {
            int a = 1 + random.nextInt(max), b = 1 + random.nextInt(max);
            if (a == b || !seen.add((long) Math.min(a, b) << 32 | Math.max(a, b))) continue;
            ranges[i++] = new int[] {Math.min(a, b), Math.max(a, b)};
        }
        return ranges;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("holds")) most = onionSize = 4000;
            if (m.getName().equals("insert")) {
                most = 100_000;
                onionSize = 40_000;
            }
        }
        refuse(new int[][] {});
        refuse(new int[][] {{5, 5}});
        refuse(new int[][] {{0, 5}});
        refuse(new int[][] {{1, MAX + 1}});
        refuse(new int[][] {{1, 2}, {3, 4}, {1, 2}});

        // Examples, dry run, edge cases, traces and mistakes on the page
        expect(new int[][] {{1, 6}, {2, 4}, {4, 8}, {3, 6}}, list(2, 0, 0, 0), list(0, 1, 0, 1));
        expect(new int[][] {{2, 9}, {1, 5}, {2, 7}, {4, 7}, {3, 5}, {4, 6}}, list(4, 1, 3, 1, 0, 0), list(0, 0, 1, 2, 3, 3));
        expect(new int[][] {{3, 8}}, list(0), list(0));
        expect(new int[][] {{1, 4}, {1, 6}, {1, 5}}, list(0, 2, 1), list(2, 0, 1));
        expect(new int[][] {{3, 6}, {1, 6}, {2, 6}}, list(0, 2, 1), list(2, 0, 1));
        expect(new int[][] {{1, 3}, {2, 4}, {3, 5}}, list(0, 0, 0), list(0, 0, 0));
        expect(new int[][] {{2, 8}, {3, 7}, {1, 9}, {4, 6}}, list(2, 1, 3, 0), list(1, 2, 0, 3));
        expect(new int[][] {{1, MAX}, {MAX - 1, MAX}, {1, 2}}, list(2, 0, 0), list(0, 1, 1));

        Random random = new Random(2169);
        for (int t = 0; t < 1500; t++) {
            int max = 3 + random.nextInt(9);
            check(random(random, 1 + random.nextInt(Math.min(10, max * (max - 1) / 2)), max));
        }
        for (int t = 0; t < 40; t++) check(random(random, 200, t % 2 == 0 ? 40 : MAX));

        // Shapes with a known answer: stairs (nothing nested), an onion, one common left end, one common right end
        int n = onionSize;
        int[][] stairs = new int[n][], onion = new int[n][], sameLeft = new int[n][], sameRight = new int[n][];
        for (int i = 0; i < n; i++) {
            stairs[i] = new int[] {i + 1, n + 1 + i};
            onion[i] = new int[] {n - i, MAX - n + 1 + i};
            sameLeft[i] = new int[] {1, i + 2};
            sameRight[i] = new int[] {i + 1, MAX};
        }
        int[][] got = answer(stairs);
        for (int i = 0; i < n; i++) compare(stairs, i, list(0, 0), got);
        got = answer(onion);
        for (int i = 0; i < n; i++) compare(onion, i, list(i, n - 1 - i), got);
        got = answer(sameLeft);
        for (int i = 0; i < n; i++) compare(sameLeft, i, list(i, n - 1 - i), got);
        got = answer(sameRight);
        for (int i = 0; i < n; i++) compare(sameRight, i, list(n - 1 - i, i), got);
        large(random, MAX);
        large(random, 1000);
        System.out.println("PASS " + cases + " cases");
    }

    static void large(Random random, int max) throws Exception {
        int[][] ranges = random(random, most, max);
        int[][] got = answer(ranges);
        for (int t = 0; t < 60; t++) {
            int i = random.nextInt(most);
            compare(ranges, i, byDefinition(ranges, i), got);
        }
    }
}
