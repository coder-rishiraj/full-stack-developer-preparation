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
 * Tests for every "public class Main" on the Grid Completion page (run by `npm run problems:verify`).
 * n <= 4: every legal starting grid is compared with the list of all complete grids. n <= 7: random grids are
 * compared with a table over the sets of columns that already have an A and a B. Large n: grids with a known answer
 * (k given Bs and no A; complete rows next to an empty grid; all letters of one kind given).
 * Slow rung: the program that fills the rows (method "fill") gets n <= 4, and larger grids only if the answer is at
 * most 20000. The other programs get everything, also n = 500.
 */
class Tests {
    static final long P = 1_000_000_007;
    static int cases = 0;
    static boolean slow = false;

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

    static void legal(char[][] g) {
        int n = g.length;
        if (n < 2 || n > 500) throw new IllegalStateException("bad n: " + n);
        for (int i = 0; i < n; i++) {
            if (g[i].length != n) throw new IllegalStateException("not a square");
            int rowA = 0, rowB = 0, colA = 0, colB = 0;
            for (int j = 0; j < n; j++) {
                if ("AB.".indexOf(g[i][j]) < 0) throw new IllegalStateException("bad character");
                if (g[i][j] == 'A') rowA++;
                if (g[i][j] == 'B') rowB++;
                if (g[j][i] == 'A') colA++;
                if (g[j][i] == 'B') colB++;
            }
            if (rowA > 1 || rowB > 1 || colA > 1 || colB > 1) throw new IllegalStateException("two equal letters in a line");
        }
    }

