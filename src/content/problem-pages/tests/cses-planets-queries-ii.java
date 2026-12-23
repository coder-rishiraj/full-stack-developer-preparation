import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Planets Queries II page (run by `npm run problems:verify`).
 * Small maps are compared with a table of shortest ways that is built by joining pairs (Floyd-Warshall). Large maps
 * have a shape with a formula (circle, line, lasso, comb, star, loops, binary) and shuffled planet numbers, or are
 * random, with short walks, and are compared with a walk that marks what it has seen.
 * Slow rungs: walking (method "walk") skips inputs with more than 100 million steps, where -1 counts as n steps.
 * Climbing along the tails (method "climb") skips inputs whose tail parts add up to more than 100 million steps.
 */
class Tests {
    static final int FAR = 1_000_000;
    static int cases = 0;
    static boolean walks = false, climbs = false;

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
        for (int[] p : ask) if (p[0] < 1 || p[0] > n || p[1] < 1 || p[1] > n) throw new IllegalStateException("bad question");
    }

    static String text(int[] to, int[][] ask) {
        StringBuilder s = new StringBuilder().append(to.length - 1).append(' ').append(ask.length).append('\n');
        for (int x = 1; x < to.length; x++) s.append(to[x]).append(x + 1 < to.length ? ' ' : '\n');
        for (int[] p : ask) s.append(p[0]).append(' ').append(p[1]).append('\n');
        return s.toString();
    }

    static void check(int[] to, int[][] ask, String expected, long climbing) throws Exception {
        legal(to, ask);
        StringTokenizer st = new StringTokenizer(expected);
        long walking = 0;
        while (st.hasMoreTokens()) {
            int answer = Integer.parseInt(st.nextToken());
            walking += answer < 0 ? to.length - 1 : answer;
        }
        if (walks && walking > 100_000_000) return;
        if (climbs && climbing > 100_000_000) return;
        String got = run(text(to, ask));
        if (!same(got, expected)) {
            throw new AssertionError(brief(text(to, ask)) + "expected " + brief(expected) + " but got " + brief(got));
        }
        cases++;
    }

    static void refuse(int[] to, int[][] ask) throws Exception {
        try {
            check(to, ask, "", 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** All shortest ways, worked out by joining two ways at each planet m. */
    static int[][] shortest(int[] to) {
        int n = to.length - 1;
        int[][] d = new int[n + 1][n + 1];
        for (int x = 1; x <= n; x++) {
            for (int y = 1; y <= n; y++) d[x][y] = x == y ? 0 : to[x] == y ? 1 : FAR;
        }
        for (int m = 1; m <= n; m++) {
            for (int x = 1; x <= n; x++) {
                for (int y = 1; y <= n; y++) d[x][y] = Math.min(d[x][y], d[x][m] + d[m][y]);
            }
        }
        return d;
    }

    static void example(String input, String expected) throws Exception {
        StringTokenizer st = new StringTokenizer(input);
        int[] to = new int[Integer.parseInt(st.nextToken()) + 1];
        int[][] ask = new int[Integer.parseInt(st.nextToken())][2];
        for (int x = 1; x < to.length; x++) to[x] = Integer.parseInt(st.nextToken());
        for (int[] p : ask) for (int i = 0; i < 2; i++) p[i] = Integer.parseInt(st.nextToken());
        if (st.hasMoreTokens()) throw new IllegalStateException("the input is too long");
        int[][] d = shortest(to);
        StringBuilder s = new StringBuilder();
        for (int[] p : ask) s.append(d[p[0]][p[1]] >= FAR ? -1 : d[p[0]][p[1]]).append(' ');
        if (!same(s.toString(), expected)) throw new IllegalStateException("bad expected value: " + brief(input));
        check(to, ask, expected, 0);
    }

    /** x leads to x - 1, and 1 leads to c. So 1..c is a circle, and the planets after c are one tail. */
    static int lasso(int c, int a, int b) {
        return a >= b ? a - b : b <= c ? a + c - b : -1;
    }

    static int answer(String shape, int n, int c, int a, int b) {
        if (a == b) return 0;
        switch (shape) {
            case "star": return b == 1 ? 1 : -1;
            case "loops": return -1;
            case "binary":
                for (int steps = 1; steps < 18; steps++) if (a >> steps == b) return steps;
                return -1;
            case "comb": {                                  // half + i leads to i, and 1..half is a lasso
                int half = (n + 1) / 2;
                if (b > half) return -1;
                if (a <= half) return lasso(c, a, b);
                int rest = lasso(c, a - half, b);
                return rest < 0 ? -1 : rest + 1;
            }
            default: return lasso(c, a, b);
        }
    }

    static void big(int n, int q, String shape, Random random) throws Exception {
        int half = (n + 1) / 2;
        int c = shape.equals("circle") ? n : shape.equals("line") ? 1 : 1 + random.nextInt(shape.equals("comb") ? half : n);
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
                case "binary": next = Math.max(1, x / 2); break;
                case "comb": next = x > half ? x - half : x == 1 ? c : x - 1; break;
                default: next = x == 1 ? c : x - 1;
            }
            to[name[x]] = name[next];
        }
        int[][] ask = new int[q][];
        long climbing = 0;
        int[][] d = n <= 40 ? shortest(to) : null;
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int a = i < 2 ? n : 1 + random.nextInt(n), b = i == 0 || i == 2 ? 1 : 1 + random.nextInt(n);
            if (shape.equals("binary") && random.nextBoolean()) b = Math.max(1, a >> random.nextInt(18));
            if (shape.equals("comb") && random.nextInt(4) > 0) b = 1 + random.nextInt(half);
            ask[i] = new int[] {name[a], name[b]};
            int answer = answer(shape, n, c, a, b);
            if (d != null && answer != (d[name[a]][name[b]] >= FAR ? -1 : d[name[a]][name[b]])) {
                throw new IllegalStateException("the references differ: " + shape);
            }
            boolean chain = shape.equals("line") || shape.equals("lasso") || shape.equals("comb");
            if (chain && b > c) climbing += Math.max(0, (a > half && shape.equals("comb") ? a - half : a) - b);
            s.append(answer).append(' ');
        }
        check(to, ask, s.toString(), climbing);
    }

    static void randomMap(int n, int q, Random random) throws Exception {
        int[] to = new int[n + 1], seen = new int[n + 1];
        for (int x = 1; x <= n; x++) to[x] = 1 + random.nextInt(n);
        int[][] ask = new int[q][];
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int a = 1 + random.nextInt(n), b = a;
            if (random.nextInt(4) == 0) b = 1 + random.nextInt(n);
            else for (int j = random.nextInt(200); j > 0; j--) b = to[b];
            ask[i] = new int[] {a, b};
            int x = a, steps = 0;
            while (x != b && seen[x] != i + 1) {
                seen[x] = i + 1;
                x = to[x];
                steps++;
            }
            s.append(x == b ? steps : -1).append(' ');
        }
        check(to, ask, s.toString(), 0);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("walk")) walks = true;
            if (m.getName().equals("climb")) climbs = true;
        }
        refuse(new int[] {0, 0}, new int[][] {{1, 1}});                 // planet 0 does not exist
        refuse(new int[] {0, 2}, new int[][] {{1, 1}});
        refuse(new int[] {0, 1}, new int[][] {{1, 2}});
        refuse(new int[] {0, 1}, new int[][] {{0, 1}});
        refuse(new int[] {0, 1}, new int[0][]);

        example("5 3\n2 3 2 3 2\n1 2\n1 3\n1 4\n", "1 2 -1");         // the CSES example
        example("4 4\n2 3 1 4\n1 3\n3 1\n2 2\n4 1\n", "2 1 0 -1");
        String map = "6 5 2 8 7 8 3 5 3 11 10 10\n";
        example("12 6\n" + map + "1 3\n7 5\n1 8\n4 6\n5 8\n10 2\n", "5 3 2 -1 -1 -1");         // the dry runs
        example("12 8\n" + map + "5 7\n1 4\n12 11\n9 9\n3 3\n8 1\n9 8\n1 9\n", "1 -1 2 0 0 -1 -1 -1");
        example("1 1\n1\n1 1\n", "0");

        Random random = new Random(1160);
        for (int t = 0; t < 600; t++) {                     // all pairs of small random maps
            int n = 1 + random.nextInt(16);
            int[] to = new int[n + 1];
            for (int x = 1; x <= n; x++) to[x] = 1 + random.nextInt(t % 3 == 0 ? n : x);
            if (t % 3 == 1) to[1] = 1 + random.nextInt(n);
            int[][] d = shortest(to), ask = new int[n * n][];
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < ask.length; i++) {
                int a = 1 + i / n, b = 1 + i % n;
                ask[i] = new int[] {a, b};
                s.append(d[a][b] >= FAR ? -1 : d[a][b]).append(' ');
            }
            check(to, ask, s.toString(), 0);
        }
        String[] shapes = {"circle", "line", "lasso", "comb", "star", "loops", "binary"};
        for (int t = 0; t < 350; t++) big(1 + random.nextInt(25), 1 + random.nextInt(30), shapes[t % 7], random);
        for (String shape : shapes) big(3_000, 3_000, shape, random);
        for (String shape : shapes) big(200_000, 200_000, shape, random);
        randomMap(200_000, 200_000, random);
        randomMap(200_000, 500, random);
        big(1, 200_000, "loops", random);
        big(200_000, 1, "line", random);
        System.out.println("PASS " + cases + " cases");
    }
}
