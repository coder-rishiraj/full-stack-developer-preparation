import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Counting Rooms page (run by `npm run problems:verify`).
 * Expected values come from a simple group table (quick-find), or are known from the construction.
 * The rung that repeats rounds (method "smaller") gets maps with at most 2,500 squares. The
 * recursive rung (method "fill") overflows the default stack on large open maps, so for maps
 * above 10,000 squares it runs in a thread with a 1 GB stack. The recommended rung runs all
 * maps on the default stack.
 */
class Tests {
    static int cases = 0;
    static boolean rounds = false, recursive = false;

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

    static void validate(String[] map) {
        if (map.length < 1 || map.length > 1000 || map[0].length() < 1 || map[0].length() > 1000) throw new IllegalStateException("bad size");
        for (String row : map) {
            if (row.length() != map[0].length() || !row.matches("[.#]*")) throw new IllegalStateException("bad row");
        }
    }

    /** Quick-find: renames whole groups. Only for small maps. */
    static int rooms(String[] map) {
        int m = map[0].length(), count = 0;
        int[] group = new int[map.length * m];
        for (int i = 0; i < group.length; i++) {
            group[i] = -1;
            if (map[i / m].charAt(i % m) != '.') continue;
            group[i] = i;
            count++;
            for (int j : new int[] {i >= m ? i - m : -1, i % m > 0 ? i - 1 : -1}) {
                if (j < 0 || group[j] < 0 || group[j] == group[i]) continue;
                int from = group[j], to = group[i];
                for (int k = 0; k <= i; k++) if (group[k] == from) group[k] = to;
                count--;
            }
        }
        return count;
    }

    static void check(int want, String... map) throws Exception {
        validate(map);
        int squares = map.length * map[0].length();
        if (rounds && squares > 2_500) return;
        StringBuilder input = new StringBuilder(map.length + " " + map[0].length() + "\n");
        for (String row : map) input.append(row).append('\n');
        String[] got = new String[1];
        if (recursive && squares > 10_000) {
            Throwable[] failure = new Throwable[1];
            Thread t = new Thread(null, () -> {
                try {
                    got[0] = run(input.toString());
                } catch (Throwable e) {
                    failure[0] = e;
                }
            }, "deep", 1L << 30);
            t.start();
            t.join();
            if (failure[0] != null) throw new AssertionError(failure[0]);
        } else {
            got[0] = run(input.toString());
        }
        if (!got[0].equals("" + want)) {
            throw new AssertionError((squares < 100 ? Arrays.toString(map) : map.length + " rows") + ": expected " + want + " but got " + got[0]);
        }
        cases++;
    }

    static void refuse(String... map) throws Exception {
        try {
            check(0, map);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid map was accepted");
    }

    static String[] build(int n, int m, java.util.function.IntBinaryOperator floor) {
        String[] map = new String[n];
        for (int r = 0; r < n; r++) {
            StringBuilder row = new StringBuilder(m);
            for (int c = 0; c < m; c++) row.append(floor.applyAsInt(r, c) != 0 ? '.' : '#');
            map[r] = row.toString();
        }
        return map;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("smaller")) rounds = true;
            if (m.getName().equals("fill")) recursive = true;
        }
        refuse("..", ".");
        refuse(".x");
        refuse("");
        refuse(".".repeat(1001));

        // Examples, dry runs and edge cases on the page
        check(3, "########", "#..#...#", "####.#.#", "#..#...#", "########");
        check(2, "...#.", "##.#.", "...#.");
        check(1, ".");
        check(0, "#");
        check(0, "###", "###");
        check(3, ".#.#.");
        check(2, ".#", "#.");
        check(1, "...", "...", "...");
        for (int side : new int[] {21, 41}) check(1, build(side, side, (r, c) -> r % 2 == 0 || c == (r % 4 == 1 ? side - 1 : 0) ? 1 : 0));

        Random random = new Random(29);
        for (int t = 0; t < 1500; t++) {
            double share = random.nextDouble();
            String[] map = build(1 + random.nextInt(12), 1 + random.nextInt(12), (r, c) -> random.nextDouble() < share ? 1 : 0);
            check(rooms(map), map);
        }
        for (int t = 0; t < 10; t++) {
            String[] map = build(50, 50, (r, c) -> random.nextInt(10) < 6 ? 1 : 0);
            check(rooms(map), map);
        }

        // The largest maps: open, only wall, a chessboard, a corridor that winds, thin maps
        check(1, build(1000, 1000, (r, c) -> 1));
        check(0, build(1000, 1000, (r, c) -> 0));
        check(500_000, build(1000, 1000, (r, c) -> (r + c) % 2));
        check(1, build(997, 1000, (r, c) -> r % 2 == 0 || c == (r % 4 == 1 ? 999 : 0) ? 1 : 0));
        check(1, build(1, 1000, (r, c) -> 1));
        check(1, build(1000, 1, (r, c) -> 1));
        System.out.println("PASS " + cases + " cases");
    }
}
