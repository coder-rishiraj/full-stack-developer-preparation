import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Same Sum Subsets page (run by `npm run problems:verify`).
 * Any valid answer is accepted: both subsets are not empty, use every element at most as often as it is
 * given, and have the same sum. IMPOSSIBLE is wrong for every legal input, because the sum of all elements
 * is at most 2^n - 2. The checker itself is tested with wrong answers.
 * Slow rungs: three choices per element (method "split") gets up to 13 elements, every subset with a map
 * (HashMap, no method "collect") up to 18, and halves with three choices (method "collect") up to 24.
 */
class Tests {
    static int cases = 0;
    static int most = 40;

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

    /** Null if the output is a valid answer, otherwise what is wrong with it. */
    static String problem(long[] x, String output) {
        Map<Long, Integer> left = new HashMap<>();
        for (long v : x) left.merge(v, 1, Integer::sum);
        StringTokenizer st = new StringTokenizer(output);
        long[] sums = new long[2];
        try {
            for (int part = 0; part < 2; part++) {
                int size = Integer.parseInt(st.nextToken());
                if (size < 1) return "an empty subset";
                for (int i = 0; i < size; i++) {
                    long v = Long.parseLong(st.nextToken());
                    if (left.merge(v, -1, Integer::sum) < 0) return v + " is not given, or used too often";
                    sums[part] += v;
                }
            }
        } catch (RuntimeException e) {
            return "not two sizes with their elements";
        }
        if (st.hasMoreTokens()) return "too much output";
        return sums[0] == sums[1] ? null : "sums " + sums[0] + " and " + sums[1];
    }

    static void check(long... x) throws Exception {
        int n = x.length;
        if (n < 3 || n > 40) throw new IllegalStateException("bad n: " + n);
        long total = 0;
        for (long v : x) {
            if (v < 1 || v > 1L << 40) throw new IllegalStateException("bad element: " + v);
            total += v;
        }
        if (total > (1L << n) - 2) throw new IllegalStateException("the sum is too large: " + total);
        if (n > most) return;
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (long v : x) in.append(v).append(' ');
        String got = run(in.append('\n').toString()), wrong = problem(x, got);
        if (wrong != null) throw new AssertionError(in + "got " + got + "wrong: " + wrong);
        cases++;
    }

    static void refuse(long... x) throws Exception {
        try {
            check(x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(x));
    }

    static void badAnswer(String output, long... x) {
        if (problem(x, output) == null) throw new AssertionError("a wrong answer was accepted: " + output);
    }

    static long[] shuffled(Random random, long[] x) {
        List<Long> list = new ArrayList<>();
        for (long v : x) list.add(v);
        Collections.shuffle(list, random);
        long[] y = new long[x.length];
        for (int i = 0; i < y.length; i++) y[i] = list.get(i);
        return y;
    }

    /** 1, 2, 4, ..., with the last element one smaller: exactly one pair of subsets has the same sum. */
    static long[] powers(int n) {
        long[] x = new long[n];
        for (int i = 0; i < n; i++) x[i] = 1L << i;
        x[n - 1]--;
        return x;
    }

    /** n consecutive numbers with the largest sum that is allowed. */
    static long[] consecutive(int n) {
        long first = ((1L << n) - 2 - n * (n - 1L) / 2) / n;
        long[] x = new long[n];
        for (int i = 0; i < n; i++) x[i] = first + i;
        return x;
    }

    public static void main(String[] args) throws Exception {
        boolean halves = false, split = false, search = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("split")) split = true;
            if (m.getName().equals("collect")) halves = true;
            if (m.getName().equals("countUpTo")) search = true;
        }
        if (!search) most = split ? 13 : halves ? 24 : 18;

        refuse(1, 2);
        refuse(1, 2, 4);
        refuse(0, 1, 2);
        refuse(new long[41]);
        long[] example = {1, 2, 3, 5, 7, 8};
        if (problem(example, "2\n2 3\n1\n5\n") != null) throw new AssertionError("the official answer was refused");
        badAnswer("IMPOSSIBLE\n", example);
        badAnswer("1\n5\n1\n5\n", example);
        badAnswer("2\n2 3\n1\n7\n", example);
        badAnswer("0\n\n0\n\n", example);
        badAnswer("1\n4\n2\n1 3\n", example);
        badAnswer("2\n2 3\n1\n5\n1\n", example);
        badAnswer("2\n3 5\n2\n8 1\n", example);

        // Examples, dry runs, edge cases, small official tests
        check(example);
        check(3, 2, 5, 1, 7, 8);
        check(1, 2, 3);
        check(3, 1, 2);
        check(1, 1, 1);
        check(2, 2, 1);
        check(1, 2, 4, 7);
        check(2, 3, 4, 5);
        for (int n = 3; n <= 40; n++) check(powers(n));
        for (int n = 4; n <= 40; n += 3) check(consecutive(n));

        Random random = new Random(3425);
        for (int n : new int[] {5, 9, 13, 18, 24, 31, 40}) {
            check(shuffled(random, powers(n)));
            check(shuffled(random, consecutive(n)));
        }
        for (int r = 0; r < 400; r++) {
            int n = 3 + random.nextInt(9);
            long[] x = new long[n];
            Arrays.fill(x, 1);
            long spare = (1L << n) - 2 - n;
            for (int i = 0; i < n; i++) {
                long more = (long) (random.nextDouble() * spare * (r % 2 == 0 ? 0.5 : 1));
                x[i] += more;
                spare -= more;
            }
            check(shuffled(random, x));
        }
        for (int r = 0; r < 4; r++) {
            long[] x = new long[40];
            for (int i = 0; i < 40; i++) x[i] = 1 + Math.floorMod(random.nextLong(), r < 2 ? 2_000_000L : (1L << 40) / 41);
            check(x);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
