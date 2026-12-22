import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Chessboard and Queens page (run by `npm run problems:verify`).
 * The expected number comes from a separate brute force: all 40,320 orders of the columns, one after
 * the other, checked queen against queen. The first approach (a method "peaceful",
 * but no field "colUsed") looks at up to 8^8 boards per input, so its random boards have more reserved squares.
 */
class Tests {
    static int cases = 0;
    static final List<int[]> SOLUTIONS = new ArrayList<>();   // of the empty board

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

    /** Goes through all orders of 0..7 by swapping, and keeps those without a shared diagonal. */
    static void orders(int[] p, int fixed) {
        if (fixed == 8) {
            for (int i = 0; i < 8; i++) {
                for (int j = i + 1; j < 8; j++) {
                    if (p[i] + i == p[j] + j || p[i] - i == p[j] - j) return;
                }
            }
            SOLUTIONS.add(p.clone());
            return;
        }
        for (int i = fixed; i < 8; i++) {
            int t = p[fixed];
            p[fixed] = p[i];
            p[i] = t;
            orders(p, fixed + 1);
            p[i] = p[fixed];
            p[fixed] = t;
        }
    }

    static boolean legal(String input) {
        String[] lines = input.split("\n", -1);
        if (lines.length != 9 || !lines[8].isEmpty()) return false;
        for (int r = 0; r < 8; r++) if (!lines[r].matches("[.*]{8}")) return false;
        return true;
    }

    static void check(String input) throws Exception {
        if (!legal(input)) throw new IllegalStateException("bad test case:\n" + input);
        String[] lines = input.split("\n");
        int want = 0;
        for (int[] p : SOLUTIONS) {
            boolean free = true;
            for (int r = 0; r < 8; r++) if (lines[r].charAt(p[r]) == '*') free = false;
            if (free) want++;
        }
        String got = run(input).trim();
        if (!got.equals("" + want)) throw new AssertionError("expected " + want + " but got " + got + " for\n" + input);
        cases++;
    }

    static void check(String input, int want) throws Exception {
        String got = run(input).trim();
        if (!got.equals("" + want)) throw new AssertionError("expected " + want + " but got " + got + " for\n" + input);
        check(input);
    }

    static void rejects(String input) throws Exception {
        try {
            check(input);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid board was accepted:\n" + input);
    }

    static String rows(String... rows) {
        return String.join("\n", rows) + "\n";
    }

    static boolean hasMethod(String name) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(name)) return true;
        return false;
    }

    static boolean hasField(String name) {
        for (Field f : Main.class.getDeclaredFields()) if (f.getName().equals(name)) return true;
        return false;
    }

    public static void main(String[] args) throws Exception {
        orders(new int[] {0, 1, 2, 3, 4, 5, 6, 7}, 0);
        if (SOLUTIONS.size() != 92) throw new AssertionError("brute force found " + SOLUTIONS.size());
        boolean slow = hasMethod("peaceful") && !hasField("colUsed");
        String e = "........", full = "********";
        rejects(rows(e, e, e, e, e, e, e));
        rejects(rows(e, e, e, e, e, e, e, "......."));
        rejects(rows(e, e, e, e, e, e, e, ".......x"));

        // The CSES example, the edge cases and the dry runs on the page
        check(rows(e, e, "..*.....", e, e, ".....**.", "...*....", e), 65);
        check(rows(e, e, e, e, e, e, e, e), 92);
        check(rows(full, full, full, full, full, full, full, full), 0);
        check(rows(e, e, e, full, e, e, e, e), 0);
        check(rows(".*******", ".*******", ".*******", ".*******", ".*******", ".*******", ".*******", ".*******"), 0);
        check(rows(".*******", "****.***", "*******.", "*****.**", "**.*****", "******.*", "*.******", "***.****"), 1);
        check(rows(".*******", "****.***", "*******.", "*****.**", "**.*****", "******.*", "***.****", "*.******"), 0);
        check(rows(".*******", "****..**", "*******.", "*****.**", "**.***.*", "******.*", "*.*.****", "*.*.****"), 1);
        check(rows("*.......", ".*......", "..*.....", "...*....", "....*...", ".....*..", "......*.", ".......*"));
        // The board with only one reserved square, for every square
        if (!slow) {
            for (int square = 0; square < 64; square++) {
                StringBuilder b = new StringBuilder(rows(e, e, e, e, e, e, e, e));
                b.setCharAt(square / 8 * 9 + square % 8, '*');
                check(b.toString());
            }
        }
        // Random boards, from nearly free to nearly full
        Random random = new Random(1624);
        for (int t = 0; t < (slow ? 200 : 600); t++) {
            double reserved = slow ? 0.35 + 0.5 * random.nextDouble() : random.nextDouble();
            int[] keep = SOLUTIONS.get(random.nextInt(92));   // often leave one solution possible
            boolean open = random.nextInt(4) > 0;
            StringBuilder b = new StringBuilder();
            for (int r = 0; r < 8; r++) {
                for (int c = 0; c < 8; c++) {
                    b.append(random.nextDouble() < reserved && !(open && keep[r] == c) ? '*' : '.');
                }
                b.append('\n');
            }
            check(b.toString());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
