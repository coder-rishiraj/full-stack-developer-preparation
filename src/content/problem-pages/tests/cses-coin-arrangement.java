import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Coin Arrangement page (run by `npm run problems:verify`).
 * All 6,935 grids with n up to 4 are checked against a breadth-first search that moves single coins.
 * Grids with n = 5 to 7 are checked against an exact matching of coins and cells over bit masks. The large
 * ones have known answers. Slow rungs: the one with "assign" tries (2n)! orders. It gets every grid with
 * n up to 3 and 1 of 200 with n = 4. The one with "byTable" needs about 4 * n * n steps per pass and gets
 * n up to 2,000. The sweep runs on n = 100,000.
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

    static String shorten(String text) {
        return text.length() > 200 ? text.substring(0, 200) + "..." : text;
    }

    static void validate(int[][] g) {
        int n = g[0].length;
        if (n < 1 || n > 100_000 || g.length != 2 || g[1].length != n) throw new IllegalStateException("bad size");
        long sum = 0;
        for (int[] row : g) {
            for (int c : row) {
                if (c < 0) throw new IllegalStateException("negative number of coins");
                sum += c;
            }
        }
        if (sum != 2L * n) throw new IllegalStateException("not 2n coins: " + sum);
    }

    static void check(long expected, int[]... g) throws Exception {
        validate(g);
        int n = g[0].length;
        if (has("assign") && n > 4) return;
        if (has("byTable") && n > 2_000) return;
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int[] row : g) {
            for (int c : row) in.append(c).append(' ');
            in.append('\n');
        }
        String got = run(in.toString());
        if (!got.equals(String.valueOf(expected))) {
            throw new AssertionError("expected " + expected + ", got " + got + " for\n" + shorten(in.toString()));
        }
        cases++;
    }

    static void refuse(int[]... g) throws Exception {
        int before = cases;
        try {
            check(0, g);
        } catch (IllegalStateException e) {
            cases = before;
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** Independent: distances from the finished grid to all grids. Every move can be undone by one move. */
    static void allGrids(int n) throws Exception {
        int[] goal = new int[2 * n];
        Arrays.fill(goal, 1);
        Map<String, Integer> moves = new HashMap<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(goal);
        moves.put(Arrays.toString(goal), 0);
        int number = 0;
        while (!queue.isEmpty()) {
            int[] now = queue.poll();
            int steps = moves.get(Arrays.toString(now));
            if (n < 4 || !has("assign") || number % 200 == 0) {
                check(steps, Arrays.copyOf(now, n), Arrays.copyOfRange(now, n, 2 * n));
            }
            number++;
            for (int cell = 0; cell < 2 * n; cell++) {
                if (now[cell] == 0) continue;
                int column = cell % n;
                int[] targets = {(cell + n) % (2 * n), column > 0 ? cell - 1 : -1, column < n - 1 ? cell + 1 : -1};
                for (int to : targets) {
                    if (to < 0) continue;
                    int[] next = now.clone();
                    next[cell]--;
                    next[to]++;
                    if (moves.putIfAbsent(Arrays.toString(next), steps + 1) == null) queue.add(next);
                }
            }
        }
    }

    /** Independent: the cheapest matching of coins and cells, over the sets of filled cells. */
    static long byMatching(int[][] g) {
        int n = g[0].length;
        int[] from = new int[2 * n];
        int count = 0;
        for (int row = 0; row < 2; row++) {
            for (int j = 0; j < n; j++) for (int c = 0; c < g[row][j]; c++) from[count++] = row * n + j;
        }
        long[] best = new long[1 << 2 * n];
        Arrays.fill(best, Long.MAX_VALUE / 2);
        best[0] = 0;
        for (int filled = 0; filled < best.length - 1; filled++) {
            int coin = from[Integer.bitCount(filled)];
            for (int cell = 0; cell < 2 * n; cell++) {
                if ((filled >> cell & 1) == 1) continue;
                int distance = Math.abs(coin / n - cell / n) + Math.abs(coin % n - cell % n);
                int next = filled | 1 << cell;
                best[next] = Math.min(best[next], best[filled] + distance);
            }
        }
        return best[best.length - 1];
    }

    public static void main(String[] args) throws Exception {
        refuse(new int[0], new int[0]);
        refuse(new int[] {1, 1}, new int[] {1, 2});
        refuse(new int[] {3, 0}, new int[] {-1, 2});
        refuse(new int[] {1, 1}, new int[] {2});

        // Examples, dry runs, edge cases and mistakes on the page
        check(5, new int[] {0, 1, 0, 1}, new int[] {2, 0, 1, 3});
        check(5, new int[] {3, 1, 0, 1}, new int[] {1, 0, 2, 0});
        check(0, new int[] {1}, new int[] {1});
        check(1, new int[] {0}, new int[] {2});
        check(2, new int[] {2, 0}, new int[] {2, 0});
        check(3, new int[] {0, 0, 0}, new int[] {2, 2, 2});
        check(9, new int[] {6, 0, 0}, new int[] {0, 0, 0});
        check(4, new int[] {0, 0}, new int[] {0, 4});
        check(2, new int[] {0, 0}, new int[] {2, 2});
        check(2, new int[] {2, 0}, new int[] {0, 2});

        for (int n = 1; n <= 4; n++) allGrids(n);

        // Random grids
        Random random = new Random(2180);
        for (int t = 0; t < 90; t++) {
            int n = 5 + t % 3, used = 1 + random.nextInt(2 * n);
            int[][] g = new int[2][n];
            int[] cells = new int[used];
            for (int i = 0; i < used; i++) cells[i] = random.nextInt(2 * n);
            for (int c = 0; c < 2 * n; c++) {
                int cell = cells[random.nextInt(used)];
                g[cell / n][cell % n]++;
            }
            check(byMatching(g), g);
        }

        // Large grids with known answers
        for (int n : new int[] {2_000, 100_000}) {
            int[][] corner = new int[2][n], rows = new int[2][n], zigzag = new int[2][n], ones = new int[2][n];
            corner[0][0] = 2 * n;
            for (int j = 0; j < n; j++) {
                rows[1][j] = 2;
                zigzag[j % 2][j] = 2;
                ones[0][j] = ones[1][j] = 1;
            }
            int[][] end = {new int[n], new int[n]};
            end[1][n - 1] = 2 * n;
            check((long) n * n, corner);                               // 2 * (0 + 1 + ... + (n - 1)) + n
            check((long) n * n, end);
            check(n, rows);
            check(n, zigzag);
            check(0, ones);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
