import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Minimizing Coins page (run by `npm run problems:verify`).
 * Small sums are compared with an enumeration of how many coins of each kind are used, and larger ones
 * with a breadth-first search over the sums. Neither shares code with the page.
 * Slow rungs: the plain recursion (method "fewest") only gets sums up to 32, because its calls grow
 * exponentially. The recursion with memory (method "remember") gets sums up to 5,000, because of its depth.
 */
class Tests {
    static int cases = 0;
    static int limit = 1_000_000;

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

    /** Tries 0, 1, 2, ... coins of kind i, then the next kinds. Returns -1 if nothing fits. */
    static int enumerate(int[] coins, int i, int left) {
        if (left == 0) return 0;
        if (i == coins.length) return -1;
        int best = -1;
        for (int k = 0; (long) k * coins[i] <= left; k++) {
            int rest = enumerate(coins, i + 1, left - k * coins[i]);
            if (rest >= 0 && (best < 0 || rest + k < best)) best = rest + k;
        }
        return best;
    }

    /** The number of levels a breadth-first search needs from 0 to x. */
    static int levels(int[] coins, int x) {
        int[] dist = new int[x + 1];
        Arrays.fill(dist, -1);
        dist[0] = 0;
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(0);
        while (!queue.isEmpty() && dist[x] < 0) {
            int s = queue.remove();
            for (int c : coins) {
                if (c <= x - s && dist[s + c] < 0) {
                    dist[s + c] = dist[s] + 1;
                    queue.add(s + c);
                }
            }
        }
        return dist[x];
    }

    static void validate(int x, int[] coins) {
        if (x < 1 || x > 1_000_000) throw new IllegalStateException("bad x: " + x);
        if (coins.length < 1 || coins.length > 100) throw new IllegalStateException("bad n: " + coins.length);
        for (int c : coins) if (c < 1 || c > 1_000_000) throw new IllegalStateException("bad coin: " + c);
        if (Arrays.stream(coins).distinct().count() != coins.length) throw new IllegalStateException("equal coins");
    }

    static void check(int want, int x, int... coins) throws Exception {
        validate(x, coins);
        if (x > limit) return;
        StringBuilder input = new StringBuilder(coins.length + " " + x + "\n");
        for (int i = 0; i < coins.length; i++) input.append(i == 0 ? "" : " ").append(coins[i]);
        String got = run(input.append("\n").toString()).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("x = " + x + ", coins " + Arrays.toString(coins) + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void refuse(int x, int... coins) throws Exception {
        try {
            check(0, x, coins);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + x + " " + Arrays.toString(coins));
    }

    static int[] distinct(Random random, int n, int max) {
        return random.ints(1, max + 1).distinct().limit(n).toArray();
    }

    static int[] range(int from, int to) {
        int[] a = new int[to - from + 1];
        for (int i = 0; i < a.length; i++) a[i] = from + i;
        return a;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("fewest")) limit = 32;
            if (m.getName().equals("remember")) limit = 5_000;
        }
        refuse(0, 1);
        refuse(1_000_001, 1);
        refuse(5);
        refuse(5, 0, 1);
        refuse(5, 1_000_001);
        refuse(5, 2, 2);
        refuse(5, range(1, 101));

        // The examples and the diagrams
        check(3, 11, 1, 5, 7);
        check(-1, 10, 3, 6);
        check(2, 6, 1, 5, 7);
        // Edge cases
        check(1, 5, 1, 5, 7);
        check(-1, 1, 1_000_000);
        check(3, 9, 3, 5);
        check(1, 1, 1);
        check(1_000_000, 1_000_000, 1);
        check(-1, 8, 5, 7);
        check(-1, 21, 2, 4, 6);
        check(-1, 41, 2, 4, 6);
        // Official tests
        check(2, 2000, 1, 1500, 1000);
        check(1, 1, 1, 10);
        check(11, 200, 2, 3, 4, 8, 9, 11, 14, 16, 17, 19);
        check(111, 1_000_000, 2390, 24239, 49476, 189008, 194217, 270814, 448939, 503669, 699752, 715805);
        check(3, 11, 1, 2, 5);
        check(3, 37, 2, 3, 28, 33);
        check(4, 32, 3, 6, 10, 15);
        check(2, 17, 5, 10, 11, 12, 13, 14, 15, 16);

        Random random = new Random(35);
        for (int t = 0; t < 400; t++) {
            int x = 1 + random.nextInt(24);
            int[] coins = distinct(random, 1 + random.nextInt(4), 12);
            int want = enumerate(coins, 0, x);
            if (want != levels(coins, x)) throw new IllegalStateException("the two references disagree");
            check(want, x, coins);
        }
        for (int t = 0; t < 60; t++) {
            int x = 1 + random.nextInt(5_000);
            int[] coins = distinct(random, 1 + random.nextInt(20), 1 + 20 + random.nextInt(3_000));
            check(levels(coins, x), x, coins);
        }
        if (limit == 1_000_000) {
            check(10_000, 1_000_000, range(1, 100));
            check(1, 1_000_000, range(999_901, 1_000_000));
            for (int t = 0; t < 3; t++) {
                int[] coins = distinct(random, 100, new int[]{1_000, 30_000, 1_000_000}[t]);
                check(levels(coins, 999_999), 999_999, coins);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
