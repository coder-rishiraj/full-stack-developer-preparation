import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Elevator Rides page (run by `npm run problems:verify`).
 * Small inputs are compared with an enumeration of all groupings (each person gets a group number, nothing is
 * cut early). Large inputs are built so that the answer is known: rides that are exactly full (the total
 * weight proves that fewer are impossible), or people who cannot share at all.
 * Slow rungs, recognised by a method name: "order" (Approach 1) tries n! queues, so it only gets n up to 8.
 * "place" (Approach 2) can take for ever on unlucky weights, so it gets n up to 12. "splitOff" (Approach 3)
 * needs 3^n steps, so it gets n up to 14. The others get everything up to n = 20.
 */
class Tests {
    static int cases = 0;
    static int largest = 20;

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

    /** Fewest groups by trying every grouping. `load[g]` is the weight of group g. */
    static int brute(int[] w, int x, int i, long[] load, int groups) {
        if (i == w.length) return groups;
        int best = Integer.MAX_VALUE;
        for (int g = 0; g <= groups; g++) {
            if (load[g] + w[i] > x) continue;
            load[g] += w[i];
            best = Math.min(best, brute(w, x, i + 1, load, Math.max(groups, g + 1)));
            load[g] -= w[i];
        }
        return best;
    }

    static void check(int x, int[] w, int want) throws Exception {
        int n = w.length;
        if (n < 1 || n > 20 || x < 1 || x > 1_000_000_000) throw new IllegalStateException("bad size");
        long total = 0;
        for (int v : w) {
            if (v < 1 || v > x) throw new IllegalStateException("bad weight " + v);
            total += v;
        }
        if (want < (total + x - 1) / x || want > n) throw new IllegalStateException("impossible answer " + want);
        if (n <= 9 && brute(w, x, 0, new long[n + 1], 0) != want) throw new IllegalStateException("wrong answer " + want);
        if (n > largest) return;
        StringBuilder in = new StringBuilder(n + " " + x + "\n");
        for (int i = 0; i < n; i++) in.append(i == 0 ? "" : " ").append(w[i]);
        String got = run(in.append("\n").toString()).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError(x + " " + Arrays.toString(w) + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void refuse(int x, int[] w, int want) throws Exception {
        try {
            check(x, w, want);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + x + " " + Arrays.toString(w));
    }

    static int[] same(int n, int v) {
        int[] w = new int[n];
        Arrays.fill(w, v);
        return w;
    }

    static void shuffle(int[] w, Random random) {
        for (int i = w.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1), t = w[i];
            w[i] = w[j];
            w[j] = t;
        }
    }

    /** n people in `rides` rides that are all exactly full. */
    static void full(int n, int rides, int x, Random random) throws Exception {
        int[] w = new int[n];
        int at = 0;
        for (int r = 0; r < rides; r++) {
            int people = n / rides + (r < n % rides ? 1 : 0), left = x;
            for (int p = people - 1; p > 0; p--) {
                int v = 1 + random.nextInt(Math.max(1, 2 * (left - p) / (p + 1)));
                v = Math.min(v, left - p);
                w[at++] = v;
                left -= v;
            }
            w[at++] = left;
        }
        shuffle(w, random);
        check(x, w, rides);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("order")) largest = 8;
            if (m.getName().equals("place")) largest = 12;
            if (m.getName().equals("splitOff")) largest = 14;
        }
        refuse(10, new int[0], 0);
        refuse(10, new int[] {4, 11}, 2);
        refuse(10, new int[] {0, 4}, 1);
        refuse(1_000_000_001, new int[] {1}, 1);
        refuse(5, same(21, 1), 5);
        refuse(10, new int[] {4, 8, 6, 1}, 3);

        check(10, new int[] {4, 8, 6, 1}, 2);               // the CSES example
        check(7, new int[] {3, 3, 2, 2, 2, 2}, 2);          // Example 2
        // Edge cases
        check(1, new int[] {1}, 1);
        check(2, new int[] {2, 2}, 2);
        check(10, new int[] {2, 3, 5}, 1);
        check(1_000_000_000, same(5, 1_000_000_000), 5);
        check(3, new int[] {2, 2, 2}, 3);
        check(9, new int[] {5, 5, 5, 3, 3, 3}, 3);
        check(1_000_000_000, new int[] {1}, 1);
        check(1_000_000_000, new int[] {500_000_000, 500_000_000, 500_000_001, 499_999_999}, 2);
        // Official CSES tests
        check(100, new int[] {36, 16, 7, 33, 2, 53, 25, 48, 32, 11}, 3);
        check(100, new int[] {3, 32, 26, 26, 64, 34, 46, 70, 35, 48}, 4);
        check(16, new int[] {7, 13, 11, 1, 7, 16, 5, 3, 2, 1, 12, 8, 16, 9}, 7);
        check(10, same(20, 1), 2);
        int[] twos = same(20, 2);
        twos[18] = 3;
        twos[19] = 4;
        check(9, twos, 6);
        check(5, new int[] {2}, 1);

        Random random = new Random(1653);
        for (int t = 0; t < 700; t++) {
            int n = 1 + random.nextInt(8);
            int x = t % 5 == 0 ? 1_000_000_000 - random.nextInt(1000) : 1 + random.nextInt(20);
            int[] w = new int[n];
            for (int i = 0; i < n; i++) w[i] = 1 + random.nextInt(random.nextBoolean() ? x : Math.max(1, x / 2));
            check(x, w, brute(w, x, 0, new long[n + 1], 0));
        }
        for (int t = 0; t < 20; t++) full(9 + random.nextInt(4), 1 + random.nextInt(4), 20 + random.nextInt(200), random);
        // The largest inputs
        for (int rides = 1; rides <= 10; rides += 3) full(20, rides, 1_000_000_000, random);
        full(20, 5, 30, random);
        check(1_000_000_000, same(20, 1_000_000_000), 20);
        check(1_000_000_000, same(20, 500_000_001), 20);
        check(1_000_000_000, same(20, 500_000_000), 10);
        check(1_000_000_000, same(20, 1), 1);
        System.out.println("PASS " + cases + " cases");
    }
}
