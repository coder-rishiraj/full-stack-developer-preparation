import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Rectangle Cutting page (run by `npm run problems:verify`).
 * The expected values come from a table that is filled in the other direction: a finished size is joined with
 * every finished size of the same height or width ("push" instead of "pull"). For areas up to 16 the table is
 * itself compared with a search through real sets of pieces, one move at a time.
 * Slow rung: trying every first cut (a program with a method "moves") only gets sizes with a + b <= 13.
 */
class Tests {
    static final int MAX = 500;
    static final int[][] WANT = new int[MAX + 1][MAX + 1];
    static int cases = 0;
    static int limit = 2 * MAX;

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

    static void fillReference() {
        for (int[] row : WANT) Arrays.fill(row, Integer.MAX_VALUE);
        for (int h = 1; h <= MAX; h++) {
            for (int w = 1; w <= MAX; w++) {
                if (h == w) WANT[h][w] = 0;
                int own = WANT[h][w];                       // final: every way to build h x w was pushed
                for (int x = 1; x <= w && w + x <= MAX; x++) {
                    WANT[h][w + x] = Math.min(WANT[h][w + x], own + WANT[h][x] + 1);
                }
                for (int y = 1; y <= h && h + y <= MAX; y++) {
                    WANT[h + y][w] = Math.min(WANT[h + y][w], own + WANT[y][w] + 1);
                }
            }
        }
    }

    /** True if the pieces (h * 100 + w each) can all become squares with at most this many moves. */
    static boolean possible(int[] pieces, int count, int moves) {
        int open = -1;
        for (int i = 0; i < count; i++) if (pieces[i] / 100 != pieces[i] % 100) open = i;
        if (open < 0) return true;
        if (moves == 0) return false;
        int h = pieces[open] / 100, w = pieces[open] % 100;
        for (int k = 1; k < h; k++) {
            int[] next = Arrays.copyOf(pieces, count + 1);
            next[open] = k * 100 + w;
            next[count] = (h - k) * 100 + w;
            if (possible(next, count + 1, moves - 1)) return true;
        }
        for (int k = 1; k < w; k++) {
            int[] next = Arrays.copyOf(pieces, count + 1);
            next[open] = h * 100 + k;
            next[count] = h * 100 + w - k;
            if (possible(next, count + 1, moves - 1)) return true;
        }
        return false;
    }

    static void check(int a, int b) throws Exception {
        if (a < 1 || b < 1 || a > MAX || b > MAX) throw new IllegalStateException("bad size: " + a + " " + b);
        if (a + b > limit) return;
        String got = run(a + " " + b + "\n");
        if (!got.equals("" + WANT[a][b])) {
            throw new AssertionError(a + " " + b + ": expected " + WANT[a][b] + " but got " + got);
        }
        cases++;
    }

    static void expect(int a, int b, int want) throws Exception {
        if (WANT[a][b] != want) throw new IllegalStateException("bad expected value: " + a + " " + b);
        check(a, b);
    }

    static void refuse(int a, int b) throws Exception {
        try {
            check(a, b);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + a + " " + b);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("moves")) limit = 13;
        fillReference();
        for (int h = 1; h <= 16; h++) {
            for (int w = 1; h * w <= 16; w++) {
                int moves = 0;
                while (!possible(new int[] {h * 100 + w}, 1, moves)) moves++;
                if (moves != WANT[h][w]) throw new IllegalStateException("the references differ: " + h + " " + w);
            }
        }
        refuse(0, 5);
        refuse(5, 0);
        refuse(-1, 3);
        refuse(501, 1);
        refuse(1, 501);

        // Examples, dry runs, edge cases, sizes named on the page, and the official tests
        expect(3, 5, 3);
        expect(5, 3, 3);
        expect(5, 6, 4);
        expect(2, 3, 2);
        expect(1, 1, 0);
        expect(1, 2, 1);
        expect(500, 500, 0);
        expect(1, 500, 499);
        expect(500, 1, 499);
        expect(499, 500, 15);
        expect(500, 499, 15);
        expect(17, 19, 10);
        expect(34, 38, 9);
        expect(11, 13, 7);
        int[][] official = {{2, 8, 3}, {4, 4, 0}, {1, 4, 3}, {5, 8, 4}, {5, 10, 1}, {127, 36, 11}, {136, 284, 9},
            {34, 162, 11}, {81, 229, 13}, {132, 46, 9}, {425, 94, 14}};
        for (int[] o : official) expect(o[0], o[1], o[2]);

        for (int a = 1; a <= 12; a++) for (int b = 1; b <= 12; b++) check(a, b);
        Random random = new Random(1744);
        for (int t = 0; t < 60; t++) check(1 + random.nextInt(90), 1 + random.nextInt(90));
        for (int t = 0; t < 4; t++) check(1 + random.nextInt(MAX), 1 + random.nextInt(MAX));
        System.out.println("PASS " + cases + " cases");
    }
}
