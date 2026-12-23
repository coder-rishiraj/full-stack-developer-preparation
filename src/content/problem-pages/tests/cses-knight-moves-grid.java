import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

/**
 * Tests for every "public class Main" on the Knight Moves Grid page (run by `npm run problems:verify`).
 * The expected board comes from rings: ring t holds every square that has no number yet and is one
 * knight move away from ring t - 1. Every n from 4 to 60 is tested, then 100, 333 and 1000.
 * Slow rungs: one search per square (method "movesToCorner") gets n up to 16, and the rounds over the
 * whole board (method "improve") get n up to 100.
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

    static String cut(String s) {
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    static int[][] expected(int n) {
        int[][] moves = new int[n][n];
        for (int[] row : moves) java.util.Arrays.fill(row, -1);
        java.util.List<int[]> ring = java.util.List.of(new int[] {0, 0});
        moves[0][0] = 0;
        for (int t = 1; !ring.isEmpty(); t++) {
            java.util.List<int[]> next = new java.util.ArrayList<>();
            for (int[] at : ring) {
                for (int r = Math.max(0, at[0] - 2); r <= Math.min(n - 1, at[0] + 2); r++) {
                    for (int c = Math.max(0, at[1] - 2); c <= Math.min(n - 1, at[1] + 2); c++) {
                        if (Math.abs(r - at[0]) * Math.abs(c - at[1]) != 2 || moves[r][c] != -1) continue;
                        moves[r][c] = t;
                        next.add(new int[] {r, c});
                    }
                }
            }
            ring = next;
        }
        return moves;
    }

    static void check(int n) throws Exception {
        if (n < 4 || n > 1000) throw new IllegalStateException("bad n: " + n);
        String[] lines = run(n + "\n").split("\n");
        if (lines.length != n) throw new AssertionError("n = " + n + ": " + lines.length + " lines");
        int[][] want = expected(n);
        for (int r = 0; r < n; r++) {
            String[] row = lines[r].trim().split(" ");
            if (row.length != n) throw new AssertionError("n = " + n + ", row " + r + ": " + row.length + " numbers");
            for (int c = 0; c < n; c++) {
                if (Integer.parseInt(row[c]) != want[r][c]) {
                    throw new AssertionError("n = " + n + " (" + r + ", " + c + "): expected " + want[r][c] + " but got " + row[c]);
                }
            }
        }
        cases++;
    }

    static void refuse(int n) throws Exception {
        try {
            check(n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n);
    }

    static void onPage(int n, String board) throws Exception {
        if (!cut(run(n + "\n").replaceAll("\\s+", " ").trim()).equals(cut(board))) throw new AssertionError("the page is wrong about n = " + n);
        cases++;
    }

    public static void main(String[] args) throws Exception {
        refuse(3);
        refuse(1001);
        onPage(4, "0 3 2 5 3 4 1 2 2 1 4 3 5 2 3 2");
        onPage(5, "0 3 2 3 2 3 4 1 2 3 2 1 4 3 2 3 2 3 2 3 2 3 2 3 4");
        onPage(8, "0 3 2 3 2 3 4 5 3 4 1 2 3 4 3 4 2 1 4 3 2 3 4 5 3 2 3 2 3 4 3 4 2 3 2 3 4 3 4 5 3 4 3 4 3 4 5 4 4 3 4 3 4 5 4 5 5 4 5 4 5 4 5 6");
        int limit = has("movesToCorner") ? 16 : has("improve") ? 100 : 1000;
        for (int n : new int[] {100, 333, 1000}) {
            if (n <= limit) check(n);
        }
        for (int n = 4; n <= Math.min(limit, 60); n++) check(n);
        System.out.println("PASS " + cases + " cases");
    }
}
