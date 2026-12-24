import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Lines and Queries I page (run by `npm run problems:verify`).
 * The reference is the definition: for a question at x, look at every line added before it. In large inputs this is
 * done for about 400 questions spread over the input; for the others only the number of answers is checked.
 * Slow rungs: programs with a method "tryAll" only get inputs with at most 100 million pairs of line and
 * question; programs with a method "writeLine" only get inputs with at most 60 million line places in one input.
 * All other programs get everything, also n = 200,000 with the longest walks through the tree.
 */
class Tests {
    static final int MAX = 1_000_000_000, LAST = 100_000;
    static int cases = 0;
    static long mostPairs = Long.MAX_VALUE, mostPlaces = Long.MAX_VALUE;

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

    static boolean has(String... helpers) {
        for (Method m : Main.class.getDeclaredMethods()) if (Arrays.asList(helpers).contains(m.getName())) return true;
        return false;
    }

    static void check(int[][] queries) throws Exception {
        check(queries, (String[]) null);
    }

    static void check(int[][] queries, String... expected) throws Exception {
        int n = queries.length;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad size: " + n);
        if (queries[0][0] != 1) throw new IllegalStateException("the first query must add a line");
        StringBuilder in = new StringBuilder().append(n).append('\n');
        long pairs = 0, places = 0;
        int lines = 0, questions = 0;
        for (int[] g : queries) {
            boolean good = g[0] == 1 && g.length == 3 && Math.abs((long) g[1]) <= MAX && Math.abs((long) g[2]) <= MAX
                    || g[0] == 2 && g.length == 2 && 0 <= g[1] && g[1] <= LAST;
            if (!good) throw new IllegalStateException("bad query: " + Arrays.toString(g));
            if (g[0] == 1) {
                lines++;
                places += LAST + 1;
            } else {
                questions++;
                pairs += lines;
            }
            for (int i = 0; i < g.length; i++) in.append(g[i]).append(i + 1 < g.length ? ' ' : '\n');
        }
        if (expected != null) {
            if (expected.length != questions) throw new IllegalStateException("wrong number of expected answers");
            for (int i = 0, at = 0; i < n; i++) {
                if (queries[i][0] == 2 && !expected[at++].equals(plain(queries, i))) {
                    throw new IllegalStateException("bad expected answer " + at + ", it is " + plain(queries, i));
                }
            }
        }
        if (pairs > mostPairs || places > mostPlaces) return;
        String printed = run(in.toString()).trim();
        String[] got = printed.isEmpty() ? new String[0] : printed.split("\\s+");
        if (got.length != questions) throw new AssertionError("expected " + questions + " answers, got " + got.length);
        int step = pairs <= 20_000_000 ? 1 : Math.max(1, questions / 400);
        for (int i = 0, at = 0; i < n; i++) {
            if (queries[i][0] != 2) continue;
            if (at % step == 0 || at == questions - 1) {
                String want = plain(queries, i);
                if (!got[at].equals(want)) {
                    throw new AssertionError("answer " + (at + 1) + ": expected " + want + " but got " + got[at]
                            + (n < 30 ? " for\n" + in : ""));
                }
            }
            at++;
        }
        cases++;
    }

    static String plain(int[][] queries, int question) {
        long x = queries[question][1], best = 0;
        boolean found = false;
        for (int i = 0; i < question; i++) {
            int[] g = queries[i];
            if (g[0] != 1) continue;
            long value = g[1] * x + g[2];
            if (!found || value > best) best = value;
            found = true;
        }
        if (!found) throw new IllegalStateException("no line yet");
        return Long.toString(best);
    }

