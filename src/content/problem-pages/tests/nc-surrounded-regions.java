import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;
import java.util.function.IntBinaryOperator;

/**
 * Tests for every "class Solution" on the Surrounded Regions page (run by `npm run problems:verify`).
 * Expected boards for small sizes come from a table "O cell a is connected with O cell b" (Warshall).
 * The rung with one search per O (method "reachesEdge") gets boards with at most 1,600 cells. The
 * recursive rung (method "keep" with three parameters) overflows the default stack on large open
 * boards, so above 5,000 cells it runs in a thread with a 512 MB stack. The others run the largest
 * boards on the default stack.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false, recursive = false;

    static void validate(char[][] b) {
        if (b.length < 1 || b.length > 200 || b[0].length < 1 || b[0].length > 200) throw new IllegalStateException("bad size");
        for (char[] row : b) {
            if (row.length != b[0].length) throw new IllegalStateException("not a rectangle");
            for (char v : row) if (v != 'X' && v != 'O') throw new IllegalStateException("bad letter");
        }
    }

    static char[][] copy(char[][] b) {
        char[][] copy = new char[b.length][];
        for (int r = 0; r < b.length; r++) copy[r] = b[r].clone();
        return copy;
    }

    static char[][] expected(char[][] b) {
        int rows = b.length, cols = b[0].length, n = rows * cols;
        boolean[][] reach = new boolean[n][n];
        for (int x = 0; x < n; x++) {
            for (int y = 0; y < n; y++) {
                int distance = Math.abs(x / cols - y / cols) + Math.abs(x % cols - y % cols);
                reach[x][y] = distance <= 1 && b[x / cols][x % cols] == 'O' && b[y / cols][y % cols] == 'O';
            }
        }
        for (int k = 0; k < n; k++) for (int x = 0; x < n; x++) if (reach[x][k]) for (int y = 0; y < n; y++) reach[x][y] |= reach[k][y];
        char[][] want = new char[rows][cols];
        for (int x = 0; x < n; x++) {
            boolean safe = false;
            for (int y = 0; y < n; y++) {
                safe |= reach[x][y] && (y / cols == 0 || y / cols == rows - 1 || y % cols == 0 || y % cols == cols - 1);
            }
            want[x / cols][x % cols] = safe ? 'O' : 'X';
        }
        return want;
    }

    static void check(char[][] b, char[][] want) throws Exception {
        validate(b);
        int cells = b.length * b[0].length;
        if (slow && cells > 1_600) return;
        char[][] board = copy(b);
        char[][] rows = board.clone();
        if (recursive && cells > 5_000) {
            java.util.concurrent.FutureTask<Void> task = new java.util.concurrent.FutureTask<>(() -> new Solution().solve(board), null);
            new Thread(null, task, "deep", 1L << 29).start();
            task.get();
        } else {
            new Solution().solve(board);
        }
        for (int r = 0; r < rows.length; r++) {
            // the same row objects must hold the result
            if (!Arrays.equals(rows[r], want[r])) {
                throw new AssertionError((cells < 80 ? Arrays.deepToString(b) : "large board") + ", row " + r + ": expected " + new String(want[r]) + " but got " + new String(rows[r]));
            }
        }
        cases++;
    }

    static char[][] board(String... rows) {
        char[][] b = new char[rows.length][];
        for (int r = 0; r < rows.length; r++) b[r] = rows[r].toCharArray();
        return b;
    }

    static void check(String before, String after) throws Exception {
        char[][] b = board(before.split(" ")), want = board(after.split(" "));
        validate(b);
        if (!Arrays.deepEquals(expected(b), want)) throw new IllegalStateException("bad expected board for " + before);
        check(b, want);
    }

    static void refuse(char[][] b) throws Exception {
        try {
            validate(b);
            check(b, b);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static char[][] build(int rows, int cols, IntBinaryOperator open) {
        char[][] b = new char[rows][cols];
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) b[r][c] = open.applyAsInt(r, c) != 0 ? 'O' : 'X';
        return b;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("reachesEdge")) slow = true;
            if (m.getName().equals("keep") && m.getParameterCount() == 3) recursive = true;
        }
        refuse(new char[201][1]);
        refuse(board("XS"));
        refuse(board("XO", "X"));
        refuse(board("X0"));

        // Examples, dry runs and edge cases on the page
        check("XXXX XOOX XXOX XOXX", "XXXX XXXX XXXX XOXX");
        check("X", "X");
        check("O", "O");
        check("XXXXX XOOXX XXOXO XOXOO XOXXX", "XXXXX XXXXX XXXXO XOXOO XOXXX");
        check("XOX", "XOX");
        check("X O X", "X O X");
        check("OO OO", "OO OO");
        check("XXX XOX XXX", "XXX XXX XXX");
        check("OOO OXO OOO", "OOO OXO OOO");
        check("OXX XOX XXO", "OXX XXX XXO");
        check("XOX XOX XXX", "XOX XOX XXX");
        check("XXXX XOOX XXXX", "XXXX XXXX XXXX");

        Random random = new Random(29);
        for (int t = 0; t < 3000; t++) {
            double share = random.nextDouble();
            char[][] b = build(1 + random.nextInt(7), 1 + random.nextInt(7), (r, c) -> random.nextDouble() < share ? 1 : 0);
            check(b, expected(b));
        }

        // Large boards with a known answer
        for (int n : new int[] {40, 197, 200}) {
            char[][] open = build(n, n, (r, c) -> 1), wall = build(n, n, (r, c) -> 0);
            check(open, open);
            check(wall, wall);
            check(build(n, n, (r, c) -> r > 0 && c > 0 && r < n - 1 && c < n - 1 ? 1 : 0), wall);     // one large region in a frame
            char[][] corridor = build(n, n, (r, c) -> r > 0 && r < n - 1 && c > 0 && c < n - 1 && (r % 2 == 1 || c == (r % 4 == 0 ? 1 : n - 2)) ? 1 : 0);
            check(corridor, wall);                                                                  // it winds, but never gets out
            char[][] exit = copy(corridor);
            exit[0][1] = 'O';
            check(exit, exit);                                                                      // one opening saves all of it
        }
        System.out.println("PASS " + cases + " cases");
    }
}
