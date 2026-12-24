import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Houses and Schools page (run by `npm run problems:verify`).
 * Small cases are compared with all sets of schools and with the plain definition, large ones with a program that updates
 * group costs house by house and narrows each search by two neighbouring table entries. That program is checked against
 * the definition up to n = 60.
 * Slow rungs: the recursion (method "choose") only gets streets with at most 14 houses, the program that tries all cuts
 * per layer (method "allCuts") only inputs with n * n * k up to 300 million. All others get every input, also
 * n = k = 3000 and the largest values.
 */
class Tests {
    static int cases = 0;
    static int largest = Integer.MAX_VALUE;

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

    static void compare(String input, long want) throws Exception {
        String got = run(input).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("expected " + want + ", got " + got + " for "
                    + (input.length() < 300 ? input : input.substring(0, 300) + " ..."));
        }
        cases++;
    }
    static final int MOST = 1_000_000_000;
    static long mostSteps = Long.MAX_VALUE;

    /** All sets of k houses, for small n. */
    static long everyChoice(int k, int[] c) {
        int n = c.length;
        long best = Long.MAX_VALUE;
        for (int set = 0; set < 1 << n; set++) {
            if (Integer.bitCount(set) != k) continue;
            long total = 0;
            for (int i = 0; i < n; i++) {
                int nearest = n;
                for (int s = 0; s < n; s++) if ((set >> s & 1) == 1) nearest = Math.min(nearest, Math.abs(s - i));
                total += (long) c[i] * nearest;
            }
            best = Math.min(best, total);
        }
        return best;
    }

    /** The last group of houses a..b with every school in it, straight from the definition. */
    static long plain(int k, int[] c) {
        int n = c.length;
        long[][] group = new long[n + 1][n + 1];
        for (int a = 0; a < n; a++) {
            for (int b = a; b < n; b++) {
                long low = Long.MAX_VALUE;
                for (int s = a; s <= b; s++) {
                    long total = 0;
                    for (int i = a; i <= b; i++) total += (long) c[i] * Math.abs(i - s);
                    low = Math.min(low, total);
                }
                group[a][b + 1] = low;
            }
        }
        long[][] best = new long[k + 1][n + 1];
        for (long[] row : best) Arrays.fill(row, Long.MAX_VALUE / 2);
        best[0][0] = 0;
        for (int p = 1; p <= k; p++) {
            for (int i = 1; i <= n; i++) {
                for (int m = 0; m < i; m++) best[p][i] = Math.min(best[p][i], best[p - 1][m] + group[m][i]);
            }
        }
        return best[k][n];
    }

    /**
     * Layers from right to left: the best cut lies between those of two neighbours in the table. The cost of a group is
     * updated house by house while its school moves to the right.
     */
    static long neighbours(int k, int[] c) {
        int n = c.length;
        long[][] group = new long[n][];
        for (int a = 0; a < n; a++) {
            group[a] = new long[n - a + 1];
            long total = 0, left = c[a], right = 0;             // left counts the children up to the school
            int s = a;
            for (int b = a + 1; b < n; b++) {
                total += (long) c[b] * (b - s);
                right += c[b];
                while (right > left) {
                    total += left - right;
                    s++;
                    left += c[s];
                    right -= c[s];
                }
                group[a][b - a + 1] = total;
            }
        }
        long[] best = new long[n + 1];
        int[] cut = new int[n + 2];
        for (int i = 1; i <= n; i++) best[i] = group[0][i];
        for (int p = 2; p <= k; p++) {
            cut[n + 1] = n - 1;
            for (int i = n; i >= p; i--) {                      // best[m] for m < i is still from the layer before
                long low = Long.MAX_VALUE;
                int at = 0;
                for (int m = Math.max(p - 1, cut[i]); m <= Math.min(i - 1, cut[i + 1]); m++) {
                    long total = best[m] + group[m][i - m];
                    if (total < low) {
                        low = total;
                        at = m;
                    }
                }
                best[i] = low;
                cut[i] = at;
            }
        }
        return best[n];
    }

    static void check(int k, int... x) throws Exception {
        int n = x.length;
        if (n < 1 || n > 3000 || k < 1 || k > n) throw new IllegalStateException("bad size: " + n + " " + k);
        for (int v : x) if (v < 1 || v > MOST) throw new IllegalStateException("bad value: " + v);
        if (n > largest || (long) n * n * k > mostSteps) return;
        long want = neighbours(k, x);
        if (n <= 14 && want != everyChoice(k, x)) throw new IllegalStateException("the reference is wrong");
        if (n <= 60 && want != plain(k, x)) throw new IllegalStateException("the reference is wrong");
        StringBuilder in = new StringBuilder().append(n).append(' ').append(k).append('\n');
        for (int v : x) in.append(v).append(' ');
        compare(in.append('\n').toString(), want);
    }

    static void expect(long expected, int k, int... x) throws Exception {
        if (plain(k, x) != expected) throw new IllegalStateException("bad expected value " + expected);
        check(k, x);
    }

    static void refuse(int k, int... x) throws Exception {
        try {
            check(k, x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] random(Random random, int n, int most) {
        int[] c = new int[n];
        for (int i = 0; i < n; i++) c[i] = 1 + random.nextInt(random.nextInt(3) == 0 ? Math.min(3, most) : most);
        return c;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("choose")) largest = 14;
            if (m.getName().equals("allCuts")) mostSteps = 300_000_000;
        }
        refuse(0, 1, 2);
        refuse(3, 1, 2);
        refuse(1, 0, 2);
        refuse(1, MOST + 1);
        refuse(1);

        // Examples, dry runs, edge cases and the counterexamples of section 11
        expect(11, 2, 2, 7, 1, 4, 6, 4);
        expect(7, 3, 2, 7, 1, 4, 6, 4);
        expect(35, 1, 2, 7, 1, 4, 6, 4);
        expect(2, 2, 3, 1, 1, 4);
        expect(0, 1, 5);
        expect(0, 4, 3, 1, 4, 2);
        expect(4, 1, 1, 1, 1, 1);
        expect(2, 2, 1, 1, 1, 100);
        expect(15, 1, 1, 1, 1, 1, 1, 50);
        expect(4, 2, 8, 4, 8);
        expect(4_000_000_000L, 1, MOST, MOST, MOST, MOST);
        // The small official CSES tests
        expect(235L, 4, new int[] {46, 83, 83, 72, 34, 7, 38, 15, 53, 50});
        expect(122890L, 10, new int[] {633, 948, 547, 727, 375, 585, 600, 750, 170, 794, 845, 341, 393, 651, 809, 369,
                944, 316, 401, 714, 210, 780, 673, 885, 935, 374, 112, 436, 841, 651, 409, 922, 67, 518, 716, 685,
                357, 910, 414, 414, 821, 756, 820, 319, 680, 19, 853, 362, 609, 122, 472, 253, 981, 176, 815, 873,
                322, 696, 708, 944, 938, 620, 469, 618, 272, 824, 206, 561, 69, 654, 539, 993, 634, 994, 592, 793, 45,
                74, 418, 986, 669, 924, 635, 56, 692, 18, 651, 202, 202, 108, 292, 202, 464, 768, 939, 818, 583, 322,
                13, 815});

        Random random = new Random(2087);
        for (int t = 0; t < 900; t++) {
            int n = 1 + random.nextInt(t % 50 == 0 ? 14 : 10);
            check(1 + random.nextInt(n), random(random, n, t % 3 == 0 ? 5 : t % 3 == 1 ? 40 : MOST));
        }
        for (int t = 0; t < 150; t++) {
            int n = 15 + random.nextInt(60);
            check(1 + random.nextInt(n), random(random, n, t % 2 == 0 ? 20 : MOST));
        }
        // Large inputs
        int n = 3000;
        int[] top = new int[n], steps = new int[n], ends = new int[n];
        Arrays.fill(top, MOST);
        Arrays.fill(ends, 1);
        ends[0] = ends[n - 1] = MOST;
        for (int i = 0; i < n; i++) steps[i] = i / 300 % 2 == 0 ? 1 : MOST;
        for (int k : new int[] {1, 2, 10, 1500, 3000}) {
            check(k, top);
            check(k, steps);
            check(k, ends);
            check(k, random(random, n, MOST));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
