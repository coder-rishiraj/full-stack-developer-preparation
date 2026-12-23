import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Number of Islands page (run by `npm run problems:verify`).
 * Expected values come from a simple group table (quick-find), or are known from the construction.
 * The rung with one search per cell (method "firstCell") gets grids with at most 1,600 cells. The
 * recursive versions ("sink", or "flood" without the table STEPS) overflow the default stack on
 * large islands, so above 5,000 cells they run in a thread with a 512 MB stack. All others run the
 * largest grids on the default stack. The version that sinks land (method "sink") may change the
 * grid: afterwards it must be all water. Every other version must leave it as it was.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false, recursive = false, sinks = false;

    static void validate(char[][] g) {
        if (g.length < 1 || g.length > 300 || g[0].length < 1 || g[0].length > 300) throw new IllegalStateException("bad size");
        for (char[] row : g) {
            if (row.length != g[0].length) throw new IllegalStateException("not a rectangle");
            for (char v : row) if (v != '0' && v != '1') throw new IllegalStateException("bad value");
        }
    }

    static int islands(char[][] g) {
        int cols = g[0].length, count = 0;
        int[] group = new int[g.length * cols];
        for (int i = 0; i < group.length; i++) {
            group[i] = -1;
            if (g[i / cols][i % cols] == '0') continue;
            group[i] = i;
            count++;
            for (int j : new int[] {i >= cols ? i - cols : -1, i % cols > 0 ? i - 1 : -1}) {
                if (j < 0 || group[j] < 0 || group[j] == group[i]) continue;
                int from = group[j], to = group[i];
                for (int k = 0; k <= i; k++) if (group[k] == from) group[k] = to;
                count--;
            }
        }
        return count;
    }

    static void check(int want, char[][] g) throws Exception {
        validate(g);
        int cells = g.length * g[0].length;
        if (slow && cells > 1_600) return;
        char[][] copy = new char[g.length][];
        for (int r = 0; r < g.length; r++) copy[r] = g[r].clone();
        int[] got = new int[1];
        if (recursive && cells > 5_000) {
            Throwable[] failure = new Throwable[1];
            Thread t = new Thread(null, () -> {
                try {
                    got[0] = new Solution().numIslands(copy);
                } catch (Throwable e) {
                    failure[0] = e;
                }
            }, "deep", 1L << 29);
            t.start();
            t.join();
            if (failure[0] != null) throw new AssertionError(failure[0]);
        } else {
            got[0] = new Solution().numIslands(copy);
        }
        if (got[0] != want) throw new AssertionError((cells < 100 ? Arrays.deepToString(g) : "large grid") + ": expected " + want + " but got " + got[0]);
        if (sinks) {
            for (char[] row : copy) for (char v : row) if (v != '0') throw new AssertionError("land is left");
        } else if (!Arrays.deepEquals(copy, g)) {
            throw new AssertionError("the grid was changed");
        }
        cases++;
    }

    static void check(int want, String... rows) throws Exception {
        char[][] g = new char[rows.length][];
        for (int r = 0; r < rows.length; r++) g[r] = rows[r].toCharArray();
        validate(g);
        if (islands(g) != want) throw new IllegalStateException("bad expected value " + want);
        check(want, g);
    }

    static void refuse(String... rows) throws Exception {
        try {
            check(0, rows);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static char[][] build(int rows, int cols, java.util.function.IntBinaryOperator land) {
        char[][] g = new char[rows][cols];
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) g[r][c] = land.applyAsInt(r, c) != 0 ? '1' : '0';
        return g;
    }

    public static void main(String[] args) throws Exception {
        boolean flood = false, steps = false;
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("firstCell")) slow = true;
            if (m.getName().equals("sink")) sinks = true;
            if (m.getName().equals("flood")) flood = true;
        }
        for (Field f : Solution.class.getDeclaredFields()) if (f.getName().equals("STEPS")) steps = true;
        recursive = sinks || (flood && !steps);

        refuse("");
        refuse("12");
        refuse("11", "1");
        refuse("1".repeat(301));

        // Examples, dry runs and edge cases on the page
        check(1, "11110", "11010", "11000", "00000");
        check(3, "11000", "11000", "00100", "00011");
        check(3, "1101", "1100", "0011");
        check(1, "101", "111");
        check(1, "1");
        check(0, "0");
        check(2, "10", "01");
        check(1, "11", "11");
        check(1, "111", "111");
        check(1, "111", "101", "111");
        check(0, "000", "000");

        Random random = new Random(29);
        for (int t = 0; t < 3000; t++) {
            double share = random.nextDouble();
            char[][] g = build(1 + random.nextInt(9), 1 + random.nextInt(9), (r, c) -> random.nextDouble() < share ? 1 : 0);
            check(islands(g), g);
        }
        for (int t = 0; t < 10; t++) {
            char[][] g = build(40, 40, (r, c) -> random.nextInt(10) < 6 ? 1 : 0);
            check(islands(g), g);
        }

        // The largest grids: all land, all water, a chessboard, a corridor that winds
        check(1, build(300, 300, (r, c) -> 1));
        check(0, build(300, 300, (r, c) -> 0));
        check(45_000, build(300, 300, (r, c) -> (r + c) % 2));
        check(1, build(297, 300, (r, c) -> r % 2 == 0 || c == (r % 4 == 1 ? 299 : 0) ? 1 : 0));
        check(1, build(1, 300, (r, c) -> 1));
        check(1, build(300, 1, (r, c) -> 1));
        System.out.println("PASS " + cases + " cases");
    }
}
