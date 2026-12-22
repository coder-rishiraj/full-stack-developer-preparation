import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Programmers and Artists page (run by `npm run problems:verify`).
 * The expected sum comes from trying all choices as numbers in base 3 (n up to 7), from an exact table
 * (n up to 60), or it is known. Slow rungs: the one with "best" makes up to 3^n calls and gets n up to 9.
 * The one with "byTable" needs n * (a + 1) * (b + 1) steps and gets at most 20 million of them. The one
 * with "bySplits" sorts twice for every split and gets n up to 1,500. The others run on n = 200,000.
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
        return buf.toString("US-ASCII").trim();
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static String shorten(String text) {
        return text.length() > 200 ? text.substring(0, 200) + "..." : text;
    }

    static void validate(int a, int b, int[][] people) {
        int n = people.length;
        if (n < 1 || n > 200_000 || a < 0 || b < 0 || a + b > n) {
            throw new IllegalStateException("bad numbers: " + a + " " + b + " " + n);
        }
        for (int[] p : people) {
            if (p[0] < 1 || p[1] < 1 || p[0] > 1_000_000_000 || p[1] > 1_000_000_000) {
                throw new IllegalStateException("bad skills: " + Arrays.toString(p));
            }
        }
    }

    static void check(long expected, int a, int b, int[]... people) throws Exception {
        validate(a, b, people);
        int n = people.length;
        if (has("best") && n > 9) return;
        if (has("byTable") && (long) n * (a + 1) * (b + 1) > 20_000_000) return;
        if (has("bySplits") && n > 1_500) return;
        StringBuilder in = new StringBuilder().append(a).append(' ').append(b).append(' ').append(n).append('\n');
        for (int[] p : people) in.append(p[0]).append(' ').append(p[1]).append('\n');
        String got = run(in.toString());
        if (!got.equals(String.valueOf(expected))) {
            throw new AssertionError("expected " + expected + ", got " + got + " for\n" + shorten(in.toString()));
        }
        cases++;
    }

    static void refuse(int a, int b, int[]... people) throws Exception {
        int before = cases;
        try {
            check(0, a, b, people);
        } catch (IllegalStateException e) {
            cases = before;
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + a + " " + b);
    }

    /** Independent: every way to give each person one of three roles. */
    static long byRoles(int a, int b, int[][] people) {
        int all = 1;
        for (int i = 0; i < people.length; i++) all *= 3;
        long best = -1;
        for (int roles = 0; roles < all; roles++) {
            int left = roles, programmers = 0, artists = 0;
            long sum = 0;
            for (int[] p : people) {
                int role = left % 3;
                left /= 3;
                if (role == 1) programmers++;
                if (role == 2) artists++;
                if (role > 0) sum += p[role - 1];
            }
            if (programmers == a && artists == b) best = Math.max(best, sum);
        }
        return best;
    }

    /** Independent: a table with one layer per person. */
    static long byLayers(int a, int b, int[][] people) {
        int n = people.length;
        long[][][] best = new long[n + 1][a + 1][b + 1];
        for (int i = 0; i <= n; i++) {
            for (int p = 0; p <= a; p++) {
                for (int q = 0; q <= b; q++) {
                    long value = p + q == 0 ? 0 : -1_000_000_000_000_000L;
                    if (i > 0) {
                        value = best[i - 1][p][q];
                        if (p > 0) value = Math.max(value, best[i - 1][p - 1][q] + people[i - 1][0]);
                        if (q > 0) value = Math.max(value, best[i - 1][p][q - 1] + people[i - 1][1]);
                    }
                    best[i][p][q] = value;
                }
            }
        }
        return best[n][a][b];
    }

    static int[][] random(Random random, int n, int max) {
        int[][] people = new int[n][];
        for (int i = 0; i < n; i++) people[i] = new int[] {1 + random.nextInt(max), 1 + random.nextInt(max)};
        return people;
    }

    public static void main(String[] args) throws Exception {
        int[] p = {5, 5};
        refuse(0, 0);
        refuse(1, 1, p);
        refuse(-1, 1, p);
        refuse(1, 0, new int[] {0, 5});
        refuse(1, 0, new int[] {5, 1_000_000_001});

        // Examples, dry runs, edge cases and mistakes on the page
        check(20, 2, 1, new int[] {3, 7}, new int[] {9, 8}, new int[] {1, 5}, new int[] {4, 2});
        check(27, 2, 2, new int[] {2, 5}, new int[] {4, 9}, new int[] {8, 7}, new int[] {4, 1}, new int[] {3, 1},
                new int[] {4, 6});
        check(0, 0, 0, new int[] {6, 7});
        check(9, 1, 0, new int[] {9, 9}, new int[] {5, 1});
        check(9, 0, 1, new int[] {9, 9}, new int[] {1, 5});
        check(150, 1, 2, new int[] {100, 99}, new int[] {50, 1}, new int[] {50, 1});
        check(10, 1, 1, new int[] {5, 5}, new int[] {5, 5}, new int[] {5, 5});
        int[] most = {1_000_000_000, 1_000_000_000};
        check(3_000_000_000L, 2, 1, most, most, most);
        check(1_000_000_001L, 1, 1, new int[] {1, 1_000_000_000}, new int[] {1, 1});
        check(2_000_000_000L, 1, 1, new int[] {1, 1_000_000_000}, new int[] {1_000_000_000, 1});

        // Random inputs
        Random random = new Random(2426);
        for (int t = 0; t < 3_000; t++) {
            int n = 1 + random.nextInt(7), a = random.nextInt(n + 1), b = random.nextInt(n - a + 1);
            int[][] people = random(random, n, t % 3 == 0 ? 1_000_000_000 : 9);
            long expected = byRoles(a, b, people);
            if (expected != byLayers(a, b, people)) throw new IllegalStateException("the references disagree");
            check(expected, a, b, people);
        }
        for (int t = 0; t < 300; t++) {
            int n = 10 + random.nextInt(51), a = random.nextInt(n + 1), b = random.nextInt(n - a + 1);
            int[][] people = random(random, n, t % 2 == 0 ? 1_000_000_000 : 30);
            check(byLayers(a, b, people), a, b, people);
        }

        // Large inputs with known answers
        for (int n : new int[] {200, 1_500, 200_000}) {
            int[][] same = new int[n][], opposite = new int[n][];
            for (int i = 0; i < n; i++) {
                same[i] = most;
                opposite[i] = new int[] {i + 1, n - i};
            }
            int half = n / 2, tenth = n / 10;
            check(1_000_000_000L * n, half, half, same);
            check(1_000_000_000L * n, n, 0, same);
            check(1_000_000_000L * n, 0, n, same);
            long upper = (long) half * (half + 1 + n) / 2;             // half + 1, ..., n
            check(2 * upper, half, half, opposite);
            long top = (long) tenth * (n - tenth + 1 + n) / 2;         // the largest tenth
            check(2 * top, tenth, tenth, opposite);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
