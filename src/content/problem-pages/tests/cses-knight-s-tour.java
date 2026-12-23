import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Tests for every "public class Main" on the Knight's Tour page (run by `npm run problems:verify`).
 * Any valid tour is accepted: 64 different numbers from 1 to 64, the 1 on the given square (x = column, y = row), and
 * a knight move between any two numbers in a row. There are only 64 possible inputs, so the fast programs get all of
 * them. That includes the 12 official tests stored with this site.
 * Slow rungs: the plain search (no method "exits") gets six first squares, for which it needs between 140,000 and
 * 5.3 million calls. The one with the check (method "hopeless") gets the 49 that need fewer than 200,000 calls.
 */
class Tests {
    static final String PLAIN = "21 72 53 51 45 68";
    /** More than 200,000 calls, or not finished within 60 million, for the search with the check. */
    static final String HARD_FOR_CHECK = "12 22 38 41 43 46 47 48 63 64 74 83 85 87 88";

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

    /** null if the output is a valid tour from column x and row y, or else what is wrong. */
    static String problem(int x, int y, String output) {
        if (x < 1 || x > 8 || y < 1 || y > 8) throw new IllegalStateException("not a square: " + x + " " + y);
        String[] lines = output.strip().split("\n");
        if (lines.length != 8) return "not 8 lines";
        int[] rowOf = new int[65], columnOf = new int[65];
        for (int row = 1; row <= 8; row++) {
            int[] numbers = Arrays.stream(lines[row - 1].trim().split("\\s+")).mapToInt(Integer::parseInt).toArray();
            if (numbers.length != 8) return "not 8 numbers in line " + row;
            for (int column = 1; column <= 8; column++) {
                int k = numbers[column - 1];
                if (k < 1 || k > 64) return "bad number " + k;
                if (rowOf[k] != 0) return "twice: " + k;
                rowOf[k] = row;
                columnOf[k] = column;
            }
        }
        if (columnOf[1] != x || rowOf[1] != y) return "the 1 is on the wrong square";
        for (int k = 2; k <= 64; k++) {
            int across = Math.abs(columnOf[k] - columnOf[k - 1]), down = Math.abs(rowOf[k] - rowOf[k - 1]);
            if (Math.min(across, down) != 1 || Math.max(across, down) != 2) return "no knight move to " + k;
        }
        return null;
    }

    static void mustFail(int x, int y, String output) {
        if (problem(x, y, output) == null) throw new AssertionError("a wrong board was accepted");
    }

    public static void main(String[] args) throws Exception {
        String example = "8 1 10 13 6 3 20 17 \n11 14 7 2 19 16 23 4 \n26 9 12 15 24 5 18 21 \n49 58 25 28 51 22 33 30 \n"
                + "40 27 50 59 32 29 52 35 \n57 48 41 44 37 34 31 62 \n42 39 46 55 60 63 36 53 \n47 56 43 38 45 54 61 64\n";
        if (problem(2, 1, example) != null) throw new AssertionError("the official example was refused");
        mustFail(1, 2, example);                            // column and row mixed up
        mustFail(2, 1, example.replace("64", "63"));
        mustFail(2, 1, example.replace("64", "0"));
        mustFail(2, 1, example.replace("8 1 10 13", "10 1 8 13"));
        mustFail(2, 1, example.substring(0, 100));
        try {
            problem(0, 9, example);
            throw new AssertionError("an invalid first square was accepted");
        } catch (IllegalStateException expected) {
            // this is what should happen
        }

        boolean exits = false, check = false;
        for (Method method : Main.class.getDeclaredMethods()) {
            exits |= method.getName().equals("exits");
            check |= method.getName().equals("hopeless");
        }
        int cases = 0;
        for (int x = 1; x <= 8; x++) {
            for (int y = 1; y <= 8; y++) {
                String square = "" + x + y;
                if (!exits && !PLAIN.contains(square)) continue;
                if (check && HARD_FOR_CHECK.contains(square)) continue;
                String wrong = problem(x, y, run(x + " " + y + "\n"));
                if (wrong != null) throw new AssertionError(x + " " + y + ": " + wrong);
                cases++;
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
