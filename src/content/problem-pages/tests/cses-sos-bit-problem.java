import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the SOS Bit Problem page (run by `npm run problems:verify`).
 * Every input is compared with a reference that looks at the elements one by one: all lines for lists with
 * up to 3,000 elements, 200 random lines for longer ones. For the longer lists, all lines together are also
 * checked: the sum of "inside" over the list equals the sum of "around".
 * Slow rungs: the pair loop (method "compareWithAll") only gets n up to 3,000. The submask walk
 * (method "overSubmasks") only gets inputs for which the walks have at most 50 million steps together.
 */
class Tests {
    static int cases = 0;
    static boolean pairs = false, walks = false;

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

    /** The program's output as numbers, whatever the spaces and line ends are. */
    static int[] answer(int n, int[] values) throws Exception {
        StringBuilder sb = new StringBuilder().append(n).append('\n');
        for (int i = 0; i < values.length; i++) sb.append(i > 0 ? " " : "").append(values[i]);
        StringTokenizer st = new StringTokenizer(run(sb.append('\n').toString()));
        int[] got = new int[st.countTokens()];
        for (int i = 0; i < got.length; i++) got[i] = Integer.parseInt(st.nextToken());
        return got;
    }

    static int[] reference(int[] x, int i) {
        int inside = 0, around = 0, shared = 0;
        for (int y : x) {
            int common = Integer.bitCount(x[i] & y);
            if (common == Integer.bitCount(y)) inside++;
            if (common == Integer.bitCount(x[i])) around++;
            if (common > 0) shared++;
        }
        return new int[] {inside, around, shared};
    }

    /** Steps of Approach 2: one walk over the 1-bits and two over the 0-bits for each different value. */
    static long walkSteps(int[] x) {
        int bits = 32 - Integer.numberOfLeadingZeros(Arrays.stream(x).max().getAsInt());
        long steps = 0;
        for (int v : Arrays.stream(x).distinct().toArray()) {
            int ones = Integer.bitCount(v);
            steps += (1L << ones) + 2 * (1L << (bits - ones));
        }
        return steps;
    }

    static void check(int... x) throws Exception {
        int n = x.length;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad n: " + n);
        for (int v : x) if (v < 1 || v > 1_000_000) throw new IllegalStateException("bad value: " + v);
        if (pairs && n > 3_000) return;
        if (walks && walkSteps(x) > 50_000_000) return;
        int[] got = answer(n, x);
        if (got.length != 3 * n) throw new AssertionError("expected " + 3 * n + " numbers, got " + got.length);
        Random random = new Random(n);
        int lines = n <= 3_000 ? n : 200;
        for (int t = 0; t < lines; t++) {
            int i = n <= 3_000 ? t : random.nextInt(n);
            int[] want = reference(x, i), line = Arrays.copyOfRange(got, 3 * i, 3 * i + 3);
            if (!Arrays.equals(want, line)) {
                throw new AssertionError("n = " + n + ", element " + x[i] + ": expected "
                        + Arrays.toString(want) + " but got " + Arrays.toString(line));
            }
        }
        long inside = 0, around = 0;
        for (int i = 0; i < n; i++) {
            inside += got[3 * i];
            around += got[3 * i + 1];
        }
        if (inside != around) throw new AssertionError("each pair must be counted from both sides");
        cases++;
    }

    static void expect(int[] x, int... want) throws Exception {
        if (want.length != 3 * x.length) throw new IllegalStateException("bad expected values");
        for (int i = 0; i < x.length; i++) {
            if (!Arrays.equals(reference(x, i), Arrays.copyOfRange(want, 3 * i, 3 * i + 3))) {
                throw new IllegalStateException("bad expected line for element " + x[i]);
            }
        }
        check(x);
    }

    static void refuse(int... x) throws Exception {
        try {
            check(x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] random(Random random, int n, int max) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(max);
        return x;
    }

    static int[] same(int n, int value) {
        int[] x = new int[n];
        Arrays.fill(x, value);
        return x;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("compareWithAll")) pairs = true;
            if (m.getName().equals("overSubmasks")) walks = true;
        }
        refuse();
        refuse(0);
        refuse(3, 1_000_001);
        refuse(-1);
        refuse(new int[200_001]);

