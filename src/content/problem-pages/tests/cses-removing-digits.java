import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Removing Digits page (run by `npm run problems:verify`).
 * The reference works in the other direction than the page: a breadth-first search from n down to 0 that
 * reads the digits from the decimal text of a number.
 * Slow rung: the plain recursion (method "tryDigits") only gets n up to 100, where it makes 78,616 calls.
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

    static int bySearch(int n) {
        int[] distance = new int[n + 1];
        java.util.Arrays.fill(distance, -1);
        distance[n] = 0;
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(n);
        while (distance[0] < 0) {
            int x = queue.remove();
            for (char c : Integer.toString(x).toCharArray()) {
                int next = x - (c - '0');
                if (distance[next] < 0) {
                    distance[next] = distance[x] + 1;
                    queue.add(next);
                }
            }
        }
        return distance[0];
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > 1_000_000) throw new IllegalStateException("bad n: " + n);
        if (n > limit) return;
        String want = "" + bySearch(n), got = run(n + "\n").trim();
        if (!got.equals(want)) throw new AssertionError("n = " + n + ": expected " + want + " but got " + got);
        cases++;
    }

    static void check(int n, int expected) throws Exception {
        if (bySearch(n) != expected) throw new IllegalStateException("bad expected value for " + n);
        check(n);
    }

    static void refuse(int n) throws Exception {
        try {
            check(n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("tryDigits")) limit = 100;
        }
        refuse(0);
        refuse(-5);
        refuse(1_000_001);

        // Examples, dry runs, edge cases and traces on the page
        check(27, 5);
        check(12, 3);
        check(1, 1);
        check(9, 1);
        check(10, 2);
        check(21, 4);
        check(100, 17);
        // Official CSES tests
        int[][] official = {{4, 1}, {17, 3}, {35, 7}, {167, 29}, {4434, 687}, {9722, 1381}, {23456, 3364},
            {37882, 5406}, {103330, 13867}, {562167, 75527}, {991919, 127308}, {999993, 128206}};
        for (int[] t : official) check(t[0], t[1]);

        for (int n = 1; n <= 60; n++) check(n);
        for (int n = 61; n <= 1_200; n++) if (limit > 100 || n <= 80) check(n);
        Random random = new Random(1637);
        for (int t = 0; t < 60; t++) check(1 + random.nextInt(30_000));
        for (int t = 0; t < 8; t++) check(1 + random.nextInt(1_000_000));
        check(999_999, 128206);
        check(1_000_000, 128207);
        System.out.println("PASS " + cases + " cases");
    }
}