    static void check(char[][] g, long want) throws Exception {
        legal(g);
        if (slow && (g.length > 7 || g.length > 4 && want > 20_000)) return;
        StringBuilder in = new StringBuilder().append(g.length).append('\n');
        for (char[] row : g) in.append(row).append('\n');
        String got = run(in.toString()).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("expected " + want + " but got " + got + (g.length < 9 ? " for\n" + in : " for n = " + g.length));
        }
        cases++;
    }

    static char[][] grid(String... rows) {
        char[][] g = new char[rows.length][];
        for (int i = 0; i < rows.length; i++) g[i] = rows[i].toCharArray();
        return g;
    }

    static char[][] empty(int n) {
        char[][] g = new char[n][n];
        for (char[] row : g) Arrays.fill(row, '.');
        return g;
    }

    static void refuse(String... rows) throws Exception {
        try {
            check(grid(rows), 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid grid was accepted: " + Arrays.toString(rows));
    }

    /** All complete grids, found square by square. */
    static void complete(char[][] g, int square, List<char[][]> found) {
        int n = g.length;
        if (square == n * n) {
            char[][] copy = new char[n][];
            for (int i = 0; i < n; i++) copy[i] = g[i].clone();
            found.add(copy);
            return;
        }
        int r = square / n, c = square % n;
        for (char letter : new char[] {'A', 'B', '.'}) {
            boolean good = true;
            int others = 0;                             // letters in this row
            if (letter != '.') {
                for (int i = 0; i < c; i++) if (g[r][i] == letter) good = false;
                for (int i = 0; i < r; i++) if (g[i][c] == letter) good = false;
            }
            g[r][c] = letter;
            if (c == n - 1) {
                for (int i = 0; i < n; i++) if (g[r][i] != '.') others++;
                if (others != 2) good = false;
            }
            if (good) complete(g, square + 1, found);
            g[r][c] = '.';
        }
    }

    /** Every legal starting grid, square by square. */
    static void starts(char[][] g, int square, List<char[][]> all) throws Exception {
        int n = g.length;
        if (square == n * n) {
            long fits = 0;
            for (char[][] full : all) {
                boolean same = true;
                for (int r = 0; r < n && same; r++) {
                    for (int c = 0; c < n; c++) if (g[r][c] != '.' && g[r][c] != full[r][c]) same = false;
                }
                if (same) fits++;
            }
            check(g, fits);
            return;
        }
        int r = square / n, c = square % n;
        for (char letter : new char[] {'.', 'A', 'B'}) {
            boolean good = true;
            if (letter != '.') {
                for (int i = 0; i < c; i++) if (g[r][i] == letter) good = false;
                for (int i = 0; i < r; i++) if (g[i][c] == letter) good = false;
            }
            if (!good) continue;
            g[r][c] = letter;
            starts(g, square + 1, all);
            g[r][c] = '.';
        }
    }

    /** ways[a][b]: the rows so far use the set a of columns for A and the set b for B. */
    static long table(char[][] g) {
        int n = g.length;
        long[][] ways = new long[1 << n][1 << n];
        ways[0][0] = 1;
        for (char[] row : g) {
            String s = new String(row);
            int givenA = s.indexOf('A'), givenB = s.indexOf('B');
            long[][] next = new long[1 << n][1 << n];
            for (int a = 0; a < 1 << n; a++) for (int b = 0; b < 1 << n; b++) {
                if (ways[a][b] == 0) continue;
                for (int x = 0; x < n; x++) for (int y = 0; y < n; y++) {
                    if (x == y || (a >> x & 1) == 1 || (b >> y & 1) == 1) continue;
                    if (givenA >= 0 ? x != givenA : row[x] != '.') continue;
                    if (givenB >= 0 ? y != givenB : row[y] != '.') continue;
                    next[a | 1 << x][b | 1 << y] += ways[a][b];
                }
            }
            ways = next;
        }
        return ways[(1 << n) - 1][(1 << n) - 1] % P;
    }

    static int[] shuffled(int n, Random random) {
        int[] p = new int[n];
        for (int i = 0; i < n; i++) {
            int j = random.nextInt(i + 1);
            p[i] = p[j];
            p[j] = i;
        }
        return p;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("fill")) slow = true;
        refuse("A");
        refuse("AA", "..");
        refuse("B.", "B.");
        refuse("A.", "...");
        refuse("C.", "..");

        // Examples, dry runs, edge cases of the page, the stored official test
        check(grid(".....", "..AB.", ".....", "B....", "...A."), 16);
        check(grid("A..", "...", ".B."), 1);
        check(grid("..", ".."), 2);
        check(grid("AB", "BA"), 1);
        check(grid("A.", ".B"), 0);
        check(grid("A.", ".."), 1);
        check(grid("A..", ".A.", "..A"), 2);
        check(grid("...", ".A.", "B.."), 1);
        check(grid("A.B..", "BA...", ".B.A.", "...BA", "....B"), 1);

        for (int n = 2; n <= 4; n++) {
            List<char[][]> all = new ArrayList<>();
            complete(empty(n), 0, all);
            if (all.size() != (n == 2 ? 2 : n == 3 ? 12 : 216)) throw new IllegalStateException("bad list for n = " + n);
            starts(empty(n), 0, all);
        }

        Random random = new Random(2429);
        for (int t = 0; t < 120; t++) {
            int n = 5 + t % 3;
            char[][] g = empty(n);
            int[] a = shuffled(n, random), b = shuffled(n, random);
            int some = 1 + random.nextInt(4);
            for (int r = 0; r < n; r++) {
                if (random.nextInt(4) < some) g[r][a[r]] = 'A';
                if (random.nextInt(4) < some && g[r][b[r]] == '.') g[r][b[r]] = 'B';
            }
            check(g, table(g));
        }

        long[] f = new long[501], d = new long[501];
        f[0] = d[0] = 1;
        for (int i = 1; i <= 500; i++) {
            f[i] = f[i - 1] * i % P;
            d[i] = (d[i - 1] * i + (i % 2 == 0 ? 1 : P - 1)) % P;
        }
        for (int n : new int[] {8, 50, 333, 499, 500}) {
            for (int k : new int[] {0, 1, n / 3, n / 2, n - 1, n}) {
                int[] a = shuffled(n, random), b = shuffled(n, random);
                for (char letter : new char[] {'A', 'B'}) {
                    char[][] g = empty(n);
                    for (int i = 0; i < k; i++) g[a[i]][b[i]] = letter;
                    check(g, f[n - k] * d[n] % P);
                }
                if (k == 1) continue;
                char[][] g = empty(n);                  // k complete rows and columns, the others are empty
                for (int i = 0; i < k; i++) {
                    g[a[i]][b[i]] = 'A';
                    g[a[i]][b[(i + 1) % k]] = 'B';
                }
                check(g, f[n - k] * d[n - k] % P);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
