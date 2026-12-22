import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Stack Weights page (run by `npm run problems:verify`).
 *
 * The site stores no official tests for this problem (all are above its size cap), so answers are
 * checked against a brute force that does not use the page's rule: it tries to pair every coin of
 * one side with its own heavier coin of the other side, and for "?" it finds weights for both
 * outcomes. The O(n^2) program (recognised by its method "recompute") gets n = 5,000 as its
 * largest case; the others get n = 200,000 and are compared with the matching-based answer.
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
        return buf.toString("US-ASCII").trim();
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    /** Certain exactly when every coin of the lighter side has its own heavier partner. */
    static boolean covers(int[] side, int strong) {
        int free = 0;                            // unpaired strong coins that are heavier than coin c
        boolean any = false;
        for (int c = side.length - 1; c >= 1; c--) {
            if (side[c] == strong) {
                free++;
                any = true;
            } else if (side[c] != 0 && --free < 0) {
                return false;
            }
        }
        return any;
    }

    /** Can this side win? Tries weights where coins from some c up are huge and the others tiny. */
    static boolean canWin(int[] side, int strong) {
        int n = side.length - 1;
        for (int jump = 1; jump <= n; jump++) {
            long difference = 0;
            for (int c = 1; c <= n; c++) {
                long weight = c + (c >= jump ? 1_000_000L : 0);
                if (side[c] != 0) difference += side[c] == strong ? weight : -weight;
            }
            if (difference > 0) return true;
        }
        return false;
    }

    static String solve(int n, int[][] moves, boolean checkWeights) {
        boolean[] seen = new boolean[n + 1];
        int[] side = new int[n + 1];
        if (moves.length != n) throw new IllegalArgumentException("need n moves");
        StringBuilder out = new StringBuilder();
        for (int[] m : moves) {
            if (m[0] < 1 || m[0] > n || seen[m[0]] || m[1] < 1 || m[1] > 2) throw new IllegalArgumentException("bad move");
            seen[m[0]] = true;
            side[m[0]] = m[1];
            char answer = covers(side, 1) ? '>' : covers(side, 2) ? '<' : '?';
            if (checkWeights) {
                boolean left = canWin(side, 1);
                boolean right = canWin(side, 2);
                char byWeights = left && right ? '?' : left ? '>' : '<';
                if (byWeights != answer) throw new IllegalStateException("the two brute forces disagree");
            }
            out.append(answer).append('\n');
        }
        return out.toString().trim();
    }

    static String text(int n, int[][] moves) {
        StringBuilder sb = new StringBuilder(n + "\n");
        for (int[] m : moves) sb.append(m[0]).append(' ').append(m[1]).append('\n');
        return sb.toString();
    }

    static void check(int[]... moves) throws Exception {
        int n = moves.length;
        String want = solve(n, moves, n <= 60);
        String got = run(text(n, moves));
        if (!got.equals(want)) {
            throw new AssertionError("n = " + n + (n < 20 ? "\n" + text(n, moves) + "expected\n" + want + "\ngot\n" + got : ": wrong output"));
        }
        cases++;
    }

    static void expect(String want, int[]... moves) throws Exception {
        String got = run(text(moves.length, moves)).replaceAll("\\s+", " ");
        if (!got.equals(want)) throw new AssertionError("expected " + want + " but got " + got);
        check(moves);
    }

    /** style 0: random sides; 1: alternating by weight, so that zeros are common; 2: one side. */
    static int[][] random(int n, Random random, int style) {
        int[][] moves = new int[n][];
        for (int i = 0; i < n; i++) {
            moves[i] = new int[] {i + 1, style == 0 ? 1 + random.nextInt(2) : style == 1 ? 1 + i % 2 : 2};
        }
        for (int i = n - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int[] t = moves[i];
            moves[i] = moves[j];
            moves[j] = t;
        }
        return moves;
    }

    /** Linear-time check of a large case at a few moments only (the brute force is O(n) per moment). */
    static void large(int n, int[][] moves) throws Exception {
        String[] got = run(text(n, moves)).split("\\s+");
        if (got.length != n) throw new AssertionError("n = " + n + ": " + got.length + " answers");
        int[] side = new int[n + 1];
        for (int i = 0; i < n; i++) {
            side[moves[i][0]] = moves[i][1];
            if (i % (n / 200 + 1) == 0 || i == n - 1) {
                String want = covers(side, 1) ? ">" : covers(side, 2) ? "<" : "?";
                if (!got[i].equals(want)) throw new AssertionError("n = " + n + ", move " + (i + 1) + ": expected " + want);
            }
        }
        cases++;
    }

    public static void main(String[] args) throws Exception {
        boolean rejected = false;
        try {
            check(new int[] {1, 1}, new int[] {1, 2});
        } catch (IllegalArgumentException e) {
            rejected = true;
        }
        if (!rejected) throw new AssertionError("a coin placed twice was accepted");

        expect("> < ?", new int[] {2, 1}, new int[] {3, 2}, new int[] {1, 1});
        expect("< > ? >", new int[] {3, 2}, new int[] {4, 1}, new int[] {1, 2}, new int[] {2, 1});
        expect(">", new int[] {1, 1});
        expect("<", new int[] {1, 2});
        expect("< < <", new int[] {2, 2}, new int[] {1, 2}, new int[] {3, 2});
        // The first four moves are the dry run of the block approach (n = 8).
        String first = run(text(8, new int[][] {{6, 1}, {8, 2}, {3, 1}, {7, 1}, {1, 1}, {2, 1}, {4, 1}, {5, 1}}));
        if (!first.replaceAll("\\s+", " ").startsWith("> < ? ?")) throw new AssertionError("block dry run: " + first);
        cases++;

        Random random = new Random(2425);
        for (int round = 0; round < 3000; round++) {
            check(random(1 + random.nextInt(9), random, round % 3));
        }
        for (int round = 0; round < 60; round++) check(random(10 + random.nextInt(50), random, round % 3));
        // Around the block size 512 and powers of two.
        for (int n : new int[] {511, 512, 513, 1023, 1024, 1025}) {
            for (int style = 0; style < 3; style++) check(random(n, random, style));
        }
        int big = has("recompute") ? 5_000 : 200_000;
        for (int style = 0; style < 3; style++) large(big, random(big, random, style));
        System.out.println("PASS " + cases + " cases");
    }
}
