import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Forest Queries II page (run by `npm run problems:verify`).
 * Small cases are compared with a plain count. Large ones are compared with a prefix table that is rebuilt
 * after every 1000 changes, plus a list of the changes since then; this shares no code with the page.
 * Slow rungs: the programs that count square by square (method "count") or correct the whole table (method
 * "repairTable") only get inputs for which this takes at most 60 million steps. All others get every input,
 * also n = 1000 and q = 200,000 with the largest rectangles.
 */
class Tests {
    static int cases = 0;
    static long mostSteps = Long.MAX_VALUE;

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

    static void compare(String input, long[] want) throws Exception {
        String printed = run(input).trim();
        String[] got = printed.isEmpty() ? new String[0] : printed.split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("answer " + (i + 1) + ": expected " + want[i] + " but got " + got[i]
                        + (input.length() < 500 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    static long[] plain(char[][] start, int[][] queries) {
        char[][] f = new char[start.length][];
        for (int y = 0; y < f.length; y++) f[y] = start[y].clone();
        long[] answers = new long[queries.length];
        int size = 0;
        for (int[] g : queries) {
            if (g[0] == 1) {
                f[g[1] - 1][g[2] - 1] = f[g[1] - 1][g[2] - 1] == '*' ? '.' : '*';
            } else {
                for (int y = g[1]; y <= g[3]; y++) {
                    for (int x = g[2]; x <= g[4]; x++) if (f[y - 1][x - 1] == '*') answers[size]++;
                }
                size++;
            }
        }
        return Arrays.copyOf(answers, size);
    }

    static int[][] table(char[][] f) {
        int n = f.length;
        int[][] p = new int[n + 1][n + 1];
        for (int y = 0; y < n; y++) {
            int row = 0;
            for (int x = 0; x < n; x++) {
                if (f[y][x] == '*') row++;
                p[y + 1][x + 1] = p[y][x + 1] + row;
            }
        }
        return p;
    }

    static long[] batches(char[][] start, int[][] queries) {
        char[][] f = new char[start.length][];
        for (int y = 0; y < f.length; y++) f[y] = start[y].clone();
        int[][] p = table(f);
        int[] ys = new int[1000], xs = new int[1000], change = new int[1000];
        long[] answers = new long[queries.length];
        int size = 0, open = 0;
        for (int[] g : queries) {
            if (g[0] == 1) {
                if (open == 1000) {
                    p = table(f);
                    open = 0;
                }
                boolean tree = f[g[1] - 1][g[2] - 1] == '*';
                f[g[1] - 1][g[2] - 1] = tree ? '.' : '*';
                ys[open] = g[1];
                xs[open] = g[2];
                change[open++] = tree ? -1 : 1;
            } else {
                int trees = p[g[3]][g[4]] - p[g[1] - 1][g[4]] - p[g[3]][g[2] - 1] + p[g[1] - 1][g[2] - 1];
                for (int c = 0; c < open; c++) {
                    if (g[1] <= ys[c] && ys[c] <= g[3] && g[2] <= xs[c] && xs[c] <= g[4]) trees += change[c];
                }
                answers[size++] = trees;
            }
        }
        return Arrays.copyOf(answers, size);
    }

    /** queries = {1, y, x} or {2, y1, x1, y2, x2}. */
    static void check(char[][] f, int[][] queries) throws Exception {
        int n = f.length, q = queries.length;
        if (n < 1 || n > 1000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
        StringBuilder in = new StringBuilder().append(n).append(' ').append(q).append('\n');
        for (char[] row : f) {
            if (row.length != n) throw new IllegalStateException("the grid is not a square");
            for (char c : row) if (c != '.' && c != '*') throw new IllegalStateException("bad square: " + c);
            in.append(row).append('\n');
        }
        long steps = 0;
        for (int[] g : queries) {
            boolean good = g.length == 3 && g[0] == 1 && g[1] >= 1 && g[1] <= n && g[2] >= 1 && g[2] <= n
                    || g.length == 5 && g[0] == 2 && g[1] >= 1 && g[1] <= g[3] && g[3] <= n && g[2] >= 1 && g[2] <= g[4] && g[4] <= n;
            if (!good) throw new IllegalStateException("bad query: " + Arrays.toString(g));
            steps += g[0] == 1 ? (n + 1 - g[1]) * (n + 1 - g[2]) : (g[3] - g[1] + 1) * (g[4] - g[2] + 1);
            for (int i = 0; i < g.length; i++) in.append(g[i]).append(i == g.length - 1 ? '\n' : ' ');
        }
        if (steps > mostSteps) return;
        long[] want = batches(f, queries);
        if (n <= 30 && !Arrays.equals(want, plain(f, queries))) throw new IllegalStateException("the reference is wrong");
        compare(in.toString(), want);
    }

    static char[][] grid(String... rows) {
        char[][] f = new char[rows.length][];
        for (int y = 0; y < rows.length; y++) f[y] = rows[y].toCharArray();
        return f;
    }

    static void check(char[][] f, int[][] queries, long... expected) throws Exception {
        if (!Arrays.equals(plain(f, queries), expected)) throw new IllegalStateException("bad expected values");
        check(f, queries);
    }

    static void refuse(char[][] f, int[][] queries) throws Exception {
        int before = cases;
        try {
            check(f, queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted, cases = " + before);
    }

    /** treesOfTen: 0 = empty, 10 = full. */
    static char[][] randomGrid(Random random, int n, int treesOfTen) {
        char[][] f = new char[n][n];
        for (char[] row : f) for (int x = 0; x < n; x++) row[x] = random.nextInt(10) < treesOfTen ? '*' : '.';
        return f;
    }

    static int[][] randomQueries(Random random, int n, int q) {
        int[][] g = new int[q][];
        for (int k = 0; k < q; k++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n), c = 1 + random.nextInt(n), d = 1 + random.nextInt(n);
            g[k] = random.nextBoolean() ? new int[] {1, a, b}
                    : new int[] {2, Math.min(a, c), Math.min(b, d), Math.max(a, c), Math.max(b, d)};
        }
        return g;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("count") || m.getName().equals("repairTable")) mostSteps = 60_000_000;
        }
        refuse(grid("..", ".."), new int[][] {{2, 2, 1, 1, 1}});
        refuse(grid("..", ".."), new int[][] {{2, 1, 1, 1, 3}});
        refuse(grid("..", ".."), new int[][] {{1, 0, 1}});
        refuse(grid("..", ".x"), new int[][] {{1, 1, 1}});
        refuse(grid("..", "."), new int[][] {{1, 1, 1}});
        refuse(grid("."), new int[0][]);

        // Examples, dry runs and edge cases of the page
        char[][] cses = grid(".*..", "*.**", "**..", "****");
        check(cses, new int[][] {{2, 2, 2, 3, 4}, {1, 3, 3}, {2, 2, 2, 3, 4}}, 3, 4);
        char[][] diagonal = grid("*..", ".*.", "..*");
        check(diagonal, new int[][] {{2, 1, 1, 3, 3}, {1, 2, 2}, {2, 1, 1, 3, 3}, {2, 2, 2, 2, 2}}, 3, 2, 0);
        check(grid("."), new int[][] {{2, 1, 1, 1, 1}, {1, 1, 1}, {2, 1, 1, 1, 1}}, 0, 1);
        check(grid("..", ".."), new int[][] {{1, 1, 2}, {1, 1, 2}, {2, 1, 1, 2, 2}}, 0);
        check(grid("..", ".."), new int[][] {{1, 1, 2}, {2, 1, 2, 1, 2}, {2, 2, 1, 2, 1}}, 1, 0);
        check(grid("***", "***", "***"), new int[][] {{2, 1, 1, 3, 3}, {2, 2, 1, 2, 3}, {2, 1, 3, 3, 3}}, 9, 3, 3);
        check(grid("..", ".."), new int[][] {{1, 1, 2}});

        // Every rectangle of small grids after some changes, and random queries
        Random random = new Random(1739);
        for (int n = 1; n <= 9; n++) {
            for (int trees : new int[] {0, 5, 10}) {
                int all = n * (n + 1) / 2 * (n * (n + 1) / 2), size = 0;
                int[][] g = new int[n + all][];
                while (size < n) g[size++] = new int[] {1, 1 + random.nextInt(n), 1 + random.nextInt(n)};
                for (int a = 1; a <= n; a++) for (int c = a; c <= n; c++) {
                    for (int b = 1; b <= n; b++) for (int d = b; d <= n; d++) g[size++] = new int[] {2, a, b, c, d};
                }
                check(randomGrid(random, n, trees), g);
            }
        }
        for (int n = 1; n <= 40; n++) check(randomGrid(random, n, 5), randomQueries(random, n, 300));
        for (int n : new int[] {127, 128, 129}) check(randomGrid(random, n, 5), randomQueries(random, n, 5000));
        // Largest inputs: random; a full forest where every question covers all or nearly all of it
        check(randomGrid(random, 1000, 5), randomQueries(random, 1000, 40));
        check(randomGrid(random, 1000, 5), randomQueries(random, 1000, 200_000));
        int[][] wide = new int[200_000][];
        for (int k = 0; k < wide.length; k++) {
            wide[k] = k % 50 == 0 ? new int[] {1, 1 + random.nextInt(2), 1 + random.nextInt(2)}
                    : new int[] {2, 1 + k % 2, 1 + k % 3, 1000 - k % 2, 1000 - k % 3};
        }
        check(randomGrid(random, 1000, 10), wide);
        System.out.println("PASS " + cases + " cases");
    }
}
