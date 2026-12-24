import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Raab Game II page (run by `npm run problems:verify`).
 * For n up to 3 every pair of orders is played, and for n up to 7 every order of the second player; all a and b from
 * 0 to n are asked, also the impossible ones. Larger n use another method: count the answers with a points for the
 * first player when ties are allowed (Eulerian numbers), and remove the ties by inclusion-exclusion. This is done
 * exactly for n up to 40 and modulo 10^9 + 7 for n = 5000. Five large answers are official CSES results.
 * Slow rungs: the program that tries all orders (method "count") only gets n up to 6 and few tests. The table with
 * ties (method "allScores") only gets n up to 100. The others get 1000 tests with n up to 5000.
 */
class Tests {
    static final long MOD = 1_000_000_007;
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

    /** Runs the program and compares all printed tokens. */
    static void compare(String input, String want) throws Exception {
        String[] got = run(input).trim().split("\\s+"), expected = want.trim().split("\\s+");
        for (int i = 0; i < Math.max(got.length, expected.length); i++) {
            String g = i < got.length ? got[i] : "nothing", e = i < expected.length ? expected[i] : "nothing";
            if (!g.equals(e)) {
                throw new AssertionError("token " + (i + 1) + ": expected " + e + " but got " + g
                        + (input.length() < 300 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    interface Action {
        void run() throws Exception;
    }

    /** The guard must refuse this case. */
    static void refuse(Action action) throws Exception {
        try {
            action.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void guard(int[][] tests) {
        if (tests.length < 1 || tests.length > 1000) throw new IllegalStateException("bad t");
        for (int[] x : tests) {
            if (x[0] < 1 || x[0] > 5000 || Math.min(x[1], x[2]) < 0 || Math.max(x[1], x[2]) > x[0]) {
                throw new IllegalStateException("bad test");
            }
        }
    }

    static void check(int[][] tests, long[] want) throws Exception {
        guard(tests);
        StringBuilder in = new StringBuilder().append(tests.length).append('\n'), out = new StringBuilder();
        for (int i = 0; i < want.length; i++) {
            if (has("count") && tests[i][0] > 6) return;
            if (has("allScores") && tests[i][0] > 100) return;
            in.append(tests[i][0]).append(' ').append(tests[i][1]).append(' ').append(tests[i][2]).append('\n');
            out.append(want[i]).append('\n');
        }
        compare(in.toString(), out.toString());
    }

    static void one(int n, int a, int b, long want) throws Exception {
        check(new int[][] {{n, a, b}}, new long[] {want});
    }

    /** All orders of the second player against the order x of the first one. */
    static void play(int[] x, int[] y, int i, long[][] found) {
        int n = x.length;
        if (i == n) {
            int a = 0, b = 0;
            for (int j = 0; j < n; j++) {
                if (x[j] > y[j]) a++;
                if (x[j] < y[j]) b++;
            }
            found[a][b]++;
            return;
        }
        for (int v = 1; v <= n; v++) {
            boolean used = false;
            for (int j = 0; j < i; j++) used |= y[j] == v;
            if (used) continue;
            y[i] = v;
            play(x, y, i + 1, found);
        }
    }

    static void allGames(int[] x, int i, long[][] found) {
        if (i == x.length) {
            play(x, new int[x.length], 0, found);
            return;
        }
        for (int v = 1; v <= x.length; v++) {
            boolean used = false;
            for (int j = 0; j < i; j++) used |= x[j] == v;
            if (used) continue;
            x[i] = v;
            allGames(x, i + 1, found);
        }
    }

    /** For one n up to 40: ask every a and b. */
    static void everyScore(int n, long[][] want) throws Exception {
        int[][] tests = new int[(n + 1) * (n + 1)][];
        long[] answers = new long[tests.length];
        for (int a = 0, i = 0; a <= n; a++) {
            for (int b = 0; b <= n; b++) {
                answers[i] = want[a][b];
                tests[i++] = new int[] {n, a, b};
            }
        }
        for (int from = 0; from < tests.length; from += 1000) {
            int to = Math.min(tests.length, from + 1000);
            check(Arrays.copyOfRange(tests, from, to), Arrays.copyOfRange(answers, from, to));
        }
    }

    /** Exact counts through Eulerian numbers and inclusion-exclusion over the ties. */
    static long[][] reference(int n) {
        BigInteger[][] euler = new BigInteger[n + 1][n + 2], choose = new BigInteger[n + 1][n + 2];
        for (int i = 0; i <= n; i++) {
            for (int j = 0; j <= n + 1; j++) {
                if (i == 0) {
                    euler[i][j] = choose[i][j] = j == 0 ? BigInteger.ONE : BigInteger.ZERO;
                    continue;
                }
                BigInteger left = j == 0 ? BigInteger.ZERO : euler[i - 1][j - 1];
                euler[i][j] = euler[i - 1][j].multiply(BigInteger.valueOf(j + 1))
                        .add(left.multiply(BigInteger.valueOf(Math.max(0, i - j))));
                choose[i][j] = choose[i - 1][j].add(j == 0 ? BigInteger.ZERO : choose[i - 1][j - 1]);
            }
        }
        BigInteger factorial = BigInteger.ONE;
        for (int i = 2; i <= n; i++) factorial = factorial.multiply(BigInteger.valueOf(i));
        long[][] want = new long[n + 1][n + 1];
        for (int a = 0; a <= n; a++) {
            for (int b = 0; a + b <= n; b++) {
                BigInteger sum = BigInteger.ZERO;
                for (int c = 0; c <= a + b; c++) {
                    BigInteger term = choose[a + b][c].multiply(euler[a + b - c][a]);
                    sum = c % 2 == 0 ? sum.add(term) : sum.subtract(term);
                }
                want[a][b] = sum.multiply(choose[n][a + b]).multiply(factorial).mod(BigInteger.valueOf(MOD)).longValue();
            }
        }
        return want;
    }

    static long inverse(long x) {
        return BigInteger.valueOf(x).modInverse(BigInteger.valueOf(MOD)).longValue();
    }

    /** The same modulo MOD for one n and for several scores; one row of Eulerian numbers at a time. */
    static long[] reference(int n, int[][] tests) {
        long[] fact = new long[n + 1], back = new long[n + 1], sum = new long[tests.length], row = new long[n + 1];
        fact[0] = 1;
        for (int i = 1; i <= n; i++) fact[i] = fact[i - 1] * i % MOD;
        for (int i = 0; i <= n; i++) back[i] = inverse(fact[i]);
        row[0] = 1;                                         // no cards
        for (int m = 0; m <= n; m++) {
            if (m > 0) for (int j = m - 1; j >= 1; j--) row[j] = ((j + 1) * row[j] + (m - j) * row[j - 1]) % MOD;
            for (int i = 0; i < tests.length; i++) {
                int all = tests[i][1] + tests[i][2], c = all - m;
                if (c < 0 || all > n) continue;
                long term = fact[all] * back[c] % MOD * back[m] % MOD * row[tests[i][1]] % MOD;
                sum[i] = (sum[i] + (c % 2 == 0 ? term : MOD - term)) % MOD;
            }
        }
        for (int i = 0; i < tests.length; i++) {
            int all = tests[i][1] + tests[i][2];
            sum[i] = all > n ? 0 : sum[i] * fact[n] % MOD * back[all] % MOD * back[n - all] % MOD * fact[n] % MOD;
        }
        return sum;
    }

    public static void main(String[] args) throws Exception {
        refuse(() -> one(0, 0, 0, 1));
        refuse(() -> one(5001, 0, 0, 1));
        refuse(() -> one(3, 4, 0, 0));
        refuse(() -> one(3, 0, -1, 0));
        refuse(() -> guard(new int[1001][3]));

        if (!has("count")) compare("5\n3 1 2\n2 0 1\n5 2 2\n9 3 5\n4 4 1\n", "6\n0\n4200\n976757050\n0\n");
        compare("4\n3 1 2\n2 0 1\n5 2 2\n4 4 1\n", "6\n0\n4200\n0\n");
        compare("3\n3 1 1\n4 2 2\n4 0 0\n", "18\n168\n24\n");
        for (int n = 1; n <= 7; n++) {
            long[][] found = new long[n + 1][n + 1], want = reference(n);
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = i + 1;
            play(x, new int[n], 0, found);
            long factorial = 1;
            for (int i = 2; i <= n; i++) factorial *= i;
            long[][] all = new long[n + 1][n + 1];
            if (n <= 3) allGames(new int[n], 0, all);
            for (int a = 0; a <= n; a++) {
                for (int b = 0; b <= n; b++) {
                    long games = found[a][b] * factorial;
                    if (games % MOD != want[a][b] || n <= 3 && games != all[a][b]) {
                        throw new IllegalStateException("the reference is wrong");
                    }
                }
            }
            if (n > 5 && has("count")) continue;
            everyScore(n, want);
        }
        for (int n : new int[] {8, 9, 20, 40}) everyScore(n, reference(n));

        one(1, 0, 0, 1);
        one(1, 1, 0, 0);
        one(1, 1, 1, 0);
        check(new int[][] {{5000, 2215, 483}, {5000, 674, 1125}, {5000, 2311, 1977}, {5000, 1094, 222}, {5000, 0, 0}},
                new long[] {361286980, 145896585, 567898042, 602318859, reference(5000, new int[][] {{5000, 0, 0}})[0]});
        if (has("count") || has("allScores")) {
            System.out.println("PASS " + cases + " cases");
            return;
        }
        int[][] large = {{5000, 2500, 2500}, {5000, 2499, 2501}, {5000, 1, 4999}, {5000, 4999, 1}, {5000, 1, 1},
            {5000, 0, 1}, {5000, 5000, 0}, {5000, 5000, 5000}, {5000, 2500, 2499}, {5000, 123, 4567}, {5000, 1700, 1650}};
        check(large, reference(5000, large));
        Random random = new Random(3400);
        int[][] many = new int[1000][];
        long[] want = new long[1000];
        int[][] few = new int[20][];
        for (int i = 0; i < 20; i++) {
            int a = random.nextInt(5001);
            few[i] = new int[] {5000, a, random.nextInt(5001 - a)};
        }
        long[] value = reference(5000, few);
        for (int i = 0; i < 1000; i++) {
            many[i] = few[i % 20];
            want[i] = value[i % 20];
        }
        check(many, want);
        int n = 4321;
        for (int i = 0; i < 20; i++) few[i] = new int[] {n, random.nextInt(n + 1), random.nextInt(n + 1)};
        check(few, reference(n, few));
        System.out.println("PASS " + cases + " cases");
    }
}
