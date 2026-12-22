import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Missing Coin Sum page (run by `npm run problems:verify`).
 * Expected answers come from the page, from the official tests, from a brute force that tries for
 * each sum whether some subset makes it, and for large inputs from how the input was built.
 * Slow rungs get smaller inputs: the list of all subset sums (method "allSubsetSums") has 2^n
 * entries and stops at n = 18; the table of sums (method "reachableSums") takes n * total steps
 * and is skipped above 3 * 10^7. The others run up to n = 200,000.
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
        if (has("allSubsetSums") && a.length > 18) return;
        if (has("reachableSums") && Arrays.stream(a).asLongStream().sum() * a.length > 30_000_000L) return;
        compare(line(a), expected);
    }

    /** Can some subset of a[i..] add up to exactly this sum? */
    static boolean canMake(int[] a, int i, long sum) {
        if (sum == 0) return true;
        if (sum < 0 || i == a.length) return false;
        return canMake(a, i + 1, sum - a[i]) || canMake(a, i + 1, sum);
    }

    static long brute(int[] a) {
        long sum = 1;
        while (canMake(a, 0, sum)) sum++;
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
        check(new int[] {2, 9, 1, 2, 7}, 6);
        check(new int[] {3, 1, 20, 8, 1, 2}, 16);
        check(new int[] {1}, 2);
        check(new int[] {5}, 1);
        check(new int[] {1, 1, 1, 1}, 5);
        check(new int[] {1, 2, 4, 8}, 16);
        check(new int[] {1, 2, 5}, 4);
        check(new int[] {1, 3}, 2);
        check(new int[] {1_000_000_000}, 1);
        // Official tests stored with the site
        check(new int[] {2, 1, 4, 3}, 11);
        check(new int[] {2, 2, 2, 2}, 1);
        check(new int[] {1, 9, 9, 1, 2, 2}, 7);
        check(new int[] {1, 1, 1, 1, 1, 1, 1, 1, 2, 7}, 18);
        check(new int[] {1, 1}, 3);
        int[] powers = new int[60];
        for (int i = 0; i < 60; i++) powers[i] = i < 30 ? 1 << i : 1_000_000_000;
        check(powers, 31_073_741_824L);
        int[] smaller = Arrays.copyOf(powers, 32);           // the first total above the int range
        check(smaller, 3_073_741_824L);

        Random random = new Random(7);
        for (int t = 0; t < 600; t++) {
            int[] a = random(random, 1 + random.nextInt(9), 1 + random.nextInt(12));
            check(a, brute(a));
        }
        for (int t = 0; t < 60; t++) {
            // each coin is at most reach + 1, so every sum up to the total works; then one gap
            int n = 1 + random.nextInt(t < 30 ? 17 : 500);
            int[] a = new int[n + 1];
            long reach = 0;
            for (int i = 0; i < n; i++) {
                a[i] = 1 + random.nextInt((int) Math.min(reach + 1, 40));
                reach += a[i];
            }
            a[n] = (int) reach + 2;
            for (int i = n; i > 0; i--) {
                int j = random.nextInt(i + 1), x = a[i];
                a[i] = a[j];
                a[j] = x;
            }
            check(a, reach + 1);
        }

        // Large: all ones, the largest total, values 1..n, no 1 at all, a gap at the very end
        check(equal(200_000, 1), 200_001);
        check(equal(200_000, 1_000_000_000), 1);
        check(equal(200_000, 2), 1);
        int[] a = equal(200_000, 1_000_000_000);
        for (int i = 0; i < 30; i++) a[199_999 - 7 * i] = 1 << i;
        check(a, (1L << 30) - 1 + 199_970L * 1_000_000_000 + 1);
        for (int i = 0; i < 200_000; i++) a[i] = 200_000 - i;
        check(a, 200_000L * 200_001 / 2 + 1);
        a = equal(200_000, 1);
        a[0] = 200_001;
        check(a, 200_000);
        a[0] = 200_000;
        check(a, 400_000);
        System.out.println("PASS " + cases + " cases");
    }
}
