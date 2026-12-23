import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Planets Cycles page (run by `npm run problems:verify`).
 * The answer for x is the number of different planets that can be reached from x, x included. Small maps are
 * compared with a table "y can be reached from x" that is built by joining pairs. Large maps have a shape with a
 * formula and shuffled planet numbers. Large random maps have short walks and are compared with a plain walk.
 * Slow rungs: walking from each planet (method "walk") skips inputs whose answers add up to more than 100 million.
 * Walking to the circle (method "toCircle") skips inputs whose tails add up to more than 100 million.
 */
class Tests {
    static int cases = 0;
    static boolean walks = false, tails = false;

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

    static String text(int[] to) {
        StringBuilder s = new StringBuilder().append(to.length - 1).append('\n');
        for (int x = 1; x < to.length; x++) s.append(to[x]).append(x + 1 < to.length ? ' ' : '\n');
        return s.toString();
    }

    /** The guard: a legal map. */
    static void legal(int[] to) {
        int n = to.length - 1;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad size");
        for (int x = 1; x <= n; x++) if (to[x] < 1 || to[x] > n) throw new IllegalStateException("bad teleporter");
    }

    /** tailSum = how many steps all planets together need to reach a circle. */
    static void check(int[] to, String expected, long tailSum) throws Exception {
        legal(to);
        StringTokenizer st = new StringTokenizer(expected);
        long sum = 0;
        while (st.hasMoreTokens()) sum += Integer.parseInt(st.nextToken());
        if (walks && sum > 100_000_000) return;
        if (tails && tailSum > 100_000_000) return;
        String got = run(text(to));
        if (!same(got, expected)) {
            throw new AssertionError(brief(text(to)) + "expected " + brief(expected) + " but got " + brief(got));
        }
        cases++;
    }

    static void refuse(int... to) throws Exception {
        try {
            check(to, "", 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** Counts the planets that can be reached from each planet. Joins pairs of ways, does not walk. */
    static String reach(int[] to) {
        int n = to.length - 1;
        boolean[][] reach = new boolean[n + 1][n + 1];
        for (int x = 1; x <= n; x++) reach[x][x] = reach[x][to[x]] = true;
        for (int m = 1; m <= n; m++) {
            for (int x = 1; x <= n; x++) {
                for (int y = 1; y <= n; y++) if (reach[x][m] && reach[m][y]) reach[x][y] = true;
            }
        }
        StringBuilder s = new StringBuilder();
        for (int x = 1; x <= n; x++) {
            int count = 0;
            for (int y = 1; y <= n; y++) if (reach[x][y]) count++;
            s.append(count).append(' ');
        }
        return s.toString();
    }

    static void example(String input, String expected) throws Exception {
        StringTokenizer st = new StringTokenizer(input);
        int[] to = new int[Integer.parseInt(st.nextToken()) + 1];
        for (int x = 1; x < to.length; x++) to[x] = Integer.parseInt(st.nextToken());
        if (st.hasMoreTokens()) throw new IllegalStateException("the input is too long");
        if (!same(reach(to), expected)) throw new IllegalStateException("bad expected value: " + brief(input));
        check(to, expected, 0);
    }

    static void big(int n, String shape, Random random) throws Exception {
        int[] name = new int[n + 1];                        // shuffled planet numbers
        for (int x = 1; x <= n; x++) {
            int other = 1 + random.nextInt(x);
            name[x] = name[other];
            name[other] = x;
        }
        int[] to = new int[n + 1], answer = new int[n + 1];
        long tailSum = 0;
        int first = 1, c = 1, last = 0;                     // the current block first..last of "lassos"
        int bend = 1 + random.nextInt(n);
        for (int x = 1; x <= n; x++) {
            int next = x, count = 1, tail = 0;
            switch (shape) {
                case "circle": next = x == 1 ? n : x - 1; count = n; break;
                case "line": next = Math.max(1, x - 1); count = x; tail = x - 1; break;
                case "lasso": next = x == 1 ? bend : x - 1; count = Math.max(bend, x); tail = count - bend; break;
                case "star": next = 1; tail = x == 1 ? 0 : 1; count = 1 + tail; break;
                case "loops": break;
                case "pairs": next = x % 2 == 0 ? x - 1 : Math.min(n, x + 1); count = x == n && n % 2 == 1 ? 1 : 2; break;
                case "binary": next = Math.max(1, x / 2); count = 32 - Integer.numberOfLeadingZeros(x); tail = count - 1; break;
                case "lassos":
                    if (x > last) {
                        first = x;
                        last = Math.min(n, x + random.nextInt(1_000));
                        c = 1 + random.nextInt(last - first + 1);
                    }
                    next = x == first ? first + c - 1 : x - 1;
                    count = Math.max(c, x - first + 1);
                    tail = count - c;
                    break;
                default: throw new IllegalStateException(shape);
            }
            to[name[x]] = name[next];
            answer[name[x]] = count;
            tailSum += tail;
        }
        StringBuilder s = new StringBuilder();
        for (int x = 1; x <= n; x++) s.append(answer[x]).append(' ');
        if (n <= 40 && !same(reach(to), s.toString())) throw new IllegalStateException("the references differ: " + shape);
        check(to, s.toString(), tailSum);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("walk")) walks = true;
            if (m.getName().equals("toCircle")) tails = true;
        }
        refuse(0);                                          // no planets
        refuse(0, 0);                                       // planet 0 does not exist
        refuse(0, 2);
        refuse(0, 1, 3);

        example("5\n2 4 3 1 4\n", "3 3 1 3 4");             // the CSES example
        example("4\n2 3 4 4\n", "4 3 2 1");
        example("9\n4 7 4 6 5 2 6 2 8\n", "5 3 5 4 1 3 3 4 5");         // the dry runs
        example("1\n1\n", "1");
        example("4\n1 2 3 4\n", "1 1 1 1");
        example("5\n2 3 4 5 1\n", "5 5 5 5 5");
        example("5\n1 1 2 3 4\n", "1 2 3 4 5");
        example("4\n2 1 1 2\n", "2 2 3 3");
        example("7\n2 3 2 5 4 4 6\n", "3 2 2 2 2 3 4");

        Random random = new Random(1751);
        for (int t = 0; t < 1_000; t++) {
            int n = 1 + random.nextInt(25);
            int[] to = new int[n + 1];
            for (int x = 1; x <= n; x++) to[x] = 1 + random.nextInt(n);
            check(to, reach(to), 0);
        }
        String[] shapes = {"circle", "line", "lasso", "star", "loops", "pairs", "binary", "lassos"};
        for (int t = 0; t < 400; t++) big(1 + random.nextInt(25), shapes[t % 8], random);
        for (String shape : shapes) big(5_000, shape, random);
        for (String shape : shapes) big(200_000, shape, random);

        int n = 200_000;                                    // a large random map
        int[] to = new int[n + 1], seen = new int[n + 1];
        for (int x = 1; x <= n; x++) to[x] = 1 + random.nextInt(n);
        StringBuilder s = new StringBuilder();
        for (int x = 1; x <= n; x++) {
            int count = 0;
            for (int y = x; seen[y] != x; y = to[y]) {
                seen[y] = x;
                count++;
            }
            s.append(count).append(' ');
        }
        check(to, s.toString(), 0);
        System.out.println("PASS " + cases + " cases");
    }
}
