import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;
import java.util.TreeSet;

/**
 * Tests for every "public class Main" on the Permutation Subsequence page (run by
 * `npm run problems:verify`). Any longest common subsequence is accepted: the checker looks at
 * the order in both arrays and compares the length with an independent method (patience piles in a
 * TreeSet; on small inputs that length is checked against the textbook table too).
 * Slow rungs get smaller inputs: all subsequences (method "isSubsequence") up to n = 16, the table
 * (method "table") up to n = m = 1,000, the quadratic one ("bestBefore") up to 5,000.
 * The two others get n = m = 200,000 in several orders.
 */
class Tests {
    static int cases = 0;
    static int most = 200_000;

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

    /** where[v] = position of v (from 1), 0 for values that are missing. Throws if p is no permutation. */
    static int[] positions(int[] p, int size) {
        int[] where = new int[size + 1];
        for (int i = 0; i < p.length; i++) {
            if (p[i] < 1 || p[i] > p.length || where[p[i]] != 0) throw new IllegalStateException("bad test case: not a permutation");
            where[p[i]] = i + 1;
        }
        return where;
    }

    static int longest(int[] a, int[] whereB) {
        TreeSet<Integer> tops = new TreeSet<>();
        for (int value : a) {
            if (whereB[value] == 0) continue;
            Integer top = tops.ceiling(whereB[value]);
            if (top != null) tops.remove(top);
            tops.add(whereB[value]);
        }
        return tops.size();
    }

    static int longestByTable(int[] a, int[] b) {
        int[][] t = new int[a.length + 1][b.length + 1];
        for (int i = 1; i <= a.length; i++) {
            for (int j = 1; j <= b.length; j++) {
                t[i][j] = a[i - 1] == b[j - 1] ? t[i - 1][j - 1] + 1 : Math.max(t[i - 1][j], t[i][j - 1]);
            }
        }
        return t[a.length][b.length];
    }

    /** Null if the output is a longest common subsequence, otherwise what is wrong with it. */
    static String problem(int[] a, int[] b, String output) {
        int size = Math.max(a.length, b.length);
        int[] inA = positions(a, size), inB = positions(b, size);
        int want = longest(a, inB);
        if (a.length <= 60 && b.length <= 60 && want != longestByTable(a, b)) throw new IllegalStateException("the two checks disagree");
        if (want < 1) throw new IllegalStateException("the value 1 is in both arrays, so the length is at least 1");
        StringTokenizer t = new StringTokenizer(output);
        int length = Integer.parseInt(t.nextToken());
        if (length != want) return "expected length " + want + ", got " + length;
        if (t.countTokens() != length) return length + " values announced, " + t.countTokens() + " printed";
        int lastA = 0, lastB = 0;
        while (t.hasMoreTokens()) {
            int value = Integer.parseInt(t.nextToken());
            if (value < 1 || value > size || inA[value] == 0 || inB[value] == 0) return value + " is not in both arrays";
            if (inA[value] <= lastA || inB[value] <= lastB) return value + " is out of order";
            lastA = inA[value];
            lastB = inB[value];
        }
        return null;
    }

    static String text(int[] a, int[] b) {
        StringBuilder in = new StringBuilder().append(a.length).append(' ').append(b.length).append('\n');
        for (int value : a) in.append(value).append(' ');
        in.append('\n');
        for (int value : b) in.append(value).append(' ');
        return in.append('\n').toString();
    }

    static void check(int[] a, int[] b) throws Exception {
        if (a.length < 1 || b.length < 1 || a.length > 200_000 || b.length > 200_000) throw new IllegalStateException("bad test case: size");
        positions(a, Math.max(a.length, b.length));
        positions(b, Math.max(a.length, b.length));
        if (Math.max(a.length, b.length) > most) return;
        String wrong = problem(a, b, run(text(a, b)));
        if (wrong != null) throw new AssertionError(wrong + (a.length <= 20 ? " for\n" + text(a, b) : ", n = " + a.length));
        cases++;
    }

    static void rejects(int[] a, int[] b, String output) {
        if (problem(a, b, output) == null) throw new IllegalStateException("the checker accepted a wrong answer: " + output);
    }

    static void refuse(int[] a, int[] b) throws Exception {
        try {
            check(a, b);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] list(int... values) {
        return values;
    }

    static int[] upTo(int n, boolean down) {
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = down ? n - i : i + 1;
        return p;
    }

    static int[] shuffled(int n, int swaps, Random random) {
        int[] p = upTo(n, false);
        for (int s = 0; s < swaps; s++) {
            int i = random.nextInt(n), j = swaps == n ? random.nextInt(s + 1) : Math.min(n - 1, i + random.nextInt(5));
            if (swaps == n) i = s;
            int x = p[i];
            p[i] = p[j];
            p[j] = x;
        }
        return p;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("isSubsequence")) most = 16;
            if (m.getName().equals("table")) most = 1_000;
            if (m.getName().equals("bestBefore")) most = 5_000;
        }
        int[] a = {3, 5, 1, 6, 4, 2}, b = {1, 3, 2, 5, 4};
        rejects(a, b, "2\n3 5\n");
        rejects(a, b, "3\n1 2 4\n");
        rejects(a, b, "3\n3 5 6\n");
        rejects(a, b, "3\n3 5\n");
        rejects(a, b, "4\n3 5 6 4\n");
        refuse(list(1, 1), list(1));
        refuse(list(1, 3), list(1));
        refuse(list(), list(1));

        // Examples, official tests, dry runs, edge cases and traces on the page
        check(list(3, 1, 2, 8, 5, 7, 6, 4), list(6, 5, 1, 2, 3, 4));
        check(a, b);
        check(b, a);
        check(list(1), list(1));
        check(list(14, 2, 3, 10, 8, 9, 1, 19, 4, 15, 5, 17, 13, 16, 7, 11, 6, 12, 18, 20),
                list(15, 16, 11, 17, 9, 14, 7, 5, 19, 6, 3, 4, 8, 2, 18, 12, 1, 10, 20, 13));
        check(list(1, 2, 3), list(3, 1, 2));
        check(list(1, 2, 3, 4), list(4, 3, 2, 1));
        check(list(2, 4, 1, 3), list(2, 4, 1, 3));
        check(list(1), list(4, 2, 1, 3));
        check(list(4, 2, 1, 3), list(1));

        Random random = new Random(19);
        for (int n = 1; n <= 7; n++) {
            for (int m = 1; m <= 7; m++) {
                for (int t = 0; t < 20; t++) check(shuffled(n, n, random), shuffled(m, m, random));
            }
        }
        for (int t = 0; t < 30; t++) check(shuffled(12, 12, random), shuffled(1 + random.nextInt(16), 0, random));
        for (int n : new int[] {60, 1_000, 5_000, 200_000}) {
            check(shuffled(n, n, random), shuffled(n, n, random));
            check(shuffled(n, n / 2, random), upTo(n, false));      // nearly sorted: a long answer
            check(upTo(n, false), upTo(n, false));                  // the whole array
            check(upTo(n, true), upTo(n, false));                   // one element
            check(shuffled(n, n, random), shuffled(n / 3, n / 3, random));
            check(list(1), shuffled(n, n, random));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
