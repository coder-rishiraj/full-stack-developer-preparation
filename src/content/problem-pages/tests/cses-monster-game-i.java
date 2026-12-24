import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Monster Game I page (run by `npm run problems:verify`).
 * Small cases are compared with all sets of killed monsters, all cases with a line tree over the strengths. That tree
 * shares no code with the page and does not need sorted levels.
 * Slow rungs: the recursion (method "tryBoth") only gets inputs with at most 18 levels, the program that tries every
 * earlier kill (method "allPairs") at most 5,000 levels. All others get every input, also n = 200,000.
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

    /** All sets of killed monsters, for small n. */
    static long everySet(int x, int[] s, int[] f) {
        int n = s.length;
        long best = Long.MAX_VALUE;
        for (int set = 1 << (n - 1); set < 1 << n; set++) {     // the last monster is always in the set
            long total = 0, skill = x;
            for (int i = 0; i < n; i++) {
                if ((set >> i & 1) == 1) {
                    total += s[i] * skill;
                    skill = f[i];
                }
            }
            best = Math.min(best, total);
        }
        return best;
    }

    /** Lines in a tree over the strengths: the lowest line at the middle stays, the other one moves on. */
    static long tree(int x, int[] s, int[] f) {
        int size = 1 << 20;
        long[] slope = new long[2 * size], start = new long[2 * size];
        Arrays.fill(slope, x);
        long time = 0;
        for (int i = 0; i < s.length; i++) {
            time = Long.MAX_VALUE;
            for (int v = size + s[i]; v >= 1; v /= 2) time = Math.min(time, slope[v] * s[i] + start[v]);
            long a = f[i], b = time;
            int v = 1, lo = 0, hi = size - 1;
            while (true) {
                int mid = (lo + hi) / 2;
                if (a * mid + b < slope[v] * mid + start[v]) {
                    long a2 = slope[v], b2 = start[v];
                    slope[v] = a;
                    start[v] = b;
                    a = a2;
                    b = b2;
                }
                if (lo == hi) break;
                if (a > slope[v]) {
                    v = 2 * v;
                    hi = mid;
                } else {
                    v = 2 * v + 1;
                    lo = mid + 1;
                }
            }
        }
        return time;
    }

    static void check(int x, int[] s, int[] f) throws Exception {
        int n = s.length;
        if (n < 1 || n > 200_000 || f.length != n) throw new IllegalStateException("bad size: " + n);
        if (x < 1 || x > 1_000_000) throw new IllegalStateException("bad x: " + x);
        for (int i = 0; i < n; i++) {
            boolean good = s[i] >= 1 && s[i] <= 1_000_000 && f[i] >= 1 && f[i] <= (i == 0 ? x : f[i - 1])
                    && (i == 0 || s[i - 1] <= s[i]);
            if (!good) throw new IllegalStateException("bad level: " + i);
        }
        if (n > largest) return;
        long want = tree(x, s, f);
        if (n <= 14 && want != everySet(x, s, f)) throw new IllegalStateException("the reference is wrong");
        StringBuilder in = new StringBuilder().append(n).append(' ').append(x).append('\n');
        for (int v : s) in.append(v).append(' ');
        in.append('\n');
        for (int v : f) in.append(v).append(' ');
        compare(in.append('\n').toString(), want);
    }

    static void check(int x, int[] s, int[] f, long expected) throws Exception {
        if (tree(x, s, f) != expected) throw new IllegalStateException("bad expected value " + expected);
        check(x, s, f);
    }

    static void refuse(int x, int[] s, int[] f) throws Exception {
        try {
            check(x, s, f);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] sorted(Random random, int n, int most, boolean falling) {
        int[] v = new int[n];
        for (int i = 0; i < n; i++) v[i] = 1 + random.nextInt(most);
        Arrays.sort(v);
        if (falling) {
            for (int i = 0, j = n - 1; i < j; i++, j--) {
                int t = v[i];
                v[i] = v[j];
                v[j] = t;
            }
        }
        return v;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("tryBoth")) largest = 18;
            if (m.getName().equals("allPairs")) largest = 5000;
        }
        int max = 1_000_000;
        refuse(5, new int[] {2, 1}, new int[] {3, 2});
        refuse(5, new int[] {1, 2}, new int[] {2, 3});
        refuse(5, new int[] {1, 2}, new int[] {6, 3});
        refuse(5, new int[] {1, 2}, new int[] {3, 0});
        refuse(5, new int[] {1, max + 1}, new int[] {3, 2});
        refuse(max + 1, new int[] {1}, new int[] {1});
        refuse(5, new int[0], new int[0]);

        // Examples, dry runs, edge cases and the counterexamples of section 11
        check(100, new int[] {20, 30, 30, 50, 90}, new int[] {90, 60, 20, 20, 10}, 4800);
        check(10, new int[] {1, 2, 3, 4, 5, 6}, new int[] {8, 6, 5, 2, 1, 1}, 52);
        check(7, new int[] {5}, new int[] {3}, 35);
        check(5, new int[] {2, 3, 4}, new int[] {5, 5, 5}, 20);
        check(5, new int[] {4, 4, 4, 4}, new int[] {3, 2, 1, 1}, 20);
        check(9, new int[] {1, 1, 10}, new int[] {9, 1, 1}, 19);
        check(max, new int[] {max, max}, new int[] {max, 1}, 1_000_000_000_000L);
        check(11, new int[] {1, 5, 5, 8}, new int[] {10, 8, 2, 2}, 71);
        check(11, new int[] {3, 6, 7}, new int[] {6, 5, 5}, 75);
        // The official CSES test
        check(1000, new int[] {13, 18, 19, 45, 56, 67, 69, 74, 108, 112, 122, 170, 176, 202, 202, 202, 206, 210, 253,
                272, 292, 316, 319, 322, 322, 341, 357, 362, 369, 374, 375, 393, 401, 409, 414, 414, 418, 436, 464,
                469, 472, 518, 539, 547, 561, 583, 585, 592, 600, 609, 618, 620, 633, 634, 635, 651, 651, 651, 654,
                669, 673, 680, 685, 692, 696, 708, 714, 716, 727, 750, 756, 768, 780, 793, 794, 809, 815, 815, 818,
                820, 821, 824, 841, 845, 853, 873, 885, 910, 922, 924, 935, 938, 939, 944, 944, 948, 981, 986, 993,
                994},
                new int[] {192, 113, 106, 96, 90, 86, 81, 72, 70, 61, 37, 32, 31, 28, 26, 26, 25, 23, 22, 22, 21, 19,
                18, 18, 18, 16, 15, 15, 14, 14, 13, 13, 13, 12, 11, 11, 11, 11, 10, 10, 10, 9, 9, 9, 9, 9, 9, 8, 8, 8,
                8, 8, 8, 8, 8, 8, 8, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 5,
                5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5}, 55832L);

        Random random = new Random(2084);
        for (int k = 0; k < 1500; k++) {
            int n = 1 + random.nextInt(14), most = k % 2 == 0 ? 12 : k % 3 == 0 ? max : 60;
            int[] f = sorted(random, n, most, true);
            check(Math.min(max, f[0] + random.nextInt(5)), sorted(random, n, most, false), f);
        }
        for (int k = 0; k < 40; k++) {
            int n = 100 + random.nextInt(1500);
            check(max, sorted(random, n, k % 2 == 0 ? max : 300, false), sorted(random, n, k % 3 == 0 ? 50 : max, true));
        }
        // Largest inputs: random, one value everywhere, and shapes that keep many lines useful
        int n = 200_000;
        check(max, sorted(random, n, max, false), sorted(random, n, max, true));
        int[] top = new int[n], square = new int[n], fall = new int[n], line = new int[n], bend = new int[n];
        Arrays.fill(top, max);
        for (int i = 0; i < n; i++) {
            square[i] = 1 + (int) ((long) i * i * 999_999 / ((long) n * n));
            fall[i] = max - 5 * i;
            line[i] = 5 * (i + 1);
            bend[i] = (int) (1e6 / Math.sqrt(1 + i));
        }
        check(max, top, top);
        check(max, square, fall);
        check(max, line, bend);
        check(max, line, fall);
        System.out.println("PASS " + cases + " cases");
    }
}
