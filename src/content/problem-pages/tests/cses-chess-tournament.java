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
 * Tests for every "public class Main" on the Chess Tournament page (run by `npm run problems:verify`).
 * Many answers are right, so the test counts the printed games of each player and looks for pairs that meet twice.
 * Whether a small input is possible comes from a list of the wishes of ALL graphs with n players (n up to 5).
 * For larger inputs, "possible" is known because the wishes were counted in a random graph, and "impossible" comes from
 * the condition of Erdos and Gallai, which the test first compares with the complete list for n up to 5.
 * Slow rungs: the program that tries all pairs (method "decide") gets n up to 5 and a few inputs with n = 6 to 8.
 * The program that sorts again in each round (method "plan" with an int[][]) gets n up to 2,000.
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

    static void guard(int[] x) {
        long sum = 0;
        for (int v : x) {
            if (v < 0) throw new IllegalStateException("negative wish");
            sum += v;
        }
        if (x.length < 1 || x.length > 100_000 || sum > 200_000) throw new IllegalStateException("outside the limits");
    }

    static void expectBad(int... x) {
        try {
            guard(x);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted an invalid input");
    }

    /** The condition of Erdos and Gallai, written down directly. */
    static boolean possible(int[] wishes) {
        int[] d = wishes.clone();
        Arrays.sort(d);
        int n = d.length;
        long left = 0;
        for (int v : d) left += v;
        if (left % 2 != 0) return false;
        left = 0;
        for (int k = 1; k <= n && k <= 1000; k++) {         // for k > 1000, k(k - 1) is larger than every sum
            left += d[n - k];
            long right = (long) k * (k - 1);
            for (int i = 0; i < n - k; i++) right += Math.min(k, d[i]);
            if (left > right) return false;
        }
        return true;
    }

    static void check(boolean possible, int... x) throws Exception {
        guard(x);
        StringBuilder input = new StringBuilder().append(x.length).append('\n');
        for (int v : x) input.append(v).append(' ');
        String[] out = run(input.append('\n').toString()).trim().split("\\s+");
        cases++;
        String name = x.length <= 12 ? Arrays.toString(x) : "n = " + x.length;
        if (out[0].equals("IMPOSSIBLE")) {
            if (possible || out.length != 1) throw new AssertionError(name + ": there is a solution");
            return;
        }
        if (!possible) throw new AssertionError(name + ": there is no solution");
        int k = Integer.parseInt(out[0]);
        if (out.length != 2 * k + 1) throw new AssertionError(name + ": wrong number of lines");
        int[] games = new int[x.length];
        Set<Long> seen = new HashSet<>();
        for (int i = 0; i < k; i++) {
            int a = Integer.parseInt(out[2 * i + 1]), b = Integer.parseInt(out[2 * i + 2]);
            if (a < 1 || b < 1 || a > x.length || b > x.length || a == b) throw new AssertionError(name + ": bad pair");
            if (!seen.add(Math.min(a, b) * 1_000_000L + Math.max(a, b))) throw new AssertionError(name + ": " + a + " and " + b + " meet twice");
            games[a - 1]++;
            games[b - 1]++;
        }
        if (!Arrays.equals(games, x)) throw new AssertionError(name + ": wrong numbers of games");
    }

    static int[] wishesOfRandomGraph(int n, int edges, Random random) {
        int[] x = new int[n];
        Set<Long> seen = new HashSet<>();
        for (int i = 0; i < edges; i++) {
            int a = random.nextInt(n), b = random.nextInt(n);
            if (random.nextInt(3) == 0) a = random.nextInt(1 + n / 50);     // some players are popular
            if (a == b || !seen.add(Math.min(a, b) * 1_000_000L + Math.max(a, b))) continue;
            x[a]++;
            x[b]++;
        }
        return x;
    }

    static int[] filled(int n, int value) {
        int[] x = new int[n];
        Arrays.fill(x, value);
        return x;
    }

    public static void main(String[] args) throws Exception {
        boolean search = false, sorts = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("decide")) search = true;
            if (m.getName().equals("plan") && m.getParameterTypes()[0] == int[][].class) sorts = true;
        }
        expectBad(3, -1);
        expectBad(200_001, 0);
        expectBad();

        check(true, 1, 3, 2, 0, 2);                         // the official example and the dry run
        check(true, 1, 1, 2, 2);
        check(false, 3, 3, 1, 1);
        check(true, 0);
        check(false, 1);
        check(true, 0, 0, 0);
        check(false, 1, 1, 1);
        check(false, 2, 2, 0);
        check(false, 5, 1, 1, 1);
        check(true, 3, 3, 3, 3);
        check(true, 4, 1, 1, 1, 1);

        for (int n = 1; n <= 5; n++) {
            int pairs = n * (n - 1) / 2;
            Set<String> real = new HashSet<>();
            for (int graph = 0; graph < 1 << pairs; graph++) {
                int[] x = new int[n];
                int bit = 0;
                for (int a = 0; a < n; a++) {
                    for (int b = a + 1; b < n; b++, bit++) {
                        if ((graph >> bit & 1) == 0) continue;
                        x[a]++;
                        x[b]++;
                    }
                }
                real.add(Arrays.toString(x));
            }
            int all = 1;
            for (int i = 0; i < n; i++) all *= n + 1;
            for (int code = 0; code < all; code++) {        // all wishes from 0 to n
                int[] x = new int[n];
                for (int i = 0, rest = code; i < n; i++, rest /= n + 1) x[i] = rest % (n + 1);
                boolean can = real.contains(Arrays.toString(x));
                if (can != possible(x)) throw new IllegalStateException("the test's own condition is wrong");
                check(can, x);
            }
        }

        Random random = new Random(1697);
        for (int round = 0; round < (search ? 60 : 1500); round++) {
            int n = search ? 6 + random.nextInt(3) : 6 + random.nextInt(50);
            int[] x = wishesOfRandomGraph(n, random.nextInt(n * n / 2), random);
            check(true, x);
            if (search) continue;
            for (int i = random.nextInt(4); i >= 0; i--) x[random.nextInt(n)] += random.nextInt(3);
            check(possible(x), x);
        }
        if (!search) {
            int n = sorts ? 2000 : 100_000;
            check(true, filled(n, 2));
            check(true, filled(n, 1));
            check(true, filled(447, 446));                  // everybody meets everybody: 199,362 wishes
            check(false, filled(447, 447));
            int[] star = filled(n, 1);
            star[n / 2] = n - 1;
            check(true, star);
            star[n / 2] = n + 1;
            check(false, star);
            check(false, 200_000);
            for (int i = 0; i < 4; i++) check(true, wishesOfRandomGraph(n, n, random));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
