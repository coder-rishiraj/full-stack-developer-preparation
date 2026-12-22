import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Tasks and Deadlines page (run by `npm run problems:verify`).
 * Expected rewards come from the page, from the official tests, from a brute force over all orders
 * (next permutation, n up to 6), from n^2 pair counting (medium n) and from formulas (large n).
 * Slow rungs get smaller inputs: the search over all orders (method "tryOrders") builds n! orders and
 * stops at n = 10; the table over all sets (method "bestForAll") takes n * 2^n steps and stops at
 * n = 16. The sorting programs run up to n = 200,000.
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

    static void compare(String input, long expected) throws Exception {
        String got = run(input).trim();
        if (!got.equals(Long.toString(expected))) {
            String shown = input.length() <= 200 ? input.replace('\n', '|') : input.substring(0, 200) + "...";
            throw new AssertionError(shown + ": expected " + expected + ", got " + got);
        }
        cases++;
    }

    /** The numbers are duration, deadline, duration, deadline, ... as in the input. */
    static void check(long expected, int... a) throws Exception {
        int n = a.length / 2;
        if (a.length % 2 != 0 || n < 1 || n > 200_000) throw new IllegalStateException("bad test case: n = " + n);
        for (int v : a) {
            if (v < 1 || v > 1_000_000) throw new IllegalStateException("bad test case: value " + v);
        }
        if (has("tryOrders") && n > 10 || has("bestForAll") && n > 16) return;
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int i = 0; i < n; i++) in.append(a[2 * i]).append(' ').append(a[2 * i + 1]).append('\n');
        compare(in.toString(), expected);
    }

    /** Independent brute force: all permutations in lexicographic order. */
    static long everyOrder(int[] a) {
        int n = a.length / 2;
        int[] order = new int[n];
        for (int i = 0; i < n; i++) order[i] = i;
        long best = Long.MIN_VALUE;
        while (true) {
            long time = 0, reward = 0;
            for (int i : order) {
                time += a[2 * i];
                reward += a[2 * i + 1] - time;
            }
            best = Math.max(best, reward);
            int i = n - 2;
            while (i >= 0 && order[i] > order[i + 1]) i--;
            if (i < 0) return best;
            int j = n - 1;
            while (order[j] < order[i]) j--;
            int x = order[i];
            order[i] = order[j];
            order[j] = x;
            for (int l = i + 1, r = n - 1; l < r; l++, r--) {
                x = order[l];
                order[l] = order[r];
                order[r] = x;
            }
        }
    }

    /** Of any two tasks, one delays the other. The cheapest delay is the shorter duration. */
    static long byPairs(int[] a) {
        long reward = 0;
        for (int i = 0; i < a.length; i += 2) {
            reward += a[i + 1] - a[i];
            for (int j = 0; j < i; j += 2) reward -= Math.min(a[i], a[j]);
        }
        return reward;
    }

    static int[] equal(int n, int duration, int deadline) {
        int[] a = new int[2 * n];
        for (int i = 0; i < 2 * n; i++) a[i] = i % 2 == 0 ? duration : deadline;
        return a;
    }

    static int[] random(Random random, int n, int maxDuration, int maxDeadline) {
        int[] a = new int[2 * n];
        for (int i = 0; i < 2 * n; i++) a[i] = 1 + random.nextInt(i % 2 == 0 ? maxDuration : maxDeadline);
        return a;
    }

    static void rejects(int... a) throws Exception {
        try {
            check(0, a);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    public static void main(String[] args) throws Exception {
        rejects();
        rejects(3);
        rejects(3, 0);
        rejects(1_000_001, 5);
        rejects(equal(200_001, 1, 1));

        // The examples and the inputs traced on the page
        check(2, 6, 10, 8, 15, 5, 12);
        check(13, 4, 3, 1, 20, 3, 5, 1, 2);
        check(4, 3, 7);
        check(-5, 6, 1);
        check(-4, 2, 4, 2, 1, 2, 3);
        check(-2_999_998, 1_000_000, 1, 1_000_000, 1);
        check(8, 1, 9, 1, 2);
        // Official tests stored with the site
        check(0, 1, 6, 1, 4, 1, 8, 1, 2, 1, 10, 1, 1, 1, 9, 1, 3, 1, 5, 1, 7);
        check(474, 3, 47, 5, 11, 1, 70, 2, 100, 2, 41, 2, 66, 5, 80, 4, 84, 5, 81, 5, 40);
        check(-2216, 80, 55, 29, 46, 58, 5, 92, 80, 62, 68, 64, 20, 78, 56, 41, 66, 62, 44, 32, 80);

        Random random = new Random(7);
        for (int t = 0; t < 400; t++) {
            int[] a = random(random, 1 + random.nextInt(6), 1 + random.nextInt(9), 1 + random.nextInt(30));
            long brute = everyOrder(a);
            if (brute != byPairs(a)) throw new IllegalStateException("the two references disagree");
            check(brute, a);
        }
        for (int t = 0; t < 40; t++) {
            int[] a = random(random, 1 + random.nextInt(t < 20 ? 14 : 2_000), 1_000_000, 1_000_000);
            check(byPairs(a), a);
        }

        // Large: both extremes of the total, and durations n, n-1, ..., 1
        long n = 200_000;
        check(n - 1_000_000 * (n * (n + 1) / 2), equal(200_000, 1_000_000, 1));
        check(1_000_000 * n - n * (n + 1) / 2, equal(200_000, 1, 1_000_000));
        int[] a = equal(200_000, 1, 1);
        long finishes = 0;
        for (int i = 0; i < n; i++) {
            a[2 * i] = 200_000 - i;
            finishes += (long) (i + 1) * (i + 2) / 2;
        }
        check(n - finishes, a);
        System.out.println("PASS " + cases + " cases");
    }
}
