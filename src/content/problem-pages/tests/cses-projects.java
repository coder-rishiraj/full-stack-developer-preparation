import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Projects page (run by `npm run problems:verify`).
 * Expected answers come from the page, from a check of every subset (n up to 10), from a table with one
 * entry per day (days up to 10^6) and, for the extremes, from the way the input is built.
 * Slow rungs get smaller inputs: take-or-skip over all projects (method "fits") stops at n = 16, and the
 * table with a scan (method "scanBack") stops at n = 5,000.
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

    static void check(int[][] projects, long expected) throws Exception {
        int n = projects.length;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad test case: n = " + n);
        for (int[] p : projects) {
            if (p[0] < 1 || p[0] > p[1] || p[1] > 1_000_000_000 || p[2] < 1 || p[2] > 1_000_000_000) {
                throw new IllegalStateException("bad test case: project " + Arrays.toString(p));
            }
        }
        if (n > (has("fits") ? 16 : has("scanBack") ? 5_000 : 200_000)) return;
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int[] p : projects) {
            in.append(p[0]).append(' ').append(p[1]).append(' ').append(p[2]).append('\n');
        }
        String got = run(in.toString()).trim();
        if (!got.equals(Long.toString(expected))) {
            String shown = n <= 20 ? Arrays.deepToString(projects) : n + " projects";
            throw new AssertionError(shown + ": expected " + expected + ", got " + got);
        }
        cases++;
    }

    /** Independent brute force: every subset, every pair in it. */
    static long allSubsets(int[][] p) {
        long best = 0;
        for (int set = 1; set < 1 << p.length; set++) {
            boolean ok = true;
            long sum = 0;
            for (int i = 0; i < p.length && ok; i++) {
                if ((set >> i & 1) == 0) continue;
                sum += p[i][2];
                for (int j = 0; j < i && ok; j++) {
                    if ((set >> j & 1) == 1) ok = p[i][1] < p[j][0] || p[j][1] < p[i][0];
                }
            }
            if (ok) best = Math.max(best, sum);
        }
        return best;
    }

    /** Independent reference for small days: walk backwards, money[d] = most from day d on. */
    static long byDay(int[][] projects, int maxDay) {
        int[] first = new int[maxDay + 1];
        int[] next = new int[projects.length];
        Arrays.fill(first, -1);
        for (int i = 0; i < projects.length; i++) {
            next[i] = first[projects[i][0]];
            first[projects[i][0]] = i;
        }
        long[] money = new long[maxDay + 2];
        for (int d = maxDay; d >= 1; d--) {
            money[d] = money[d + 1];
            for (int i = first[d]; i != -1; i = next[i]) {
                money[d] = Math.max(money[d], projects[i][2] + money[projects[i][1] + 1]);
            }
        }
        return money[1];
    }

    static int[][] randomProjects(int n, int maxDay, int maxLength, int maxReward, Random random) {
        int[][] projects = new int[n][];
        for (int i = 0; i < n; i++) {
            int a = 1 + random.nextInt(maxDay);
            int b = a + random.nextInt(Math.min(maxLength, maxDay - a + 1));
            projects[i] = new int[] {a, b, 1 + random.nextInt(maxReward)};
        }
        return projects;
    }

    static void rejects(int[]... projects) throws Exception {
        try {
            check(projects, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    public static void main(String[] args) throws Exception {
        rejects();
        rejects(new int[] {5, 4, 1});
        rejects(new int[] {0, 4, 1});
        rejects(new int[] {1, 4, 0});
        rejects(new int[] {1, 1_000_000_001, 1});
        rejects(new int[200_001][3]);

        // The examples, the edge cases and the counterexamples of the page
        check(new int[][] {{2, 4, 4}, {3, 6, 6}, {6, 8, 2}, {5, 7, 3}}, 7);
        check(new int[][] {{2, 5, 9}, {6, 8, 5}, {1, 3, 4}, {9, 10, 2}, {4, 6, 7}}, 16);
        check(new int[][] {{7, 7, 3}}, 3);
        check(new int[][] {{1, 5, 4}, {5, 9, 6}}, 6);
        check(new int[][] {{1, 4, 4}, {5, 9, 6}}, 10);
        check(new int[][] {{3, 3, 5}, {3, 3, 8}, {4, 4, 1}}, 9);
        check(new int[][] {{1, 9, 3}, {2, 8, 7}, {4, 5, 6}}, 7);
        check(new int[][] {{1, 1, 1_000_000_000}, {2, 2, 1_000_000_000}, {3, 1_000_000_000, 1_000_000_000}}, 3_000_000_000L);
        check(new int[][] {{1, 10, 5}, {1, 4, 4}, {5, 10, 4}}, 8);
        check(new int[][] {{1, 2, 1}, {2, 9, 100}}, 100);

        Random random = new Random(12);
        for (int t = 0; t < 500; t++) {
            int maxDay = 2 + random.nextInt(14);
            int[][] projects = randomProjects(1 + random.nextInt(9), maxDay, 1 + random.nextInt(8), 1 + random.nextInt(12), random);
            long brute = allSubsets(projects);
            if (brute != byDay(projects, maxDay)) throw new IllegalStateException("the two references disagree");
            check(projects, brute);
        }
        for (int t = 0; t < 30; t++) {
            int maxDay = t % 2 == 0 ? 1_000 : 50_000;
            int[][] projects = randomProjects(100 + random.nextInt(3_000), maxDay, 1 + maxDay / (1 + random.nextInt(80)), 1_000_000_000, random);
            check(projects, byDay(projects, maxDay));
        }

        // The largest n: random, no conflicts at all (2 * 10^14), and everything in conflict
        int[][] random200k = randomProjects(200_000, 1_000_000, 300, 1_000_000_000, random);
        check(random200k, byDay(random200k, 1_000_000));
        for (int n : new int[] {16, 5_000, 200_000}) {
            int[][] free = new int[n][];
            int[][] equal = new int[n][];
            int[][] nested = new int[n][];
            for (int i = 0; i < n; i++) {
                free[i] = new int[] {1_000_000_000 - i, 1_000_000_000 - i, 1_000_000_000};
                equal[i] = new int[] {1, 1_000_000_000, 1 + i};
                nested[i] = new int[] {1 + i, 1_000_000_000 - i, 1 + i};
            }
            check(free, n * 1_000_000_000L);
            check(equal, n);
            check(nested, n);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