        expect(new int[] {3, 7, 2, 9, 2}, 3, 2, 5, 4, 1, 5, 2, 4, 4, 1, 1, 3, 2, 4, 4);   // the CSES example
        expect(new int[] {6, 3, 1, 3, 4}, 2, 1, 4, 3, 2, 4, 1, 3, 3, 3, 2, 4, 1, 2, 2);   // Example 2
        // Edge cases
        expect(new int[] {1}, 1, 1, 1);
        expect(new int[] {1_000_000}, 1, 1, 1);
        expect(new int[] {5, 5, 5}, 3, 3, 3, 3, 3, 3, 3, 3, 3);
        expect(new int[] {1, 2, 4}, 1, 1, 1, 1, 1, 1, 1, 1, 1);
        expect(new int[] {7, 1}, 2, 1, 2, 1, 2, 2);
        expect(new int[] {8, 7}, 1, 1, 1, 1, 1, 1);
        expect(new int[] {1_000_000, 1}, 1, 1, 1, 1, 1, 1);
        check(1_000_000, 999_999, 524_288, 524_287, 1);

        // The official CSES test, with its expected output
        expect(new int[] {
            62, 54, 37, 59, 17, 83, 39, 79, 93, 31, 100, 21, 66, 92, 11, 83, 40, 7, 70, 35,
            41, 81, 81, 67, 84, 60, 47, 96, 80, 32, 70, 92, 46, 27, 21, 7, 53, 62, 58, 5,
            41, 66, 62, 68, 64, 20, 29, 46, 92, 80, 32, 80, 62, 44, 80, 55, 78, 56, 65, 85,
            22, 98, 53, 53, 78, 6, 50, 74, 46, 90, 81, 49, 76, 73, 36, 56, 57, 26, 7, 14,
            6, 18, 82, 20, 96, 84, 88, 56, 43, 61, 89, 94, 43, 75, 16, 64, 35, 7, 36, 68
        },
            29, 4, 97, 13, 6, 96, 6, 8, 85, 23, 1, 96, 2, 22, 72, 19, 2, 94, 15, 3,
            92, 26, 1, 97, 31, 1, 98, 21, 1, 94, 11, 1, 94, 7, 11, 89, 4, 16, 73, 18,
            5, 96, 1, 9, 80, 19, 2, 94, 3, 22, 62, 7, 9, 84, 10, 6, 88, 4, 8, 82,
            5, 8, 78, 12, 8, 88, 12, 8, 88, 6, 5, 87, 13, 8, 90, 13, 6, 94, 27, 1,
            93, 6, 4, 79, 7, 21, 73, 2, 41, 41, 10, 6, 88, 18, 5, 96, 12, 8, 88, 6,
            3, 89, 7, 11, 89, 7, 9, 84, 16, 5, 95, 29, 4, 97, 11, 6, 94, 1, 20, 74,
            5, 8, 78, 4, 16, 73, 29, 4, 97, 4, 17, 77, 2, 42, 42, 3, 26, 78, 8, 4,
            91, 12, 8, 88, 18, 5, 96, 7, 21, 73, 2, 41, 41, 7, 21, 73, 29, 4, 97, 6,
            11, 81, 7, 21, 73, 30, 1, 98, 15, 4, 95, 7, 12, 83, 3, 13, 71, 22, 2, 97,
            7, 9, 89, 9, 1, 92, 16, 5, 95, 16, 5, 95, 15, 4, 95, 2, 26, 73, 5, 9,
            92, 5, 7, 84, 12, 8, 88, 15, 2, 94, 12, 8, 88, 5, 8, 85, 5, 9, 91, 4,
            5, 87, 4, 21, 72, 7, 12, 83, 12, 3, 90, 3, 11, 86, 7, 9, 84, 3, 14, 83,
            2, 26, 73, 2, 19, 80, 11, 5, 90, 3, 26, 78, 6, 4, 79, 13, 8, 90, 8, 8,
            85, 7, 12, 83, 10, 4, 87, 27, 1, 96, 15, 2, 94, 34, 1, 98, 10, 4, 87, 10,
            2, 93, 1, 52, 52, 2, 42, 42, 4, 8, 82, 7, 9, 84, 4, 21, 72, 4, 17, 77);

        Random random = new Random(1654);
        for (int t = 0; t < 400; t++) check(random(random, 1 + random.nextInt(12), 1 + random.nextInt(16)));
        for (int t = 0; t < 100; t++) check(random(random, 1 + random.nextInt(300), 1 + random.nextInt(2_000)));
        for (int t = 0; t < 5; t++) check(random(random, 1 + random.nextInt(8), 1_000_000));
        check(random(random, 3_000, 1_000_000));
        // The largest lists: random, all different, few different values, all the same
        check(random(random, 200_000, 1_000_000));
        check(random(random, 200_000, 1_000));
        int[] different = new int[200_000];
        for (int i = 0; i < different.length; i++) different[i] = 1_000_000 - i;
        check(different);
        check(same(200_000, 1));
        check(same(200_000, 1_000_000));
        check(same(200_000, 524_287));
        System.out.println("PASS " + cases + " cases");
    }
}
