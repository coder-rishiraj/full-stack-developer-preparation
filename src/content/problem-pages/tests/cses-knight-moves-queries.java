import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Knight Moves Queries page (run by `npm run problems:verify`).
 * CSES publishes no small test for this problem, so the expected values come from a search on a 700 x 700
 * board (it starts at the corner and is exact for the squares used here: a path of k moves never leaves
 * the first 2k + 1 rows and columns). For far squares they come from a second formula of a different form,
 * which is first compared with the board on 300 x 300 squares.
 * Slow rungs: the versions that search a board (field DX) get coordinates up to 40 (one search per query)
 * or 300 (one search for all queries, method "fromCorner").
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

    static int[] numbers(String text) {
        StringTokenizer st = new StringTokenizer(text);
        int[] list = new int[st.countTokens()];
        for (int i = 0; i < list.length; i++) list[i] = Integer.parseInt(st.nextToken());
        return list;
    }

    interface Attempt {
        void run() throws Exception;
    }

    static void refuse(String what, Attempt attempt) throws Exception {
        try {
            attempt.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + what);
    }

    static final int SIZE = 700, SAFE = 300;
    static int[][] board;

    static void search() {
        board = new int[SIZE][SIZE];
        for (int[] row : board) Arrays.fill(row, -1);
        int[] queue = new int[SIZE * SIZE];
        board[0][0] = 0;
        for (int head = 0, tail = 1; head < tail; head++) {
            int r = queue[head] / SIZE, c = queue[head] % SIZE;
            for (int dr = -2; dr <= 2; dr++) {
                for (int dc = -2; dc <= 2; dc++) {
                    if (dr * dr + dc * dc != 5) continue;
                    int nr = r + dr, nc = c + dc;
                    if (nr < 0 || nc < 0 || nr >= SIZE || nc >= SIZE || board[nr][nc] != -1) continue;
                    board[nr][nc] = board[r][c] + 1;
                    queue[tail++] = nr * SIZE + nc;
                }
            }
        }
    }

    /** A second formula, written with the difference of the coordinates. Compared with the board first. */
    static int byDifference(int x, int y) {
        int a = Math.max(x, y) - 1, b = Math.min(x, y) - 1, difference = a - b;
        if (a == 1) return b == 0 ? 3 : 4;
        if (a == 2 && b == 2) return 4;
        return difference - 2 * Math.floorDiv(difference - b, b > difference ? 3 : 4);
    }

    static int expected(int x, int y) {
        return Math.max(x, y) <= SAFE ? board[x - 1][y - 1] : byDifference(x, y);
    }

    static void check(int[][] queries) throws Exception {
        if (queries.length < 1 || queries.length > 100_000) throw new IllegalStateException("outside the limits");
        StringBuilder in = new StringBuilder(queries.length + "\n");
        for (int[] q : queries) {
            if (q[0] < 1 || q[1] < 1 || q[0] > 1_000_000_000 || q[1] > 1_000_000_000) throw new IllegalStateException("bad square");
            in.append(q[0]).append(' ').append(q[1]).append('\n');
        }
        int[] out = numbers(run(in.toString()));
        if (out.length != queries.length) throw new AssertionError("expected " + queries.length + " numbers but got " + out.length);
        for (int i = 0; i < out.length; i++) {
            int want = expected(queries[i][0], queries[i][1]);
            if (out[i] != want) throw new AssertionError(Arrays.toString(queries[i]) + ": expected " + want + " but got " + out[i]);
        }
        cases++;
    }

    static void one(int x, int y, int answer) throws Exception {
        if (expected(x, y) != answer) throw new IllegalStateException("wrong expected value for " + x + " " + y);
        check(new int[][] {{x, y}});
    }

    static int[][] square(int side) {
        int[][] queries = new int[side * side][];
        for (int i = 0; i < queries.length; i++) queries[i] = new int[] {i / side + 1, i % side + 1};
        return queries;
    }

    public static void main(String[] args) throws Exception {
        search();
        for (int x = 1; x <= SAFE; x++) {
            for (int y = 1; y <= SAFE; y++) {
                if (byDifference(x, y) != board[x - 1][y - 1]) throw new IllegalStateException("the second formula fails at " + x + " " + y);
            }
        }
        refuse("row 0", () -> check(new int[][] {{0, 1}}));
        refuse("a wrong expected value", () -> one(2, 2, 2));
        boolean boards = Arrays.stream(Main.class.getDeclaredFields()).anyMatch(f -> f.getName().equals("DX"));

        // Example, dry runs and edge cases on the page
        check(new int[][] {{1, 1}, {2, 3}, {4, 1}, {42, 1337}});
        one(1, 1, 0);
        one(2, 1, 3);
        one(1, 2, 3);
        one(2, 2, 4);
        one(3, 3, 4);
        one(3, 1, 2);
        one(4, 3, 3);
        one(8, 5, 5);
        one(42, 1337, 669);
        check(square(40));
        Random random = new Random(3218);
        if (!boards || has("fromCorner")) {
            for (int i = 0; i < 20; i++) check(square(SAFE));
        }
        if (!boards) {
            one(1_000_000_000, 1_000_000_000, 666_666_666);
            one(1_000_000_000, 1, 500_000_001);
            int[][] many = new int[100_000][];
            for (int t = 0; t < 5; t++) {
                for (int i = 0; i < many.length; i++) {
                    int x = 1 + random.nextInt(1_000_000_000);
                    int y = random.nextInt(3) == 0 ? (int) Math.max(1, Math.min(1_000_000_000L, x / 2 + random.nextInt(9) - 4)) : 1 + random.nextInt(1_000_000_000);
                    many[i] = random.nextBoolean() ? new int[] {x, y} : new int[] {y, x};
                }
                check(many);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