    static void refuse(int[]... queries) throws Exception {
        try {
            check(queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** add: how many of ten queries add a line. Places up to last, values up to most. */
    static int[][] random(Random random, int n, int add, int last, int most) {
        int[][] g = new int[n][];
        for (int i = 0; i < n; i++) {
            g[i] = i == 0 || random.nextInt(10) < add
                    ? new int[] {1, random.nextInt(2 * most + 1) - most, random.nextInt(2 * most + 1) - most}
                    : new int[] {2, random.nextInt(last + 1)};
        }
        return g;
    }

    static final int CURVE = 63_245;

    /** Neighbours t and t + 1 meet at x = t, so each of the lines 0..CURVE - 1 is the highest one somewhere. */
    static int[] tangent(int t) {
        return new int[] {1, t, (int) (MAX - t * (t - 1L) / 2)};
    }

    public static void main(String[] args) throws Exception {
        if (has("tryAll")) mostPairs = 100_000_000;
        if (has("writeLine")) mostPlaces = 60_000_000;
        refuse(new int[] {2, 0});
        refuse(new int[] {1, 0, 0}, new int[] {2, LAST + 1});
        refuse(new int[] {1, 0, 0}, new int[] {2, -1});
        refuse(new int[] {1, MAX + 1, 0});
        refuse(new int[] {1, 0, -MAX - 1});
        refuse(new int[] {1, 0, 0}, new int[] {3, 0});
        refuse();

        // Examples, dry runs and edge cases of the page
        check(new int[][] {{1, 1, 2}, {2, 1}, {2, 3}, {1, 0, 4}, {2, 1}, {2, 3}}, "3", "5", "4", "5");
        check(new int[][] {{1, 0, 4}, {2, 0}, {1, 2, -3}, {2, 6}, {1, -1, 6}, {2, 0}, {1, 1, 2}, {2, 2}, {2, 3}, {2, 5},
                {1, 1, 0}, {2, 7}}, "4", "9", "6", "4", "5", "7", "11");
        check(new int[][] {{1, 5, 7}});
        check(new int[][] {{1, -MAX, -MAX}, {2, 0}, {2, 10}, {2, LAST}}, "-1000000000", "-11000000000", "-100001000000000");
        check(new int[][] {{1, MAX, MAX}, {2, LAST}, {2, 0}}, "100001000000000", "1000000000");
        check(new int[][] {{1, 3, 1}, {1, 3, 5}, {1, 3, 2}, {1, 3, 5}, {2, 0}, {2, 2}}, "5", "11");
        check(new int[][] {{1, 0, 5}, {1, 1, 0}, {1, -1, 10}, {2, 4}, {2, 5}, {2, 6}}, "6", "5", "6");
        check(new int[][] {{1, 1, 0}, {1, 0, LAST - 1}, {2, LAST}, {2, LAST - 1}, {2, LAST - 2}}, "100000", "99999", "99999");
        check(new int[][] {{1, 0, -5}, {2, 3}}, "-5");
        check(new int[][] {{1, -5, -4}, {1, 3, 2}, {2, 0}}, "2");

        Random random = new Random(3429);
        for (int round = 0; round < 250; round++) {
            int last = round % 3 == 0 ? 7 : round % 3 == 1 ? 40 : LAST;
            check(random(random, 1 + random.nextInt(30), 5, last, round % 4 == 0 ? MAX : 12));
        }
        // Every x of a few inputs: ties between neighbours and crossings at every place
        for (int round = 0; round < 40; round++) {
            int[][] g = new int[8 + 61][];
            int shift = round % 2 == 0 ? 0 : LAST - 60;
            for (int i = 0; i < 8; i++) {
                int a = random.nextInt(41) - 20;
                g[i] = new int[] {1, a, random.nextInt(400) - 200 - a * shift};
            }
            for (int x = 0; x <= 60; x++) g[8 + x] = new int[] {2, shift + x};
            check(g);
        }
        check(random(random, 1000, 5, LAST, 1000));
        check(random(random, 1000, 5, LAST, MAX));

        // Largest inputs. Tangents of a curve in rising, falling and mixed order
        for (int add : new int[] {5, 9, 1}) check(random(random, 200_000, add, LAST, MAX));
        for (int kind = 0; kind < 3; kind++) {
            int[][] g = new int[200_000][];
            for (int i = 0; i < g.length; i++) {
                int t = kind == 0 ? i : kind == 1 ? CURVE - 1 - i : (int) (i * 7919L % CURVE);
                g[i] = i < CURVE ? tangent(t) : new int[] {2, (int) (i * 31L % (CURVE + 100))};
            }
            check(g);
        }
        int[][] g = new int[200_000][];
        for (int i = 0; i < g.length; i++) g[i] = i < 100_000 ? new int[] {1, -MAX, -MAX + i} : new int[] {2, LAST};
        check(g);
        System.out.println("PASS " + cases + " cases");
    }
}
