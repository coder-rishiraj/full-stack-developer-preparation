import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Planets Queries I page (run by `npm run problems:verify`).
 * Small maps (n <= 10) are compared with a plain walk. Every circle there has a length that divides 2,520, so a
 * long walk may be cut by multiples of 2,520. Large maps have a shape with a formula (circle, line, lasso, star,
 * loops) and shuffled planet numbers, or are random and are walked with a small k.
 * Slow rungs: walking (method "walk") skips inputs with more than 100 million steps. Walking until a planet repeats
 * (method "shorten") skips large inputs whose walks are long.
 */
class Tests {
    static final int DIVISIBLE = 2_520;                     // by every number from 1 to 10
    static int cases = 0;
    static boolean walks = false, shortens = false;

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

    static boolean same(String a, String b) {
        StringTokenizer x = new StringTokenizer(a), y = new StringTokenizer(b);
        if (x.countTokens() != y.countTokens()) return false;
        while (x.hasMoreTokens()) if (!x.nextToken().equals(y.nextToken())) return false;
        return true;
    }

    static String brief(String s) {
        return s.length() <= 200 ? s : s.substring(0, 200) + "...";
    }

    /** The guard: a legal map and legal questions. */
    static void legal(int[] to, int[][] ask) {
        int n = to.length - 1;
        if (n < 1 || n > 200_000 || ask.length < 1 || ask.length > 200_000) throw new IllegalStateException("bad size");
        for (int x = 1; x <= n; x++) if (to[x] < 1 || to[x] > n) throw new IllegalStateException("bad teleporter");
        for (int[] p : ask) {
            if (p[0] < 1 || p[0] > n || p[1] < 0 || p[1] > 1_000_000_000) throw new IllegalStateException("bad question");
        }
    }

    static String text(int[] to, int[][] ask) {
        StringBuilder s = new StringBuilder().append(to.length - 1).append(' ').append(ask.length).append('\n');
        for (int x = 1; x < to.length; x++) s.append(to[x]).append(x + 1 < to.length ? ' ' : '\n');
        for (int[] p : ask) s.append(p[0]).append(' ').append(p[1]).append('\n');
        return s.toString();
    }

    static void check(int[] to, int[][] ask, String expected, boolean longWalks) throws Exception {
        legal(to, ask);
        long steps = 0;
        for (int[] p : ask) steps += p[1];
        if (walks && steps > 100_000_000) return;
        if (shortens && longWalks) return;
        String got = run(text(to, ask));
        if (!same(got, expected)) {
            throw new AssertionError(brief(text(to, ask)) + "expected " + brief(expected) + " but got " + brief(got));
        }
        cases++;
    }

