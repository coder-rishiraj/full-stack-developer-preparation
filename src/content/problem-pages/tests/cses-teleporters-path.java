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

/**
 * Tests for every "public class Main" on the Teleporters Path page (run by `npm run problems:verify`).
 * Any valid path is accepted: it is replayed on the input, jump by jump. Whether a path exists comes from a
 * table over all sets of teleporters (small inputs) or from the way the input was built.
 * Slow rungs: the backtracking (a method "extend") gets at most 19 teleporters, and only the random inputs with
 * at most 10; the program that searches before each jump (a method "inReach") gets at most 2,000.
 */
class Tests {
    static int cases = 0;
    static int jumpLimit = Integer.MAX_VALUE;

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

    static Set<Long> pairs(int[] ends) {
        Set<Long> all = new HashSet<>();
        for (int i = 0; i < ends.length; i += 2) all.add(ends[i] * 1_000_000L + ends[i + 1]);
        return all;
    }

    /** Refuses input that the statement does not allow. */
    static void valid(int n, int[] ends) {
        if (n < 2 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (ends.length % 2 != 0 || ends.length < 2 || ends.length > 400_000) throw new IllegalStateException("bad m");
        for (int v : ends) if (v < 1 || v > n) throw new IllegalStateException("bad level: " + v);
        if (pairs(ends).size() != ends.length / 2) throw new IllegalStateException("a teleporter appears twice");
    }

    /** at[set] = the levels where a player from level 1 can stand after using exactly this set of teleporters. */
    static boolean solvable(int n, int[] ends) {
        int m = ends.length / 2;
        long[] at = new long[1 << m];
        at[0] = 1L << 1;
        for (int set = 0; set < 1 << m; set++) {
            for (int t = 0; t < m; t++) {
                if ((set >> t & 1) == 0 && (at[set] >> ends[2 * t] & 1) != 0) at[set | 1 << t] |= 1L << ends[2 * t + 1];
            }
        }
        return (at[(1 << m) - 1] >> n & 1) != 0;
    }

    static String wrong(int n, int[] ends, String[] got) {
        int m = ends.length / 2;
        if (got.length != m + 1) return got.length + " levels instead of " + (m + 1);
        if (!got[0].equals("1") || !got[m].equals("" + n)) return "the path does not lead from 1 to n";
        Set<Long> left = pairs(ends);
        for (int i = 0; i < m; i++) {
            if (!left.remove(Integer.parseInt(got[i]) * 1_000_000L + Integer.parseInt(got[i + 1]))) {
                return "no unused teleporter from " + got[i] + " to " + got[i + 1];
            }
        }
        return null;
    }

    static void expect(boolean possible, int n, int... ends) throws Exception {
        valid(n, ends);
        int m = ends.length / 2;
        if (m <= 19 && n < 63 && solvable(n, ends) != possible) throw new IllegalStateException("bad expected value");
        if (m > jumpLimit) return;
        StringBuilder text = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String[] got = run(text.toString()).trim().split("\\s+");
        String problem;
        if (possible) problem = wrong(n, ends, got);
        else problem = got.length == 1 && got[0].equals("IMPOSSIBLE") ? null : "IMPOSSIBLE expected";
        if (problem != null) {
            String shown = m <= 30 ? Arrays.toString(ends) + " " + String.join(" ", got) : "m = " + m;
            throw new AssertionError("n = " + n + ", " + shown + ": " + problem);
        }
        cases++;
    }

    static void refuse(boolean possible, int n, int... ends) throws Exception {
        try {
            expect(possible, n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    /** The teleporters of a random walk from 1 to n with m different jumps, shuffled. Between, it uses the levels 1..levels and n. */
    static int[] walk(int n, int m, int levels, Random r) {
        while (true) {
            int[] ends = new int[2 * m];
            Set<Long> used = new HashSet<>();
            int u = 1, done = 0;
            for (int tries = 0; done < m && tries < 100; tries++) {
                int v = done == m - 1 ? n : r.nextInt(2 * levels) == 0 ? n : 1 + r.nextInt(levels);
                if (!used.add(u * 1_000_000L + v)) continue;
                ends[2 * done] = u;
                ends[2 * done++ + 1] = v;
                u = v;
                tries = 0;
            }
            if (done < m) continue;
            for (int i = m - 1; i > 0; i--) {
                int j = r.nextInt(i + 1);
                for (int k = 0; k < 2; k++) {
                    int t = ends[2 * i + k];
                    ends[2 * i + k] = ends[2 * j + k];
                    ends[2 * j + k] = t;
                }
            }
            return ends;
        }
    }

    static int[] line(int n) {
        int[] ends = new int[2 * n - 2];
        for (int u = 1; u < n; u++) {
            ends[2 * u - 2] = u;
            ends[2 * u - 1] = u + 1;
        }
        return ends;
    }

    static int[] join(int[] a, int... b) {
        int[] all = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, all, a.length, b.length);
        return all;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("extend")) jumpLimit = 19;
            if (m.getName().equals("inReach")) jumpLimit = 2_000;
        }
        refuse(true, 1, 1, 1);
        refuse(false, 2);
        refuse(true, 2, 1, 2, 1, 2);
        refuse(false, 2, 1, 3);
        refuse(false, 2, 1, 2);                             // wrong expected value
        refuse(true, 2, 1, 2, 2, 1);
        if (wrong(3, new int[] {1, 2, 2, 1, 1, 3}, "1 3 1 3".split(" ")) == null) throw new AssertionError("bad path accepted");

        // Examples, dry runs, edge cases
        expect(true, 5, 1, 2, 1, 3, 2, 4, 2, 5, 3, 1, 4, 2);
        expect(true, 3, 1, 2, 2, 3, 3, 1, 1, 3);
        expect(false, 4, 1, 4, 2, 3, 3, 2);
        expect(true, 2, 1, 2);
        expect(false, 2, 2, 1);
        expect(false, 2, 1, 1);
        expect(true, 2, 1, 1, 1, 2);
        expect(true, 2, 1, 2, 2, 2);
        expect(false, 3, 1, 3, 2, 2);
        expect(true, 5, 1, 5);
        expect(true, 3, 1, 3, 1, 2, 2, 1, 2, 3, 3, 2);
        // The official CSES tests stored with this site
        expect(true, 10, 3, 10, 1, 10, 1, 3, 5, 4, 3, 5, 9, 6, 1, 2, 7, 8, 7, 1, 6, 7, 2, 7, 4, 3, 10, 7, 8, 9, 7, 5, 5, 1, 9, 3, 3, 9);
        expect(true, 10, 7, 3, 3, 5, 1, 5, 5, 9, 8, 6, 3, 8, 10, 7, 7, 10, 6, 8, 3, 4, 9, 6, 7, 1, 5, 7, 1, 3, 6, 7, 1, 10, 4, 1, 8, 3);
        expect(false, 10, 10, 8, 9, 8, 1, 6, 6, 2, 1, 9, 1, 10, 1, 8, 6, 5, 3, 5, 2, 1, 8, 10, 3, 6, 6, 1, 8, 1, 2, 9, 5, 2, 5, 6, 8, 6, 9, 3);
        expect(false, 3, 1, 2);
        expect(false, 2, 1, 2, 2, 1);
        expect(false, 4, 1, 4, 2, 3, 3, 2);
        expect(false, 4, 1, 2, 1, 3, 2, 4, 3, 4);
        expect(false, 5, 1, 5, 5, 2, 2, 3, 3, 4);
        expect(false, 4, 1, 4, 1, 3, 1, 2, 3, 2);
        expect(true, 3, 1, 2, 2, 3, 3, 1, 1, 3);
        expect(false, 4, 2, 3, 3, 4, 1, 2, 3, 2, 2, 4);
        expect(true, 3, 1, 2, 2, 3);

        Random r = new Random(1693);
        for (int t = 0; t < 2000; t++) {
            int n = 2 + r.nextInt(3), m = 1 + r.nextInt(Math.min(n * n, 9));
            int[] ends = new int[2 * m];
            Set<Long> used = new HashSet<>();
            for (int i = 0; i < m; ) {
                int a = 1 + r.nextInt(n), b = 1 + r.nextInt(n);
                if (!used.add(a * 1_000_000L + b)) continue;
                ends[2 * i] = a;
                ends[2 * i++ + 1] = b;
            }
            expect(solvable(n, ends), n, ends);
        }
        for (int t = 0; t < 1000; t++) {
            int n = 4 + r.nextInt(4);
            expect(true, n, walk(n, 1 + r.nextInt(10), n, r));
        }
        for (int t = 0; t < 200; t++) {                     // balanced, but with a part that is out of reach
            expect(false, 9, join(walk(9, 1 + r.nextInt(6), 6, r), 7, 8, 8, 7));
        }
        expect(true, 200, walk(200, 2_000, 200, r));
        expect(true, 1_500, line(1_500));
        // The largest inputs
        int n = 100_000, m = 200_000;
        expect(true, n, line(n));
        expect(true, n, walk(n, m, n, r));
        expect(true, n, walk(n, m, 1_000, r));
        expect(false, n, join(walk(n, m - 2, n - 3, r), n - 2, n - 1, n - 1, n - 2));
        int size = 447, at = 0;                             // all pairs of 447 levels, without the one from n to 1
        int[] full = new int[2 * size * size - 2];
        for (int a = 1; a <= size; a++) {
            for (int b = 1; b <= size; b++) {
                if (a == size && b == 1) continue;
                full[at++] = a;
                full[at++] = b;
            }
        }
        expect(true, size, full);
        System.out.println("PASS " + cases + " cases");
    }
}
