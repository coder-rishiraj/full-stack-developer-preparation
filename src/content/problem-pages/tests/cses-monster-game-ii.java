import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Monster Game II page (run by `npm run problems:verify`).
 * Small cases are compared with all sets of killed monsters. All cases are compared with a line tree written in
 * another way than the one on the page. Up to 5,000 levels, that tree is itself checked against a program that keeps
 * one lower border per block of 512 levels.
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

    /** Every earlier kill, but blocks of 512 levels at once: lines of a finished block are kept as a lower border. */
    static long blocks(int x, int[] s, int[] f) {
        int n = s.length;
        long[] time = new long[n + 1];
        int[] g = new int[n + 1];
        g[0] = x;
        System.arraycopy(f, 0, g, 1, n);
        java.util.ArrayList<int[]> borders = new java.util.ArrayList<>();
        int open = 0;                                           // the first line that is in no border yet
        for (int i = 1; i <= n; i++) {
            if (i - open == 512) {
                Integer[] by = new Integer[512];
                for (int k = 0; k < 512; k++) by[k] = open + k;
                Arrays.sort(by, (a, b) -> g[a] != g[b] ? g[b] - g[a] : Long.compare(time[a], time[b]));
                int[] list = new int[512];
                int size = 0;
                for (int c : by) {
                    if (size > 0 && g[list[size - 1]] == g[c]) continue;
                    while (size >= 2 && (double) (time[c] - time[list[size - 1]]) / (g[list[size - 1]] - g[c])
                            < (double) (time[list[size - 1]] - time[list[size - 2]])
                            / (g[list[size - 2]] - g[list[size - 1]])) size--;
                    list[size++] = c;
                }
                borders.add(Arrays.copyOf(list, size));
                open = i;
            }
            long best = Long.MAX_VALUE;
            for (int j = open; j < i; j++) best = Math.min(best, time[j] + (long) g[j] * s[i - 1]);
            for (int[] list : borders) {
                int lo = 0, hi = list.length - 1;
                while (lo < hi) {
                    int mid = (lo + hi) / 2;
                    if (at(list[mid + 1], s[i - 1], time, g) <= at(list[mid], s[i - 1], time, g)) lo = mid + 1;
                    else hi = mid;
                }
                best = Math.min(best, at(list[lo], s[i - 1], time, g));
            }
            time[i] = best;
        }
        return time[n];
    }

    static long at(int j, int place, long[] time, int[] g) {
        return time[j] + (long) g[j] * place;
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
            boolean good = s[i] >= 1 && s[i] <= 1_000_000 && f[i] >= 1 && f[i] <= 1_000_000;
            if (!good) throw new IllegalStateException("bad level: " + i);
        }
        if (n > largest) return;
        long want = tree(x, s, f);
        if (n <= 14 && want != everySet(x, s, f)) throw new IllegalStateException("the reference is wrong");
        if (n <= 5000 && want != blocks(x, s, f)) throw new IllegalStateException("the reference is wrong");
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

    static int[] random(Random random, int n, int most) {
        int[] v = new int[n];
        for (int i = 0; i < n; i++) v[i] = 1 + random.nextInt(most);
        return v;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("tryBoth")) largest = 18;
            if (m.getName().equals("allPairs")) largest = 5000;
        }
        int max = 1_000_000;
        refuse(5, new int[] {1, 2}, new int[] {3, 0});
        refuse(5, new int[] {0, 2}, new int[] {3, 1});
        refuse(5, new int[] {1, max + 1}, new int[] {3, 2});
        refuse(5, new int[] {1, 1}, new int[] {3, max + 1});
        refuse(max + 1, new int[] {1}, new int[] {1});
        refuse(5, new int[] {1, 1}, new int[] {1});
        refuse(5, new int[0], new int[0]);

        // Examples, dry runs, edge cases and the counterexamples of section 11
        check(100, new int[] {50, 20, 30, 90, 30}, new int[] {60, 20, 20, 10, 90}, 2600);
        check(12, new int[] {2, 8, 6, 3, 1, 7}, new int[] {7, 6, 1, 5, 9, 11}, 71);
        check(7, new int[] {5}, new int[] {3}, 35);
        check(5, new int[] {4, 2, 3}, new int[] {5, 5, 5}, 15);
        check(2, new int[] {9, 5, 1}, new int[] {4, 6, 8}, 2);
        check(10, new int[] {8, 1, 1, 8}, new int[] {9, 6, 2, 1}, 26);
        check(max, new int[] {1, max, max}, new int[] {max, max, 1}, 1_000_000_000_000L);
        check(12, new int[] {1, 8, 1}, new int[] {7, 8, 12}, 12);
        // The official CSES tests
        check(1000, new int[] {633, 948, 547, 727, 375, 585, 600, 750, 170, 794, 845, 341, 393, 651, 809, 369, 944,
                316, 401, 714, 210, 780, 673, 885, 935, 374, 112, 436, 841, 651, 409, 922, 67, 518, 716, 685, 357,
                910, 414, 414, 821, 756, 820, 319, 680, 19, 853, 362, 609, 122, 472, 253, 981, 176, 815, 873, 322,
                696, 708, 944, 938, 620, 469, 618, 272, 824, 206, 561, 69, 654, 539, 993, 634, 994, 592, 793, 45, 74,
                418, 986, 669, 924, 635, 56, 692, 18, 651, 202, 202, 108, 292, 202, 464, 768, 939, 818, 583, 322, 13,
                815},
                new int[] {5, 7, 14, 11, 8, 6, 21, 8, 106, 6, 8, 6, 7, 15, 5, 5, 22, 7, 5, 26, 9, 9, 9, 26, 6, 7, 96,
                6, 9, 6, 6, 8, 10, 5, 5, 192, 6, 9, 10, 8, 6, 7, 6, 5, 13, 6, 8, 6, 8, 7, 18, 18, 72, 6, 37, 5, 81, 5,
                28, 15, 5, 61, 25, 11, 5, 9, 5, 19, 5, 90, 8, 32, 11, 13, 8, 6, 5, 5, 5, 113, 11, 16, 6, 5, 31, 86, 7,
                10, 14, 12, 70, 23, 13, 7, 7, 7, 8, 18, 6, 22}, 17890L);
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

        Random random = new Random(2085);
        for (int k = 0; k < 1500; k++) {
            int n = 1 + random.nextInt(14), most = k % 2 == 0 ? 12 : k % 3 == 0 ? max : 60;
            check(1 + random.nextInt(most), random(random, n, most), random(random, n, most));
        }
        for (int k = 0; k < 40; k++) {
            int n = 100 + random.nextInt(1500);
            check(max, random(random, n, k % 2 == 0 ? max : 300), random(random, n, k % 3 == 0 ? 50 : max));
        }
        // Largest inputs: random, one value everywhere, and shapes that keep many lines useful
        int n = 200_000;
        check(max, random(random, n, max), random(random, n, max));
        int[] top = new int[n], square = new int[n], fall = new int[n], steps = new int[n], mixed = new int[n];
        Arrays.fill(top, max);
        for (int i = 0; i < n; i++) {
            square[i] = 1 + (int) ((long) i * i * 999_999 / ((long) n * n));
            fall[i] = max - 5 * i;
            steps[i] = i % 2 == 0 ? 1 + i : max - i;
            mixed[i] = i < n / 2 ? square[i] : square[n - 1 - i];
        }
        check(max, top, top);
        check(max, square, fall);
        check(max, mixed, fall);
        check(max, steps, fall);
        check(1, fall, square);
        System.out.println("PASS " + cases + " cases");
    }
}
