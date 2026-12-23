import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Coin Grid page (run by `npm run problems:verify`).
 * Any smallest list of moves is accepted: the moves are carried out, and no coin may be left. The right number
 * comes from a table over all sets of columns (n up to 12), or from the way the grid was built.
 * Slow rungs: the program that decides coin by coin (a method "clear") only gets grids with n up to 6; the one that
 * tries all sets of rows (a program with no method besides main) gets n up to 12.
 */
class Tests {
    static int cases = 0;
    static int sizeLimit = 100;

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

    /** Refuses input that the statement does not allow. */
    static void valid(String[] grid) {
        int n = grid.length;
        if (n < 1 || n > 100) throw new IllegalStateException("bad n: " + n);
        for (String row : grid) {
            if (row.length() != n) throw new IllegalStateException("bad row length");
            for (char x : row.toCharArray()) if (x != '.' && x != 'o') throw new IllegalStateException("bad character");
        }
    }

    /** rows[gone] = the fewest rows needed if exactly the columns of this set are removed. */
    static int fewest(String[] grid) {
        int n = grid.length, best = 2 * n;
        int[] rows = new int[1 << n];
        for (String row : grid) {
            int coins = 0;
            for (int c = 0; c < n; c++) if (row.charAt(c) == 'o') coins |= 1 << c;
            for (int gone = 0; gone < 1 << n; gone++) if ((coins & ~gone) != 0) rows[gone]++;
        }
        for (int gone = 0; gone < 1 << n; gone++) best = Math.min(best, rows[gone] + Integer.bitCount(gone));
        return best;
    }

    static String wrong(int want, String[] grid, String output) {
        String[] got = output.trim().split("\\s+");
        int n = grid.length;
        if (!got[0].equals("" + want)) return got[0] + " moves instead of " + want;
        if (got.length != 1 + 2 * want) return "wrong number of lines";
        boolean[][] gone = new boolean[3][n + 1];
        for (int i = 1; i < got.length; i += 2) {
            int kind = Integer.parseInt(got[i]), number = Integer.parseInt(got[i + 1]);
            if (kind < 1 || kind > 2 || number < 1 || number > n) return "bad move: " + kind + " " + number;
            gone[kind][number] = true;
        }
        for (int r = 1; r <= n; r++) {
            for (int c = 1; c <= n; c++) {
                if (grid[r - 1].charAt(c - 1) == 'o' && !gone[1][r] && !gone[2][c]) return "a coin is left in row " + r + ", column " + c;
            }
        }
        return null;
    }

    static void expect(int want, String... grid) throws Exception {
        valid(grid);
        int n = grid.length;
        if (n <= 12 && fewest(grid) != want) throw new IllegalStateException("bad expected value");
        if (n > sizeLimit) return;
        String output = run(n + "\n" + String.join("\n", grid) + "\n"), problem = wrong(want, grid, output);
        if (problem != null) {
            throw new AssertionError((n <= 12 ? Arrays.toString(grid) + " printed " + output : "n = " + n) + ": " + problem);
        }
        cases++;
    }

    static void refuse(int want, String... grid) throws Exception {
        try {
            expect(want, grid);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(grid));
    }

    static String[] random(int n, double share, Random r) {
        String[] grid = new String[n];
        for (int i = 0; i < n; i++) {
            StringBuilder row = new StringBuilder();
            for (int c = 0; c < n; c++) row.append(r.nextDouble() < share ? 'o' : '.');
            grid[i] = row.toString();
        }
        return grid;
    }

    /**
     * `moves` lines are chosen, and all coins lie on them. For each line, one coin is put where no other chosen line
     * goes and no other such coin shares its row or column. So `moves` moves are enough and needed.
     */
    static String[] built(int n, int rows, int columns, double share, Random r) {
        int[] rowAt = shuffled(n, r), columnAt = shuffled(n, r);
        char[][] grid = new char[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                boolean onRow = i < rows, onColumn = j < columns;
                boolean fixed = onRow && j == columns + i || onColumn && i == rows + j;
                boolean coin = fixed || (onRow || onColumn) && r.nextDouble() < share;
                grid[rowAt[i]][columnAt[j]] = coin ? 'o' : '.';
            }
        }
        String[] lines = new String[n];
        for (int i = 0; i < n; i++) lines[i] = new String(grid[i]);
        return lines;
    }

    static int[] shuffled(int n, Random r) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            int j = r.nextInt(i + 1);
            a[i] = a[j];
            a[j] = i;
        }
        return a;
    }

    public static void main(String[] args) throws Exception {
        boolean onlyMain = true;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("clear")) sizeLimit = 6;
            onlyMain &= m.getName().equals("main") || m.isSynthetic();
        }
        if (onlyMain) sizeLimit = 12;
        refuse(0);
        refuse(1, "o.", "o");
        refuse(1, "x");
        refuse(2, "o.", "o.");                              // wrong expected value
        String[] small = {"oo", "o."};
        for (String output : new String[] {"1\n1 1", "2\n1 1\n1 1", "2\n1 1\n2 2", "2\n1 1", "3\n1 1\n1 2\n2 1"}) {
            if (wrong(2, small, output) == null) throw new AssertionError("a wrong answer was accepted: " + output);
        }
        if (wrong(2, small, "2\n1 1\n2 1\n") != null) throw new AssertionError("a right answer was refused");

        // Examples, dry runs, edge cases
        expect(2, "..o", "o.o", "...");
        expect(4, "oo...", "o.o..", "o..o.", "....o", "....o");
        expect(3, "oo..", "o.o.", "o..o", "....");
        expect(0, ".");
        expect(1, "o");
        expect(0, "...", "...", "...");
        expect(3, "ooo", "ooo", "ooo");
        expect(1, "...", "ooo", "...");
        expect(1, ".o.", ".o.", ".o.");
        expect(3, "o..", ".o.", "..o");
        expect(2, "ooo", "o..", "o..");
        expect(2, ".oo.", "....", "..o.", "..o.");          // an official test

        Random r = new Random(45);
        for (int bits = 0; bits < 512; bits++) {            // every grid with n = 3
            String[] grid = {"", "", ""};
            for (int i = 0; i < 9; i++) grid[i / 3] += (bits >> i & 1) != 0 ? "o" : ".";
            expect(fewest(grid), grid);
        }
        for (int t = 0; t < 1500; t++) {
            String[] grid = random(1 + r.nextInt(6), 0.1 + 0.6 * r.nextDouble(), r);
            expect(fewest(grid), grid);
        }
        for (int t = 0; t < 150; t++) {
            String[] grid = random(7 + r.nextInt(6), 0.05 + 0.4 * r.nextDouble(), r);
            expect(fewest(grid), grid);
        }
        // The largest inputs
        int n = 100;
        for (int t = 0; t < 12; t++) {
            int rows = r.nextInt(70), columns = r.nextInt(n - rows + 1);
            expect(rows + columns, built(n, rows, columns, t % 3 == 0 ? 1 : r.nextDouble() * 0.2, r));
        }
        String[] full = new String[n], empty = new String[n], stairs = new String[n];
        for (int i = 0; i < n; i++) {
            full[i] = "o".repeat(n);
            empty[i] = ".".repeat(n);
            stairs[i] = "o".repeat(i + 1) + ".".repeat(n - i - 1);
        }
        expect(n, full);
        expect(0, empty);
        expect(n, stairs);
        System.out.println("PASS " + cases + " cases");
    }
}
