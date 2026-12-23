import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Removal Game page (run by `npm run problems:verify`).
 * Rows of up to 9 numbers are compared with a brute force that really plays: it removes numbers from a list
 * and keeps both scores. Longer rows are compared with a table filled by length that stores the SCORE of the
 * player to move (sum of the piece minus the other player's score), so it never uses a difference.
 * Slow rungs: playing every game (method "mine") only gets rows of up to 16 numbers. The recursion with stored
 * results (method "lead") gets rows of up to 1500, because its depth is n.
 */
class Tests {
    static int cases = 0;
    static int limit = 5000;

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
        return buf.toString("US-ASCII").trim();
    }

    /** Plays all games. Returns {score of the player to move, score of the other one}. */
    static long[] play(List<Integer> row) {
        if (row.isEmpty()) return new long[] {0, 0};
        long[] best = null;
        for (int end = 0; end < 2; end++) {
            List<Integer> rest = new ArrayList<>(row);
            int taken = rest.remove(end == 0 ? 0 : rest.size() - 1);
            long[] after = play(rest);
            if (best == null || taken + after[1] > best[0]) best = new long[] {taken + after[1], after[0]};
        }
        return best;
    }

    static long reference(int[] x) {
        int n = x.length;
        long[] total = new long[n + 1];
        for (int i = 0; i < n; i++) total[i + 1] = total[i] + x[i];
        long[] shorter = new long[n + 1], same = new long[n];       // score for each start, by length
        for (int length = 1; length <= n; length++) {
            long[] now = new long[n];
            long[] before = length == 1 ? shorter : same;
            for (int l = 0; l + length <= n; l++) {
                long piece = total[l + length] - total[l];
                now[l] = piece - Math.min(before[l], before[l + 1]);
            }
            same = now;
        }
        return same[0];
    }

    static void check(int... x) throws Exception {
        int n = x.length;
        if (n < 1 || n > 5000) throw new IllegalStateException("bad n: " + n);
        for (int v : x) if (v < -1000000000 || v > 1000000000) throw new IllegalStateException("bad number: " + v);
        if (n > limit) return;
        long want = reference(x);
        if (n <= 9) {
            List<Integer> row = new ArrayList<>();
            for (int v : x) row.add(v);
            if (play(row)[0] != want) throw new IllegalStateException("the references differ: " + Arrays.toString(x));
        }
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int i = 0; i < n; i++) in.append(i == 0 ? "" : " ").append(x[i]);
        String got = run(in.append('\n').toString());
        if (!got.equals("" + want)) {
            String shown = n <= 20 ? Arrays.toString(x) : n + " numbers";
            throw new AssertionError(shown + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(long want, int... x) throws Exception {
        if (reference(x) != want) throw new IllegalStateException("bad expected value: " + Arrays.toString(x));
        check(x);
    }

    static void refuse(int... x) throws Exception {
        try {
            check(x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(x));
    }

    static int[] same(int n, int value) {
        int[] x = new int[n];
        Arrays.fill(x, value);
        return x;
    }

    static int[] random(Random random, int n, int max) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = (int) (random.nextDouble() * (2L * max + 1)) - max;
        return x;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("mine")) limit = 16;
            if (m.getName().equals("lead")) limit = 1500;
        }
        refuse();
        refuse(1000000001);
        refuse(-1000000001, 3);
        refuse(same(5001, 1));

        // Examples, dry runs, edge cases and rows named on the page
        expect(8, 4, 5, 1, 3);
        expect(6, 2, 9, 4);
        expect(-5, -5);
        expect(-1, -3, -1);
        expect(9, 3, 3, 3, 3, 3);
        expect(6, 5, 1, 3);
        expect(5, 4, 5, 1);
        expect(-7, -3, 5, -4);
        expect(2000000000L, 1000000000, 1000000000, 1000000000);
        // Official tests
        expect(16, -5, 5, 9, -4, 10, -9, 0, 3, 2, -6);
        expect(2, 0, -3, -9, -9, -3, 5, 6, 3, 8, 5);
        expect(7, -5, 5, -5, 6, -8, -9, -6, 3, 0, 2);
        expect(-9, -7, 6, -8, -7, -10, -8, -7, 10, -6, -10);
        expect(13, -8, 4, 6, -2, 5, -4, -5, 9, 10, 1);
        expect(10, 1, 2, 9);

        Random random = new Random(1097);
        for (int t = 0; t < 400; t++) check(random(random, 1 + random.nextInt(9), 1 + random.nextInt(12)));
        for (int t = 0; t < 60; t++) check(random(random, 10 + random.nextInt(5), 1000000000));
        for (int t = 0; t < 40; t++) check(random(random, 1 + random.nextInt(200), t % 2 == 0 ? 3 : 1000000000));
        check(random(random, 1500, 1000000000));
        // The largest rows
        expect(2500000000000L, same(5000, 1000000000));
        expect(-2500000000000L, same(5000, -1000000000));
        check(same(4999, 1000000000));
        check(random(random, 5000, 1000000000));
        int[] zigzag = new int[5000];
        for (int i = 0; i < 5000; i++) zigzag[i] = i % 2 == 0 ? 1000000000 : -1000000000;
        check(zigzag);
        System.out.println("PASS " + cases + " cases");
    }
}
