import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Mex Grid Construction page (run by `npm run problems:verify`).
 * There is one right grid for each n. The test builds it from the definition, with a hash set for each square,
 * and compares every number for all n from 1 to 100. Even the slowest program is fast enough for all of them.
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

    interface Action {
        void run() throws Exception;
    }

    static void mustReject(Action guarded) throws Exception {
        try {
            guarded.run();
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted an invalid test case");
    }

    static int[][] expected(int n) {
        int[][] grid = new int[n][n];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                Set<Integer> seen = new HashSet<>();
                for (int k = 0; k < c; k++) seen.add(grid[r][k]);
                for (int k = 0; k < r; k++) seen.add(grid[k][c]);
                while (seen.contains(grid[r][c])) grid[r][c]++;
            }
        }
        return grid;
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > 100) throw new IllegalStateException("bad n");
        int[][] want = expected(n);
        String[] lines = run(n + "\n").split("\n");
        if (lines.length != n) throw new AssertionError("n = " + n + ": " + lines.length + " rows");
        for (int r = 0; r < n; r++) {
            String[] row = lines[r].trim().split("\\s+");
            if (row.length != n) throw new AssertionError("n = " + n + ": wrong length of row " + r);
            for (int c = 0; c < n; c++) {
                if (Integer.parseInt(row[c]) != want[r][c]) throw new AssertionError("n = " + n + ": wrong number in " + r + ", " + c);
            }
        }
        cases++;
    }

    public static void main(String[] args) throws Exception {
        mustReject(() -> check(0));
        mustReject(() -> check(101));
        int[][] five = expected(5);                         // the official example
        if (five[1][4] != 5 || five[2][4] != 6 || five[3][4] != 7 || five[4][4] != 0) throw new IllegalStateException("bad reference");
        for (int n = 1; n <= 100; n++) check(n);
        System.out.println("PASS " + cases + " cases");
    }
}
