import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Letter Pair Move Game page (run by `npm run problems:verify`).
 * Many answers are right, so the test plays every printed turn and checks that it moves two neighbouring letters
 * into the gap, that the last row is sorted, and that there are at most 1000 turns. Whether a small start can be
 * solved, and in how many turns at least, comes from a search in the test that starts at all sorted rows.
 * All starts are tested for n = 1 to 5, and for n = 6 and 7 by the programs that build the answer directly.
 * Slow rung: the program that searches all rows (no method "peel" or "build") only gets n up to 5 and some starts
 * with n = 6, and its answers must be the shortest ones. The other programs must also keep the proven bounds.
 */
class Tests {
    static int cases = 0;
    static boolean peels = false, builds = false;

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

    static void guard(int n, String row) {
        if (n < 1 || n > 100 || row.length() != 2 * n) throw new IllegalStateException("bad size");
        int a = 0, b = 0, gap = row.indexOf("..");
        for (char c : row.toCharArray()) {
            if (c == 'A') a++;
            if (c == 'B') b++;
        }
        if (gap < 0 || a != n - 1 || b != n - 1) throw new IllegalStateException("bad row: " + row);
    }

    static void expectBad(int n, String row) {
        try {
            guard(n, row);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted " + row);
    }

    static boolean isSorted(String row) {
        return row.replace(".", "").matches("A*B*");
    }

    /** Is next reached from row by one turn? The changed boxes must be the gap and two neighbours with letters. */
    static boolean legal(String row, String next) {
        if (next.length() != row.length()) return false;
        int to = row.indexOf('.'), from = next.indexOf('.');
        if (from < 0 || from + 1 >= next.length() || next.charAt(from + 1) != '.' || Math.abs(from - to) < 2) return false;
        for (int i = 0; i < row.length(); i++) {
            char want = i == to || i == to + 1 ? row.charAt(from + i - to) : i == from || i == from + 1 ? '.' : row.charAt(i);
            if (next.charAt(i) != want) return false;
        }
        return true;
    }

    /** Fewest turns to a sorted row for all rows of this size that can be solved. Turns can be undone, so search from the end. */
    static Map<String, Integer> distances(int n) {
        Map<String, Integer> far = new HashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        for (String row : all(n)) {
            if (isSorted(row)) {
                far.put(row, 0);
                queue.add(row);
            }
        }
        while (!queue.isEmpty()) {
            String row = queue.remove();
            int gap = row.indexOf('.');
            for (int i = 0; i + 1 < row.length(); i++) {
                if (Math.abs(i - gap) < 2) continue;
                StringBuilder next = new StringBuilder(row);
                next.replace(gap, gap + 2, row.substring(i, i + 2));
                next.replace(i, i + 2, "..");
                if (far.putIfAbsent(next.toString(), far.get(row) + 1) == null) queue.add(next.toString());
            }
        }
        return far;
    }

    static List<String> all(int n) {
        List<String> rows = new ArrayList<>();
        for (int bits = 0; bits < 1 << (2 * n - 2); bits++) {
            if (Integer.bitCount(bits) != n - 1) continue;
            StringBuilder letters = new StringBuilder();
            for (int i = 0; i < 2 * n - 2; i++) letters.append((bits >> i & 1) == 0 ? 'A' : 'B');
            for (int gap = 0; gap <= 2 * n - 2; gap++) rows.add(new StringBuilder(letters).insert(gap, "..").toString());
        }
        return rows;
    }

    /** fewest: the smallest number of turns, -1 if there is no solution, -2 if it is not known. */
    static void check(int n, String start, int fewest) throws Exception {
        guard(n, start);
        String[] out = run(n + "\n" + start + "\n").trim().split("\\s+");
        int k = Integer.parseInt(out[0]);
        cases++;
        if (fewest == -1 || k == -1) {
            if (fewest != -1 || k != -1 || out.length != 1) throw new AssertionError(start + ": wrong answer about -1");
            return;
        }
        if (k < 0 || k > 1000 || out.length != k + 1) throw new AssertionError(start + ": wrong number of turns " + k);
        String row = start;
        for (int i = 1; i <= k; i++) {
            if (!legal(row, out[i])) throw new AssertionError(start + ": no turn leads from " + row + " to " + out[i]);
            row = out[i];
        }
        if (!isSorted(row)) throw new AssertionError(start + ": not sorted at the end: " + row);
        if (fewest >= 0 && k < fewest) throw new IllegalStateException("the test's own search is wrong for " + start);
        if (!peels && !builds && fewest >= 0 && k != fewest) throw new AssertionError(start + ": " + k + " turns, but " + fewest + " are enough");
        if (builds && n >= 4 && k > 3 * n) throw new AssertionError(start + ": more than 3n turns: " + k);
        if (peels && n >= 4 && k > 6 * (n - 4) + 5) throw new AssertionError(start + ": more than 6(n - 4) + 5 turns: " + k);
    }

    static void check(int n, String start) throws Exception {
        check(n, start, -2);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("peel")) peels = true;
            if (m.getName().equals("build")) builds = true;
        }
        boolean fast = peels || builds;
        expectBad(3, "AB..B");
        expectBad(3, "AB.B.A");
        expectBad(3, "AA..AB");
        expectBad(2, "A..C");
        expectBad(101, "A".repeat(100) + ".." + "B".repeat(100));

