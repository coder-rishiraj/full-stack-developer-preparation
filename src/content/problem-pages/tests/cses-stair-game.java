import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Stair Game page (run by `npm run problems:verify`).
 * Small cases are compared with a bottom-up table over all positions with the same number of balls. Large cases have a
 * known answer: with equal amounts on pairs of even stairs the second player can copy, or push balls on that came from
 * an odd stair. If one more even stair holds balls, the first player empties it and then plays like this.
 * Slow rungs: the recursion without memory (method "wins" with an array) only gets inputs whose balls can make at most
 * 9 single steps down, the search with memory (method "wins" with a list) at most 24.
 */
class Tests {
    static int cases = 0;
    static long mostSteps = Long.MAX_VALUE;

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

    static void guard(int[][] tests) {
        if (tests.length < 1 || tests.length > 200_000) throw new IllegalStateException("bad number of tests");
        long total = 0;
        for (int[] x : tests) {
            if (x.length < 1) throw new IllegalStateException("no stair");
            total += x.length;
            for (int v : x) if (v < 0 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        }
        if (total > 200_000) throw new IllegalStateException("too many numbers");
    }

    /** Bottom-up; a position is one number whose digits (base: number of balls + 1) are the balls on each stair. */
    static boolean reference(int[] x) {
        int n = x.length, base = 1, start = 0;
        for (int v : x) base += v;
        int[] step = new int[n];
        for (int i = 0, power = 1; i < n; i++, power *= base) {
            step[i] = power;
            start += x[i] * power;
        }
        boolean[] win = new boolean[start + 1];
        for (int code = 0; code <= start; code++) {
            int sum = 0;
            for (int s : step) sum += code / s % base;
            if (sum != base - 1) continue;                  // balls never disappear
            for (int i = 1; i < n && !win[code]; i++) {
                int here = code / step[i] % base;
                for (int moved = 1; moved <= here && !win[code]; moved++) {
                    win[code] = !win[code - moved * step[i] + moved * step[i - 1]];
                }
            }
        }
        return win[start];
    }

    static boolean tooLarge(int[] x) {
        long steps = 0;
        for (int i = 1; i < x.length; i++) steps = Math.min(1L << 31, steps + (long) i * x[i]);
        return steps > mostSteps;
    }


    static void compare(int[][] tests, boolean[] first) throws Exception {
        guard(tests);
        if (tests.length != first.length) throw new IllegalStateException("bad expected length");
        for (int[] x : tests) if (tooLarge(x)) return;
        StringBuilder in = new StringBuilder().append(tests.length).append('\n');
        for (int[] x : tests) {
            in.append(x.length).append('\n');
            for (int v : x) in.append(v).append(' ');
            in.append('\n');
        }
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != tests.length) throw new AssertionError("expected " + tests.length + " lines, got " + got.length);
        for (int i = 0; i < got.length; i++) {
            String want = first[i] ? "first" : "second";
            if (!got[i].equals(want)) {
                String shown = tests[i].length > 20 ? tests[i].length + " numbers" : Arrays.toString(tests[i]);
                throw new AssertionError(shown + ": expected " + want + " but got " + got[i]);
            }
        }
        cases += tests.length;
    }

    static void check(boolean first, int... x) throws Exception {
        guard(new int[][] {x});
        long positions = 1;
        for (int v : x) positions = Math.min(1L << 31, positions * (v + 1L));
        if (positions < 100_000 && reference(x) != first) throw new IllegalStateException("bad expected value: " + Arrays.toString(x));
        compare(new int[][] {x}, new boolean[] {first});
    }

    static void refuse(int... x) throws Exception {
        try {
            check(true, x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void shuffle(int[] x, Random random) {
        for (int i = x.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1), h = x[i];
            x[i] = x[j];
            x[j] = h;
        }
    }

    /** Equal amounts on the even stairs 2 and 4, 6 and 8, ...; anything on odd stairs. One more even stair: first. */
    static void pairs(Random random, int evenStairs, int limit) throws Exception {
        int n = 2 * evenStairs + random.nextInt(2);
        int[] x = new int[n];
        for (int i = 0; i < n; i += 2) x[i] = random.nextInt(limit + 1);
        for (int e = 0; e < evenStairs; e++) x[2 * e + 1] = e % 2 == 1 ? x[2 * e - 1] : 1 + random.nextInt(limit);
        compare(new int[][] {x}, new boolean[] {evenStairs % 2 == 1});
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("wins")) mostSteps = m.getParameterTypes()[0].isArray() ? 9 : 24;
        }
        refuse();
        refuse(4, -1);
        refuse(1_000_000_001);

        compare(new int[][] {{0, 2, 1}, {1, 1, 1, 1}, {5, 3}}, new boolean[] {true, false, true});    // the CSES example
        check(true, 0, 2, 1);
        check(false, 1, 1, 1, 1);
        check(true, 5, 3);
        check(false, 1);
        check(false, 7);
        check(false, 0, 0, 0);
        check(false, 4, 0, 2);
        check(false, 0, 1, 0, 1);
        check(true, 0, 1, 0, 2);
        check(true, 2, 0, 0, 1);
        check(false, 0, 0, 0, 0, 1);
        check(true, 0, 1, 2);
        check(false, 0, 0, 3);
        check(false, 0);
        check(true, 0, 1_000_000_000);
        check(false, 1_000_000_000, 0, 1_000_000_000);
        check(false, 0, 1_000_000_000, 0, 1_000_000_000);

        Random random = new Random(57);
        int[][] many = new int[400][];
        boolean[] first = new boolean[many.length];
        for (int i = 0; i < many.length; i++) {
            many[i] = new int[1 + random.nextInt(4)];
            for (int j = 0; j < many[i].length; j++) many[i][j] = 0 + random.nextInt(4);
            first[i] = reference(many[i]);
        }
        compare(many, first);
        int[][] smallest = new int[400][];
        boolean[] firstSmallest = new boolean[smallest.length];
        for (int i = 0; i < smallest.length; i++) {
            int steps;
            do {
                smallest[i] = new int[1 + random.nextInt(5)];
                steps = 0;
                for (int j = 0; j < smallest[i].length; j++) {
                    smallest[i][j] = random.nextInt(4);
                    steps += j * smallest[i][j];
                }
            } while (steps > 9);
            firstSmallest[i] = reference(smallest[i]);
        }
        compare(smallest, firstSmallest);

        for (int limit : new int[] {1, 1_000, 1_000_000_000}) {
            pairs(random, 3, limit);
            pairs(random, 99_999, limit);
            pairs(random, 99_998, limit);
        }
        compare(new int[200_000][1], new boolean[200_000]);
        compare(new int[1][200_000], new boolean[1]);

        System.out.println("PASS " + cases + " cases");
    }
}
