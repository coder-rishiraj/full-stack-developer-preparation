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
 * Tests for every "public class Main" on the CSES Longest Common Subsequence page (run by `npm run problems:verify`).
 * Any longest common subsequence is accepted: the checker tests the length and that the printed values appear
 * from left to right in both arrays. The expected length comes from a different method than the page uses:
 * the smallest end in b for each length. For small arrays that method is checked against all selections.
 * Slow rungs: the list of all selections (method "appearsIn") only gets n up to 16, and the plain recursion
 * (method "longest") only gets n + m up to 20.
 */
class Tests {
    static int cases = 0;
    static int maxFirst = 1000, maxSum = 2000;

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

    /** end[k] = the shortest part of b (from its start) that has a common subsequence of length k with a. */
    static int byEnds(int[] a, int[] b) {
        int none = b.length + 1;
        int[] end = new int[Math.min(a.length, b.length) + 1];
        Arrays.fill(end, none);
        end[0] = 0;
        for (int value : a) {
            for (int k = end.length - 1; k >= 1; k--) {
                if (end[k - 1] == none) continue;
                int p = end[k - 1];
                while (p < b.length && b[p] != value) p++;
                if (p < b.length) end[k] = Math.min(end[k], p + 1);
            }
        }
        int k = end.length - 1;
        while (end[k] == none) k--;
        return k;
    }

    static int allSelections(int[] a, int[] b) {
        int best = 0;
        for (int mask = 0; mask < 1 << a.length; mask++) {
            int at = 0, size = Integer.bitCount(mask);
            boolean ok = true;
            for (int i = 0; i < a.length && ok; i++) {
                if ((mask >> i & 1) == 0) continue;
                while (at < b.length && b[at] != a[i]) at++;
                ok = at < b.length;
                at++;
            }
            if (ok) best = Math.max(best, size);
        }
        return best;
    }

    static boolean isSubsequence(int[] part, int[] of) {
        int found = 0;
        for (int v : of) if (found < part.length && part[found] == v) found++;
        return found == part.length;
    }

    /** Null if the output is right, otherwise the reason. */
    static String judge(String output, int[] a, int[] b, int want) {
        StringTokenizer tokens = new StringTokenizer(output);
        if (!tokens.hasMoreTokens()) return "no output";
        int length = Integer.parseInt(tokens.nextToken());
        if (length != want) return "expected length " + want + " but got " + length;
        if (tokens.countTokens() != length) return "the number of printed values is not the length";
        int[] part = new int[length];
        for (int i = 0; i < length; i++) part[i] = Integer.parseInt(tokens.nextToken());
        if (!isSubsequence(part, a)) return "not a subsequence of a: " + Arrays.toString(part);
        if (!isSubsequence(part, b)) return "not a subsequence of b: " + Arrays.toString(part);
        return null;
    }

    static void check(int[] a, int[] b) throws Exception {
        boolean ok = a.length >= 1 && a.length <= 1000 && b.length >= 1 && b.length <= 1000;
        for (int[] row : new int[][] {a, b}) for (int v : row) ok &= v >= 1 && v <= 1_000_000_000;
        if (!ok) throw new IllegalStateException("invalid case");
        if (a.length > maxFirst || a.length + b.length > maxSum) return;

        int want = byEnds(a, b);
        if (a.length <= 10 && allSelections(a, b) != want) throw new IllegalStateException("the references disagree");
        StringBuilder in = new StringBuilder().append(a.length).append(' ').append(b.length).append('\n');
        for (int[] row : new int[][] {a, b}) {
            for (int v : row) in.append(v).append(' ');
            in.setCharAt(in.length() - 1, '\n');
        }
        String problem = judge(run(in.toString()), a, b, want);
        if (problem != null) {
            String shown = a.length + b.length > 40 ? "n = " + a.length + ", m = " + b.length
                    : Arrays.toString(a) + " " + Arrays.toString(b);
            throw new AssertionError(shown + ": " + problem);
        }
        cases++;
    }

    static void expect(int want, int[] a, int[] b) throws Exception {
        if (byEnds(a, b) != want) throw new IllegalStateException("bad expected value " + want);
        check(a, b);
    }

    static void refuse(int[] a, int[] b) throws Exception {
        try {
            check(a, b);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] of(int... values) {
        return values;
    }

    static int[] row(Random random, int n, int max) {
        return random.ints(n, 1, max + 1).toArray();
    }

    static int[] count(int from, int step, int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = from + i * step;
        return a;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("appearsIn")) maxFirst = 16;
            if (m.getName().equals("longest")) maxSum = 20;
        }
        refuse(of(), of(1));
        refuse(of(1), of());
        refuse(of(0), of(1));
        refuse(of(1), of(1_000_000_001));
        refuse(new int[1001], of(1));
        if (judge("2\n1 2\n", of(1, 2), of(2, 1), 1) == null || judge("1\n3\n", of(1, 2), of(2, 1), 1) == null
                || judge("2\n2 1\n", of(1, 2, 3), of(1, 2), 2) == null || judge("1\n1 2\n", of(1, 2), of(2, 1), 1) == null) {
            throw new IllegalStateException("the checker accepts a wrong output");
        }

        expect(3, of(3, 1, 3, 2, 7, 4, 8, 2), of(6, 5, 1, 2, 3, 4)); // the CSES example
        expect(2, of(1, 2, 3), of(1, 3, 2));                // Example 2 and the dry runs
        expect(0, of(1), of(2));                            // nothing in common
        expect(0, of(1, 2, 3), of(4, 5));
        expect(1, of(1), of(1));
        expect(4, of(5, 6, 7, 8), of(5, 6, 7, 8));          // equal arrays
        expect(1, of(1, 2, 3, 4), of(4, 3, 2, 1));          // opposite order
        expect(2, of(7, 7, 7), of(7, 7));                   // equal values
        expect(1, of(1_000_000_000), of(1, 1_000_000_000));
        expect(2, of(1000, 1000, 5), of(1000, 9, 1000));    // values outside the small Integer cache
        expect(2, of(3, 1, 2), of(1, 2, 3));                // taking the first common value fails

        Random random = new Random(3403);
        for (int t = 0; t < 500; t++) {
            int max = 1 + random.nextInt(6);
            check(row(random, 1 + random.nextInt(10), max), row(random, 1 + random.nextInt(10), max));
        }
        for (int t = 0; t < 40; t++) {
            int max = 1 + random.nextInt(60);
            check(row(random, 1 + random.nextInt(120), max), row(random, 1 + random.nextInt(120), max));
        }
        int[] ones = new int[1000];
        Arrays.fill(ones, 1);
        expect(1000, ones, ones);
        expect(1, count(1, 1, 1000), count(1000, -1, 1000));
        expect(0, count(1, 1, 1000), count(1_000_000_000, -1, 1000));       // the deepest recursion
        expect(1, of(1), ones);
        expect(1, ones, of(1));
        check(row(random, 1000, 4), row(random, 1000, 4));
        check(row(random, 1000, 1_000_000_000), row(random, 1000, 1_000_000_000));
        System.out.println("PASS " + cases + " cases");
    }
}