        check(3, "AB..BA", 2);                              // the official examples
        check(3, "ABAB..", -1);
        check(5, "BABAABB..A", 4);                          // the dry run
        check(1, "..", 0);
        check(2, "B..A", -1);
        check(2, "A..B", 0);
        check(4, "AAABBB..", 0);
        check(4, "BBBAA..A", 3);
        check(4, "B..AABBA", 2);

        int solvable = 0;
        for (int n = 1; n <= (fast ? 7 : 5); n++) {
            Map<String, Integer> far = distances(n);
            for (String start : all(n)) {
                check(n, start, far.getOrDefault(start, -1));
                if (n == 3 && far.containsKey(start)) solvable++;
                if (n >= 4 && !far.containsKey(start)) throw new IllegalStateException("no solution for " + start);
            }
        }
        if (solvable != 20) throw new IllegalStateException("20 of the 30 starts with n = 3 have a solution");

        Random random = new Random(2427);
        if (!fast) {
            Map<String, Integer> far = distances(6);
            List<String> starts = all(6);
            for (int i = 0; i < 100; i++) {
                String start = starts.get(random.nextInt(starts.size()));
                check(6, start, far.get(start));
            }
        } else {
            for (int n : new int[]{8, 20, 99, 100}) {
                int m = n - 1;
                String a = "A".repeat(m), b = "B".repeat(m);
                String[] rows = {a + b, b + a, "AB".repeat(m), "BA".repeat(m), "B" + a + b.substring(1), b.substring(1) + a + "B",
                    a.substring(1) + b + "A", "BBAA".repeat(m / 2) + "BA".repeat(m % 2)};
                for (String row : rows) {
                    for (int gap = 0; gap <= 2 * m; gap++) check(n, new StringBuilder(row).insert(gap, "..").toString());
                }
            }
            for (int round = 0; round < 1500; round++) {
                int n = round % 3 == 0 ? 100 : 4 + random.nextInt(97);
                int blocks = 1 + random.nextInt(12);        // long runs of one letter, or a good mixture
                StringBuilder row = new StringBuilder();
                int a = n - 1, b = n - 1;
                while (a + b > 0) {
                    boolean takeA = random.nextBoolean();
                    for (int i = random.nextInt(blocks); i >= 0; i--) {
                        if (takeA && a > 0) {
                            row.append('A');
                            a--;
                        } else if (!takeA && b > 0) {
                            row.append('B');
                            b--;
                        }
                    }
                }
                check(n, row.insert(random.nextInt(2 * n - 1), "..").toString());
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
