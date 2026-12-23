import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Labyrinth page (run by `npm run problems:verify`).
 * Any shortest path is accepted: the checker walks the printed moves over the map. The expected length
 * comes from a set of cells that grows by one step at a time, and from the construction for large maps.
 * Slow rungs: the search over all paths (method "walk") gets maps with at most 16 cells and thin mazes.
 * The repeated sweeps (method "sweep") skip the large maps that need about one sweep per step.
 */
class Tests {
    static final int NONE = -1;
    static int cases = 0;
    static boolean allPaths, sweeps;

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

    static void validate(String[] map) {
        if (map.length < 1 || map.length > 1000) throw new IllegalStateException("bad n");
        int a = 0, b = 0;
        for (String row : map) {
            if (row.length() < 1 || row.length() > 1000 || row.length() != map[0].length()) throw new IllegalStateException("bad m");
            for (char x : row.toCharArray()) {
                if (".#AB".indexOf(x) < 0) throw new IllegalStateException("bad character " + x);
                if (x == 'A') a++;
                if (x == 'B') b++;
            }
        }
        if (a != 1 || b != 1) throw new IllegalStateException("needs one A and one B");
    }

    /** Length of a shortest path: after t rounds, "in" holds the cells that t steps or fewer can reach. */
    static int brute(String[] map) {
        int n = map.length, m = map[0].length();
        boolean[][] in = new boolean[n + 2][m + 2];
        for (int r = 0; r < n; r++) if (map[r].indexOf('A') >= 0) in[r + 1][map[r].indexOf('A') + 1] = true;
        for (int t = 1; t <= n * m; t++) {
            boolean[][] next = new boolean[n + 2][m + 2];
            for (int r = 1; r <= n; r++) {
                for (int c = 1; c <= m; c++) {
                    if (map[r - 1].charAt(c - 1) == '#') continue;
                    next[r][c] = in[r][c] || in[r - 1][c] || in[r + 1][c] || in[r][c - 1] || in[r][c + 1];
                    if (next[r][c] && map[r - 1].charAt(c - 1) == 'B') return t;
                }
            }
            in = next;
        }
        return NONE;
    }

    static void check(int want, String... map) throws Exception {
        validate(map);
        int n = map.length, m = map[0].length();
        if (n * m <= 200 && brute(map) != want) throw new IllegalStateException("the test is wrong: " + String.join("\n", map));
        String input = n + " " + m + "\n" + String.join("\n", map) + "\n";
        String[] out = run(input).trim().split("\\s+");
        String got = cut(input) + "got " + cut(String.join(" ", out)) + ": ";
        cases++;
        if (want == NONE) {
            if (out.length != 1 || !out[0].equals("NO")) throw new AssertionError(got + "expected NO");
            return;
        }
        if (out.length != 3 || !out[0].equals("YES")) throw new AssertionError(got + "expected YES, a length and a path");
        if (!out[1].equals("" + want) || out[2].length() != want) throw new AssertionError(got + "expected length " + want);
        int r = 0, c;
        while (map[r].indexOf('A') < 0) r++;
        c = map[r].indexOf('A');
        for (char move : out[2].toCharArray()) {
            if (move == 'L') c--;
            else if (move == 'R') c++;
            else if (move == 'U') r--;
            else if (move == 'D') r++;
            else throw new AssertionError(got + "not a move: " + move);
            if (r < 0 || r == n || c < 0 || c == m || map[r].charAt(c) == '#') throw new AssertionError(got + "walks into a wall or off the map");
        }
        if (map[r].charAt(c) != 'B') throw new AssertionError(got + "does not end at B");
    }

    static void refuse(String... map) throws Exception {
        try {
            check(NONE, map);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** Corridors in every second row, joined at alternating ends. A in the first corridor, B at the far end. */
    static String[] snake(int n, int m, boolean upwards) {
        String[] map = new String[n];
        for (int r = 0; r < n; r++) {
            StringBuilder row = new StringBuilder((r % 2 == 0 ? "." : "#").repeat(m));
            if (r % 4 == 1) row.setCharAt(m - 1, '.');
            if (r % 4 == 3) row.setCharAt(0, '.');
            if (r == 0) row.setCharAt(0, upwards ? 'B' : 'A');
            if (r == n - 1) row.setCharAt(r % 4 == 0 ? m - 1 : 0, upwards ? 'A' : 'B');
            map[r] = row.toString();
        }
        return map;
    }

    public static void main(String[] args) throws Exception {
        allPaths = has("walk");
        sweeps = has("sweep");
        refuse();
        refuse("A.", "B");
        refuse("A.", "..");
        refuse("AB", "B.");
        refuse("AB", "x.");

        // Examples, dry runs and edge cases on the page
        check(9, "########", "#.A#...#", "#.##.#B#", "#......#", "########");
        check(4, ".B..", ".##.", "...A");
        check(1, "AB");
        check(1, "B", "A");
        check(NONE, "A#B");
        check(NONE, "A#.", "##.", "..B");
        check(6, "A.....B");
        check(6, "B.....A");
        check(4, "A..", "...", "..B");
        check(16, snake(5, 5, false));
        check(16, snake(5, 5, true));

        // Random maps
        Random random = new Random(1193);
        for (int t = 0; t < 1500; t++) {
            int n = 1 + random.nextInt(allPaths ? 4 : 7), m = 1 + random.nextInt(allPaths ? 4 : 7);
            if (n * m < 2) continue;
            int walls = random.nextInt(50);
            char[] cells = new char[n * m];
            for (int i = 0; i < n * m; i++) cells[i] = random.nextInt(100) < walls ? '#' : '.';
            int a = random.nextInt(n * m), b = random.nextInt(n * m);
            if (a == b) b = (a + 1) % (n * m);
            cells[a] = 'A';
            cells[b] = 'B';
            String[] map = new String[n];
            for (int r = 0; r < n; r++) map[r] = new String(cells, r * m, m);
            check(brute(map), map);
        }

        // Large maps
        if (!allPaths) {
            String[] open = new String[1000];
            java.util.Arrays.fill(open, ".".repeat(1000));
            open[0] = "A" + ".".repeat(999);
            open[999] = ".".repeat(999) + "B";
            check(1998, open);
            open[1] = "#".repeat(1000);
            check(NONE, open);
            check(60 * 100 + 118, snake(119, 101, false));
        }
        if (!allPaths && !sweeps) {
            check(500 * 999 + 998, snake(999, 1000, false));
            check(500 * 999 + 998, snake(999, 1000, true));
            String[] open = new String[1000];
            java.util.Arrays.fill(open, ".".repeat(1000));
            open[0] = "B" + ".".repeat(999);
            open[999] = ".".repeat(999) + "A";
            check(1998, open);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
