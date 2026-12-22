import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Stick Lengths page (run by `npm run problems:verify`).
 * Expected costs come from the page, from the official tests, from a brute force over every target
 * length (small values), and from a sum over pairs taken from outside in (large n).
 * Slow rungs get smaller inputs: trying every length in the range (method "costOfAnyTarget") takes
 * n * (max - min + 1) steps and is skipped above 3 * 10^7; trying every stick (method
 * "costOfStickTarget") takes n^2 steps and stops at n = 5,000. The others run up to n = 200,000.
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

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static String line(int[] a) {
        StringBuilder in = new StringBuilder().append(a.length).append('\n');
        for (int v : a) in.append(v).append(' ');
        return in.append('\n').toString();
    }

    static void compare(String input, long expected) throws Exception {
        String got = run(input).trim();
        if (!got.equals(Long.toString(expected))) {
            String shown = input.length() <= 200 ? input.replace('\n', '|') : input.substring(0, 200) + "...";
            throw new AssertionError(shown + ": expected " + expected + ", got " + got);
        }
        cases++;
    }

    static int[] equal(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    static int[] random(Random random, int n, int max) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = 1 + random.nextInt(max);
        return a;
    }

    static void check(int[] a, long expected) throws Exception {
        if (a.length < 1 || a.length > 200_000) throw new IllegalStateException("bad test case: n = " + a.length);
        for (int v : a) {
            if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad test case: value " + v);
        }
        long range = (long) Arrays.stream(a).max().getAsInt() - Arrays.stream(a).min().getAsInt() + 1;
        if (has("costOfAnyTarget") && a.length * range > 30_000_000L) return;
        if (has("costOfStickTarget") && a.length > 5_000) return;
        compare(line(a), expected);
    }

    /** Independent brute force: every target from 1 to the largest length. */
    static long everyTarget(int[] a) {
        long best = Long.MAX_VALUE;
        for (int target = 1; target <= Arrays.stream(a).max().getAsInt(); target++) {
            long cost = 0;
            for (int v : a) cost += Math.max(v, target) - Math.min(v, target);
            best = Math.min(best, cost);
        }
        return best;
    }

    /** Lower bound that is also reached: the longest with the shortest, and so on inwards. */
    static long pairs(int[] a) {
        int[] s = a.clone();
        Arrays.sort(s);
        long sum = 0;
        for (int i = 0, j = s.length - 1; i < j; i++, j--) sum += s[j] - s[i];
        return sum;
    }

    static void rejects(int... a) throws Exception {
        try {
            check(a, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    public static void main(String[] args) throws Exception {
        rejects();
        rejects(3, 0);
        rejects(1_000_000_001);
        rejects(new int[200_001]);
        rejects(equal(200_001, 1));

        // The examples and the inputs traced on the page
        check(new int[] {2, 3, 1, 5, 2}, 5);
        check(new int[] {7, 1, 31, 4, 9, 2}, 40);
        check(new int[] {7}, 0);
        check(new int[] {4, 9}, 5);
        check(new int[] {6, 6, 6, 6}, 0);
        check(new int[] {5, 1, 5, 5, 9}, 8);
        check(new int[] {1, 1, 1, 1, 100}, 99);
        check(new int[] {1, 1_000_000_000, 1, 1_000_000_000, 1, 1_000_000_000}, 2_999_999_997L);
        // Official tests stored with the site
        check(equal(10, 1), 0);
        check(new int[] {1, 4, 7, 8, 10, 3, 2, 5, 6, 9}, 25);
        check(new int[] {576256620, 793841203, 607061968, 362964043, 698782696, 775664590, 69510254, 711292185,
                317067848, 711901928}, 1_758_621_869L);
        check(new int[] {1, 2, 3, 4, 5}, 6);
        check(new int[] {1}, 0);
        check(new int[] {3, 4, 4, 4, 4, 4, 4}, 1);
        check(new int[] {1, 1, 1, 2, 2}, 2);
        check(new int[] {1, 4, 5, 100, 100}, 195);

        Random random = new Random(7);
        for (int t = 0; t < 500; t++) {
            int[] a = random(random, 1 + random.nextInt(9), 1 + random.nextInt(30));
            long brute = everyTarget(a);
            if (brute != pairs(a)) throw new IllegalStateException("the two references disagree");
            check(a, brute);
        }
        for (int t = 0; t < 20; t++) {
            int[] a = random(random, 1 + random.nextInt(2_000), t % 2 == 0 ? 1_000_000_000 : 1_000);
            check(a, pairs(a));
        }

        // Large: random, equal, sorted, reversed, and the largest possible cost
        for (int n : new int[] {5_000, 199_999, 200_000}) {
            int[] a = random(random, n, 1_000_000_000);
            check(a, pairs(a));
            check(equal(n, 1_000_000_000), 0);
            for (int i = 0; i < n; i++) a[i] = i + 1;
            check(a, pairs(a));
            for (int i = 0; i < n; i++) a[i] = n - i;
            check(a, pairs(a));
            for (int i = 0; i < n; i++) a[i] = i % 2 == 0 ? 1 : 1_000_000_000;
            check(a, n / 2 * 999_999_999L);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
