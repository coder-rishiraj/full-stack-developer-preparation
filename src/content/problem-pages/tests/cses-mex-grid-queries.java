import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.BitSet;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Mex Grid Queries page (run by `npm run problems:verify`).
 * The expected values come from a grid of 130 x 130 cells, filled with the definition from the statement and
 * bit sets. For large inputs the expected value is worked out on texts of 0s and 1s, digit by digit. This text
 * rule is first compared with the whole filled grid. The large official tests are here as well.
 * Slow rungs: the program that searches for each value (method "isTaken") only gets cells with y * x * (y + x)
 * up to 120,000, and the program with marks (method "fill") only cells with y * x * (y + x) up to 12 million.
 */
class Tests {
    static final int SIDE = 130;
    static int cases = 0;
    static long mostWork = Long.MAX_VALUE;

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

    static void guard(long y, long x) {
        if (y < 1 || x < 1 || y > 1_000_000_000 || x > 1_000_000_000) throw new IllegalStateException("bad cell");
    }

    static int[][] fillByDefinition() {
        int[][] grid = new int[SIDE + 1][SIDE + 1];
        BitSet[] column = new BitSet[SIDE + 1];
        for (int c = 1; c <= SIDE; c++) column[c] = new BitSet();
        for (int r = 1; r <= SIDE; r++) {
            BitSet row = new BitSet();
            for (int c = 1; c <= SIDE; c++) {
                BitSet seen = (BitSet) row.clone();
                seen.or(column[c]);
                grid[r][c] = seen.nextClearBit(0);
                row.set(grid[r][c]);
                column[c].set(grid[r][c]);
            }
        }
        return grid;
    }

    /** Compares the binary texts of y - 1 and x - 1 from the right: different digits give 1. */
    static long byText(long y, long x) {
        String a = Long.toString(y - 1, 2), b = Long.toString(x - 1, 2);
        long value = 0, place = 1;
        for (int i = 1; i <= Math.max(a.length(), b.length()); i++, place *= 2) {
            char p = i <= a.length() ? a.charAt(a.length() - i) : '0', s = i <= b.length() ? b.charAt(b.length() - i) : '0';
            if (p != s) value += place;
        }
        return value;
    }

    static void check(long y, long x, long want) throws Exception {
        guard(y, x);
        if (byText(y, x) != want) throw new IllegalStateException("bad expected value for " + y + " " + x);
        if ((double) y * x * (y + x) > mostWork) return;
        String got = run(y + " " + x + "\n").trim();
        if (!got.equals("" + want)) throw new AssertionError(y + " " + x + ": expected " + want + " but got " + got);
        cases++;
    }

    static void refuse(long y, long x) throws Exception {
        try {
            check(y, x, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("isTaken")) mostWork = 120_000;
            if (m.getName().equals("fill")) mostWork = 12_000_000;
        }
        refuse(0, 1);
        refuse(1, 0);
        refuse(1_000_000_001, 1);
        refuse(3, 5);                                       // the expected value 0 is wrong

        // Examples, dry runs and edge cases of the page
        check(3, 5, 6);
        check(7, 4, 5);
        check(1, 1, 0);
        check(1, 7, 6);
        check(7, 1, 6);
        check(6, 6, 0);
        check(4, 5, 7);
        check(5, 4, 7);
        check(1, 1_000_000_000, 999_999_999);
        check(1_000_000_000, 1, 999_999_999);
        check(1_000_000_000, 73_741_825, 1_073_741_823);    // larger than y and x
        check(536_870_912, 536_870_913, 1_073_741_823);
        // The stored official tests
        for (int y = 1; y <= 3; y++) for (int x = 1; x <= 3; x++) check(y, x, new int[][] {{0, 1, 2}, {1, 0, 3}, {2, 3, 0}}[y - 1][x - 1]);
        check(19_851_937, 686_709_248, 700_494_687);
        check(58_792_638, 990_685_865, 948_809_749);
        check(1_000_000_000, 1_000_000_000, 0);

        // Every cell of the filled grid
        int[][] grid = fillByDefinition();
        for (int y = 1; y <= SIDE; y++) for (int x = 1; x <= SIDE; x++) check(y, x, grid[y][x]);
        // Large random cells and cells next to powers of two
        Random random = new Random(1157);
        for (int i = 0; i < 20_000; i++) {
            long y = 1 + random.nextInt(1_000_000_000), x = 1 + random.nextInt(1_000_000_000);
            check(y, x, byText(y, x));
        }
        for (int i = 0; i < 30; i++) {
            for (int j = 0; j < 30; j++) {
                for (int d = 0; d <= 1; d++) {
                    long y = (1L << i) + d, x = (1L << j) + 1 - d;
                    if (y <= 1_000_000_000 && x <= 1_000_000_000) check(y, x, byText(y, x));
                }
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
