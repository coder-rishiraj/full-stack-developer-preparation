import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Monsters page (run by `npm run problems:verify`).
 * Any safe path is accepted: the checker walks the printed moves and tests at every moment t that no
 * monster can be on the same cell within t steps. The expected answer comes from two sets of cells that
 * grow step by step: where a monster can be at time t, and where a player who avoids them can be.
 * Slow rung: one search per monster (method "distancesFrom") gets no large map with many monsters.
 */
class Tests {
    static final int NO = -1;
    static int cases = 0;
    static boolean perMonster;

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
        int a = 0;
        for (String row : map) {
            if (row.length() < 1 || row.length() > 1000 || row.length() != map[0].length()) throw new IllegalStateException("bad m");
            for (char x : row.toCharArray()) {
                if (".#AM".indexOf(x) < 0) throw new IllegalStateException("bad character " + x);
                if (x == 'A') a++;
            }
        }
        if (a != 1) throw new IllegalStateException("needs one A");
    }

    static boolean[][] grow(String[] map, boolean[][] in) {
        int n = map.length, m = map[0].length();
        boolean[][] next = new boolean[n + 2][m + 2];
        for (int r = 1; r <= n; r++) {
            for (int c = 1; c <= m; c++) {
                next[r][c] = map[r - 1].charAt(c - 1) != '#' && (in[r][c] || in[r - 1][c] || in[r + 1][c] || in[r][c - 1] || in[r][c + 1]);
            }
        }
        return next;
    }

    static boolean[][] cells(String[] map, char kind) {
        boolean[][] in = new boolean[map.length + 2][map[0].length() + 2];
        for (int r = 0; r < map.length; r++) {
            for (int c = 0; c < map[0].length(); c++) in[r + 1][c + 1] = map[r].charAt(c) == kind;
        }
        return in;
    }

    /** The first moment at which the player can be on the boundary, or NO. */
    static int brute(String[] map) {
        int n = map.length, m = map[0].length();
        boolean[][] player = cells(map, 'A'), monsters = cells(map, 'M');
        for (int t = 0; t <= n * m; t++) {
            for (int r = 1; r <= n; r++) {
                for (int c = 1; c <= m; c++) {
                    if (monsters[r][c]) player[r][c] = false;
                    if (player[r][c] && (r == 1 || r == n || c == 1 || c == m)) return t;
                }
            }
            player = grow(map, player);
            monsters = grow(map, monsters);
        }
        return NO;
    }

    static void check(int want, String... map) throws Exception {
        validate(map);
        int n = map.length, m = map[0].length();
        if (n * m <= 400 && brute(map) != want) throw new IllegalStateException("the test is wrong: " + String.join("\n", map));
        String input = n + " " + m + "\n" + String.join("\n", map) + "\n";
        String[] out = run(input).trim().split("\\s+");
        String got = cut(input) + "got " + cut(String.join(" ", out)) + ": ";
        cases++;
        if (want == NO) {
            if (out.length != 1 || !out[0].equals("NO")) throw new AssertionError(got + "expected NO");
            return;
        }
        if (out.length != (want == 0 ? 2 : 3) || !out[0].equals("YES")) throw new AssertionError(got + "expected YES, a length and a path");
        if (!out[1].equals("" + want)) throw new AssertionError(got + "expected length " + want);
        String path = want == 0 ? "" : out[2];
        if (path.length() != want) throw new AssertionError(got + "the length does not fit the path");
        int r = 0, c;
        while (map[r].indexOf('A') < 0) r++;
        c = map[r].indexOf('A');
        boolean[][] monsters = n * m <= 400 ? cells(map, 'M') : null;
        for (char move : path.toCharArray()) {
            if (move == 'L') c--;
            else if (move == 'R') c++;
            else if (move == 'U') r--;
            else if (move == 'D') r++;
            else throw new AssertionError(got + "not a move: " + move);
            if (r < 0 || r == n || c < 0 || c == m || map[r].charAt(c) == '#') throw new AssertionError(got + "walks into a wall or off the map");
            if (monsters != null) {
                monsters = grow(map, monsters);
                if (monsters[r + 1][c + 1]) throw new AssertionError(got + "a monster can be there");
            }
        }
        if (r != 0 && r != n - 1 && c != 0 && c != m - 1) throw new AssertionError(got + "does not end on the boundary");
    }

    static void refuse(String... map) throws Exception {
        try {
            check(NO, map);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        perMonster = has("distancesFrom");
        refuse();
        refuse("A.", ".");
        refuse("..", "M.");
        refuse("A.", ".A");
        refuse("AB", "..");

        // Examples, dry runs and edge cases on the page
        check(5, "########", "#M..A..#", "#.#.M#.#", "#M#..#..", "#.######");
        check(3, "##.####", "#M.A..M", "####.##", "####.##");
        check(0, "A");
        check(0, "A.M");
        check(1, "...", ".A.", "...");
        check(NO, "###", "#A#", "###");
        check(NO, "#####", "#A.M#", "##.##");
        check(NO, "#####", "#A..#", "##.##", "#M..#", "##.##");
        check(2, "#####", "#A.#M", "##.##");
        check(NO, "####", "#A.#", "#M.#", "##.#");
        check(2, "###M#", "#A.##", "##.##");

        // Random maps
        Random random = new Random(1194);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(8), m = 1 + random.nextInt(8);
            int walls = random.nextInt(60), monsters = random.nextInt(20);
            char[] cells = new char[n * m];
            for (int i = 0; i < n * m; i++) {
                cells[i] = random.nextInt(100) < walls ? '#' : random.nextInt(100) < monsters ? 'M' : '.';
            }
            cells[n / 2 * m + m / 2] = 'A';
            String[] map = new String[n];
            for (int r = 0; r < n; r++) map[r] = new String(cells, r * m, m);
            check(brute(map), map);
        }

        // Large maps: 1000 x 1000, open, the player in the middle
        String[] open = new String[1000];
        Arrays.fill(open, ".".repeat(1000));
        open[500] = ".".repeat(500) + "A" + ".".repeat(499);
        check(499, open);
        open[999] = ".".repeat(400) + "M" + ".".repeat(599);   // right and down take 499 steps, and are safe
        check(499, open);
        // Corridors in every second row: one way of 499,500 + 996 steps, no monster
        String[] snake = new String[1000];
        for (int r = 0; r < 1000; r++) {
            StringBuilder row = new StringBuilder((r % 2 == 1 ? "." : "#").repeat(1000));
            row.setCharAt(0, '#');
            row.setCharAt(999, '#');
            if (r > 0 && r % 4 == 2) row.setCharAt(998, '.');
            if (r > 0 && r % 4 == 0) row.setCharAt(1, '.');
            snake[r] = row.toString();
        }
        snake[1] = "#A" + ".".repeat(997) + "#";
        check(499 * 997 + 998 + 0, snake);
        if (!perMonster) {
            // A ring of monsters on the whole boundary, and a map full of monsters
            open[0] = open[999] = "M".repeat(1000);
            for (int r = 1; r < 999; r++) open[r] = "M" + (r == 500 ? ".".repeat(499) + "A" + ".".repeat(498) : ".".repeat(998)) + "M";
            check(NO, open);
            Arrays.fill(open, "M".repeat(1000));
            open[500] = "M".repeat(500) + "A" + "M".repeat(499);
            check(NO, open);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
