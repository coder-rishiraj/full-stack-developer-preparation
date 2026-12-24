import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Nim Game II page (run by `npm run problems:verify`).
 * Small cases are compared with a bottom-up table over all positions. Large cases have a known answer that does not use
 * the general formula of the page: with equal pairs of heaps the second player copies every move in the partner heap;
 * with one more heap of 1 to 3 sticks the first player takes that heap away and then copies. A single heap is lost
 * exactly for multiples of 4, because each move can be answered so that the two moves together take 4 sticks.
 * Slow rungs: the search over all positions (method "wins") only gets inputs with at most 15,000 positions, the table
 * over all heap sizes (method "grundyTable") only heaps with at most 1,000,000 sticks.
 */
class Tests {
    static int cases = 0;
    static long mostPositions = Long.MAX_VALUE;             // for the search over all positions
    static int largest = Integer.MAX_VALUE;                 // for the table over all heap sizes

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
            if (x.length < 1) throw new IllegalStateException("no heap");
            total += x.length;
            for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        }
        if (total > 200_000) throw new IllegalStateException("too many numbers");
    }

    /** Bottom-up over all positions with at most x[i] in heap i; a position is one number in mixed base. */
    static boolean reference(int[] x) {
        int n = x.length, size = 1;
        int[] step = new int[n];
        for (int i = 0; i < n; i++) {
            step[i] = size;
            size *= x[i] + 1;
        }
        boolean[] win = new boolean[size];
        for (int code = 1; code < size; code++) {
            for (int i = 0; i < n && !win[code]; i++) {
                int here = code / step[i] % (x[i] + 1);
                for (int take = 1; take <= Math.min(3, here) && !win[code]; take++) win[code] = !win[code - take * step[i]];
            }
        }
        return win[size - 1];
    }

    static boolean tooLarge(int[] x) {
        long positions = 1;
        for (int v : x) {
            if (v > largest) return true;
            positions = Math.min(1L << 31, positions * (v + 1L));
        }
        return positions > mostPositions;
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

    /** Heaps in equal pairs: the second player answers in the partner heap. One more heap: the first player takes it. */
    static void pairs(Random random, int n, int limit) throws Exception {
        int[] x = new int[n];
        for (int i = 0; i + 1 < n; i += 2) x[i] = x[i + 1] = 1 + random.nextInt(limit);
        if (n % 2 == 1) x[n - 1] = 1 + random.nextInt(3);
        shuffle(x, random);
        compare(new int[][] {x}, new boolean[] {n % 2 == 1});
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("wins")) mostPositions = 15_000;
            if (m.getName().equals("grundyTable")) largest = 1_000_000;
        }
        refuse();
        refuse(4, 0);
        refuse(1_000_000_001);

        compare(new int[][] {{5, 7, 2, 5}, {4, 1}, {4, 4, 4}}, new boolean[] {true, true, false});    // the CSES example
        check(true, 5, 7, 2, 5);
        check(true, 4, 1);
        check(false, 4, 4, 4);
        check(false, 5, 2, 3);
        check(false, 1, 2, 3);
        check(true, 1, 1, 2);
        check(true, 1);
        check(false, 4);
        check(true, 5);
        check(false, 8);
        check(false, 1, 5);
        check(true, 6, 7);
        check(false, 1_000_000_000);
        check(true, 999_999_999);
        check(false, 1_000_000_000, 1_000_000_000);
        check(false, 1_000_000_000, 4);
        check(false, 999_999_999, 3);

        Random random = new Random(57);
        int[][] many = new int[400][];
        boolean[] first = new boolean[many.length];
        for (int i = 0; i < many.length; i++) {
            many[i] = new int[1 + random.nextInt(4)];
            for (int j = 0; j < many[i].length; j++) many[i][j] = 1 + random.nextInt(10);
            first[i] = reference(many[i]);
        }
        compare(many, first);

        for (int limit : new int[] {5, 1_000, 1_000_000_000}) {
            pairs(random, 6, limit);
            pairs(random, 200_000, limit);
            pairs(random, 199_999, limit);
        }
        int[][] single = new int[200_000][1];
        boolean[] firstSingle = new boolean[single.length];
        for (int i = 0; i < single.length; i++) {
            single[i][0] = 1 + random.nextInt(i % 2 == 0 ? 1_000_000_000 : 1_000);
            firstSingle[i] = single[i][0] % 4 != 0;
        }
        compare(single, firstSingle);

        System.out.println("PASS " + cases + " cases");
    }
}
