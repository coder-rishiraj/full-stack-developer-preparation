import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Raab Game I page (run by `npm run problems:verify`).
 * Many games are right, so the test plays each printed game and counts the points. For n up to 6, a search over
 * all orders in this test says which scores exist. For larger n, the test uses the rule that the page proves,
 * and the search confirms this rule for the small n.
 * Slow rung: the program that searches the orders (it has a method "place") only gets n up to 7.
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

    static boolean rule(int n, int a, int b) {
        return a + b <= n && (a == 0) == (b == 0);
    }

    /** exists[a][b]: some order of player 2 ends with a : b against 1, 2, ..., n. */
    static boolean[][] search(int n) {
        boolean[][] exists = new boolean[n + 1][n + 1];
        search(n, 1, 0, 0, 0, exists);
        return exists;
    }

    static void search(int n, int c, int used, int a, int b, boolean[][] exists) {
        if (c > n) exists[a][b] = true;
        for (int d = 1; c <= n && d <= n; d++) {
            if ((used >> d & 1) == 0) search(n, c + 1, used | 1 << d, a + (c > d ? 1 : 0), b + (c < d ? 1 : 0), exists);
        }
    }

    static int[] cards(String line, int n) {
        String[] parts = line.trim().split("\\s+");
        if (parts.length != n) throw new AssertionError("wrong number of cards: " + line);
        boolean[] seen = new boolean[n + 1];
        int[] cards = new int[n];
        for (int i = 0; i < n; i++) {
            cards[i] = Integer.parseInt(parts[i]);
            if (cards[i] < 1 || cards[i] > n || seen[cards[i]]) throw new AssertionError("not all cards: " + line);
            seen[cards[i]] = true;
        }
        return cards;
    }

    static void check(List<int[]> games) throws Exception {
        if (games.isEmpty() || games.size() > 1000) throw new IllegalStateException("bad t");
        StringBuilder input = new StringBuilder().append(games.size()).append('\n');
        for (int[] g : games) {
            if (g.length != 3 || g[0] < 1 || g[0] > 100 || g[1] < 0 || g[2] < 0 || g[1] > g[0] || g[2] > g[0]) {
                throw new IllegalStateException("bad game");
            }
            input.append(g[0]).append(' ').append(g[1]).append(' ').append(g[2]).append('\n');
        }
        String[] lines = run(input.toString()).split("\n");
        int at = 0;
        for (int[] g : games) {
            String name = g[0] + " " + g[1] + " " + g[2];
            String word = lines[at++].trim();
            if (!word.equals(rule(g[0], g[1], g[2]) ? "YES" : "NO")) throw new AssertionError(name + ": wrong word " + word);
            cases++;
            if (word.equals("NO")) continue;
            int[] first = cards(lines[at++], g[0]), second = cards(lines[at++], g[0]);
            int a = 0, b = 0;
            for (int i = 0; i < g[0]; i++) {
                if (first[i] > second[i]) a++;
                if (first[i] < second[i]) b++;
            }
            if (a != g[1] || b != g[2]) throw new AssertionError(name + ": the game ends " + a + " : " + b);
        }
        if (at != lines.length) throw new AssertionError("extra lines");
    }

    static void addAll(List<int[]> games, int n) {
        for (int a = 0; a <= n; a++) for (int b = 0; b <= n; b++) games.add(new int[]{n, a, b});
    }

    public static void main(String[] args) throws Exception {
        boolean slow = false;
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("place")) slow = true;
        mustReject(() -> check(List.of(new int[]{101, 0, 0})));
        mustReject(() -> check(List.of(new int[]{3, 4, 0})));
        mustReject(() -> check(List.of(new int[]{0, 0, 0})));
        mustReject(() -> check(List.of()));

        for (int n = 1; n <= 6; n++) {                      // the rule against a complete search
            boolean[][] exists = search(n);
            for (int a = 0; a <= n; a++) {
                for (int b = 0; b <= n; b++) {
                    if (exists[a][b] != rule(n, a, b)) throw new IllegalStateException("the rule is wrong");
                }
            }
        }
        check(List.of(new int[]{4, 1, 2}, new int[]{2, 0, 1}, new int[]{3, 0, 0}, new int[]{2, 1, 1}, new int[]{4, 4, 1}));
        check(List.of(new int[]{5, 2, 1}, new int[]{3, 1, 1}, new int[]{1, 0, 0}, new int[]{1, 1, 1}, new int[]{4, 3, 0}));
        List<int[]> games = new ArrayList<>();
        for (int n = 1; n <= 7; n++) addAll(games, n);
        check(games);
        if (!slow) {
            for (int n = 8; n <= 100; n += n < 30 ? 1 : 10) {
                games.clear();
                addAll(games, n);
                for (int from = 0; from < games.size(); from += 1000) check(games.subList(from, Math.min(games.size(), from + 1000)));
            }
            Random random = new Random(3399);
            games.clear();
            for (int i = 0; i < 1000; i++) {
                int a = 1 + random.nextInt(99);
                games.add(new int[]{100, a, 1 + random.nextInt(100 - a)});
            }
            check(games);
            check(List.of(new int[]{100, 1, 99}, new int[]{100, 99, 1}, new int[]{100, 50, 50}, new int[]{100, 0, 0},
                new int[]{100, 100, 0}, new int[]{100, 100, 100}, new int[]{100, 1, 1}));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