    static void refuse(int[] to, int[][] ask) throws Exception {
        try {
            check(to, ask, "", false);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int plain(int[] to, int x, int k) {
        while (k-- > 0) x = to[x];
        return x;
    }

    /** For n <= 10: after 10 steps the walk is on a circle, and 2,520 steps lead back to the same planet. */
    static int small(int[] to, int x, int k) {
        return plain(to, x, k <= 10 ? k : 10 + (k - 10) % DIVISIBLE);
    }

    static void example(String input, String expected) throws Exception {
        StringTokenizer st = new StringTokenizer(input);
        int[] to = new int[Integer.parseInt(st.nextToken()) + 1];
        int[][] ask = new int[Integer.parseInt(st.nextToken())][2];
        for (int x = 1; x < to.length; x++) to[x] = Integer.parseInt(st.nextToken());
        for (int[] p : ask) for (int i = 0; i < 2; i++) p[i] = Integer.parseInt(st.nextToken());
        if (st.hasMoreTokens() || to.length > 11) throw new IllegalStateException("bad example");
        StringBuilder s = new StringBuilder();
        for (int[] p : ask) s.append(small(to, p[0], p[1])).append(' ');
        if (!same(s.toString(), expected)) throw new IllegalStateException("bad expected value: " + brief(input));
        check(to, ask, expected, false);
    }

    /** A lasso: x leads to x - 1, and 1 leads to c. So 1..c is a circle and the rest is one tail. */
    static int lasso(int c, int x, int k) {
        if (k < x) return x - k;
        int rest = (k - (x - 1)) % c;                       // steps after planet 1
        return rest == 0 ? 1 : c - rest + 1;
    }

    static void big(int n, int q, String shape, Random random) throws Exception {
        int c = shape.equals("circle") ? n : shape.equals("line") ? 1 : 1 + random.nextInt(n);
        int[] name = new int[n + 1];                        // shuffled planet numbers
        for (int x = 1; x <= n; x++) {
            int other = 1 + random.nextInt(x);
            name[x] = name[other];
            name[other] = x;
        }
        int[] to = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            int next;
            switch (shape) {
                case "star": next = 1; break;
                case "loops": next = x; break;
                case "random": next = 1 + random.nextInt(n); break;
                default: next = x == 1 ? c : x - 1;
            }
            to[name[x]] = name[next];
        }
        int[][] ask = new int[q][];
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int x = i < 4 ? n : 1 + random.nextInt(n);
            int limit = shape.equals("random") ? (q <= 40 ? 1_000_000 : 300) : random.nextInt(4) == 0 ? n : 1_000_000_000;
            int k = i == 0 ? limit : i == 1 ? 0 : i == 2 ? Math.min(limit, 1 << 29) : random.nextInt(limit) + 1;
            ask[i] = new int[] {name[x], k};
            int answer;
            switch (shape) {
                case "star": answer = k == 0 ? name[x] : name[1]; break;
                case "loops": answer = name[x]; break;
                case "random": answer = plain(to, name[x], k); break;
                default: answer = name[lasso(c, x, k)];
            }
            if (n <= 10 && answer != small(to, name[x], k)) throw new IllegalStateException("the references differ: " + shape);
            s.append(answer).append(' ');
        }
        boolean tame = shape.equals("star") || shape.equals("loops") || shape.equals("random");
        check(to, ask, s.toString(), !tame && (long) n * q > 100_000_000);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("walk")) walks = true;
            if (m.getName().equals("shorten")) shortens = true;
        }
        refuse(new int[] {0, 0}, new int[][] {{1, 1}});                 // planet 0 does not exist
        refuse(new int[] {0, 2}, new int[][] {{1, 1}});                 // planet 2 does not exist
        refuse(new int[] {0, 1}, new int[][] {{2, 1}});
        refuse(new int[] {0, 1}, new int[][] {{1, -1}});
        refuse(new int[] {0, 1}, new int[][] {{1, 1_000_000_001}});
        refuse(new int[] {0, 1}, new int[0][]);

        example("4 3\n2 1 1 4\n1 2\n3 4\n4 1\n", "1 2 4");             // the CSES example
        example("3 3\n2 3 2\n1 0\n1 1\n1 1000000000\n", "1 2 3");
        String map = "2 3 4 5 3 4 6 8 8 9\n";
        example("10 3\n" + map + "1 4\n7 10\n10 1\n", "5 3 9");         // the dry runs
        example("10 1\n" + map + "7 1000000000\n", "3");
        example("10 6\n" + map + "6 0\n7 2\n5 3\n10 1000000000\n8 1000000000\n1 536870912\n", "6 4 5 8 8 3");
        example("10 3\n" + map + "1 1\n1 2\n1 5\n", "2 3 3");
        example("1 2\n1\n1 0\n1 1000000000\n", "1 1");

        Random random = new Random(1750);
        String[] shapes = {"circle", "line", "lasso", "star", "loops"};
        for (int t = 0; t < 600; t++) {                     // random small maps, small and huge k
            int n = 1 + random.nextInt(10), limit = t % 2 == 0 ? 25 : 1_000_000_001;
            int[] to = new int[n + 1];
            for (int x = 1; x <= n; x++) to[x] = 1 + random.nextInt(n);
            int[][] ask = new int[1 + random.nextInt(20)][];
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < ask.length; i++) {
                ask[i] = new int[] {1 + random.nextInt(n), random.nextInt(limit)};
                s.append(small(to, ask[i][0], ask[i][1])).append(' ');
            }
            check(to, ask, s.toString(), false);
        }
        for (int t = 0; t < 200; t++) big(1 + random.nextInt(10), 1 + random.nextInt(20), shapes[t % 5], random);
        for (String shape : shapes) big(3_000, 3_000, shape, random);
        big(200_000, 40, "random", random);
        big(200_000, 200_000, "random", random);
        for (String shape : shapes) big(200_000, 200_000, shape, random);
        big(1, 200_000, "loops", random);
        big(200_000, 1, "circle", random);
        System.out.println("PASS " + cases + " cases");
    }
}
