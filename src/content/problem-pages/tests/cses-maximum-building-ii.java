import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Maximum Building II page (run by `npm run problems:verify`).
 *
 * Small maps are compared with a brute force that grows every rectangle. The empty 1000 x 1000 map
 * has a closed form, (n - h + 1)(m - w + 1) places per size; denser random maps are compared with the same brute force, which is fast there.
 *
 * `tryEveryPlace` costs about n * n * m * m / 4, so its large maps shrink to 40 x 40.
 * `walkUpFromCorners` costs up to n * n * m / 2 and keeps the full size.
 */
class Tests {
    static int cases = 0;
    static final boolean SLOW = declares("tryEveryPlace");

    public static void main(String[] args) throws Exception {
        // The examples of the page.
        expect("4 7\n...*.*.\n.*.....\n.......\n......*\n", "24 17 13 9 6 3 1  16 9 7 5 3 1 0  9 3 2 1 0 0 0  3 0 0 0 0 0 0");
        expect("2 3\n..*\n...\n", "5 3 1  2 1 0");

        // Official CSES tests stored with the site (public/tests/cses/cses-maximum-building-ii.json).
        expect("10 10\n"
                + "..........\n"
                + "..........\n"
                + "..........\n"
                + "..........\n"
                + "..........\n"
                + "..........\n"
                + "..........\n"
                + "..........\n"
                + "..........\n"
                + "..........\n",
                "100 90 80 70 60 50 40 30 20 10\n"
                + "90 81 72 63 54 45 36 27 18 9\n"
                + "80 72 64 56 48 40 32 24 16 8\n"
                + "70 63 56 49 42 35 28 21 14 7\n"
                + "60 54 48 42 36 30 24 18 12 6\n"
                + "50 45 40 35 30 25 20 15 10 5\n"
                + "40 36 32 28 24 20 16 12 8 4\n"
                + "30 27 24 21 18 15 12 9 6 3\n"
                + "20 18 16 14 12 10 8 6 4 2\n"
                + "10 9 8 7 6 5 4 3 2 1\n");
        expect("10 10\n"
                + "..........\n"
                + ".*.*......\n"
                + "........*.\n"
                + "..***...**\n"
                + "..........\n"
                + "..*.......\n"
                + "..*.......\n"
                + "........*.\n"
                + "*.........\n"
                + ".*...*..*.\n",
                "85 65 51 41 33 25 17 10 5 2\n"
                + "65 42 27 18 12 7 3 0 0 0\n"
                + "51 30 17 9 5 2 1 0 0 0\n"
                + "38 21 10 4 2 0 0 0 0 0\n"
                + "30 16 7 2 1 0 0 0 0 0\n"
                + "22 11 4 0 0 0 0 0 0 0\n"
                + "14 7 3 0 0 0 0 0 0 0\n"
                + "9 5 2 0 0 0 0 0 0 0\n"
                + "5 3 1 0 0 0 0 0 0 0\n"
                + "2 1 0 0 0 0 0 0 0 0\n");
        expect("10 10\n"
                + "*....***.*\n"
                + "**.*...**.\n"
                + "**.*...***\n"
                + "..********\n"
                + "***...****\n"
                + "*.*....*.*\n"
                + "*.***...*.\n"
                + "*....****.\n"
                + "*.**..*..*\n"
                + ".*.*.**.*.\n",
                "45 20 10 3 0 0 0 0 0 0\n"
                + "18 5 2 0 0 0 0 0 0 0\n"
                + "6 0 0 0 0 0 0 0 0 0\n"
                + "1 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n");
        expect("10 10\n"
                + "**********\n"
                + "**********\n"
                + "**********\n"
                + "**********\n"
                + "**********\n"
                + "**********\n"
                + "**********\n"
                + "**********\n"
                + "**********\n"
                + "**********\n",
                "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n"
                + "0 0 0 0 0 0 0 0 0 0\n");

        // Edge cases from section 3.
        expect("1 1\n.\n", "1");
        expect("1 1\n*\n", "0");
        expect("1 5\n.....\n", "5 4 3 2 1");
        expect("3 1\n.\n.\n.\n", "3 2 1");
        expect("2 2\n**\n**\n", "0 0 0 0");
        expect("2 2\n..\n..\n", "4 2 2 1");

        // Every map up to 3 x 4, then random ones.
        for (int n = 1; n <= 3; n++) {
            for (int m = 1; m <= 4; m++) {
                for (int code = 0; code < 1 << (n * m); code++) {
                    StringBuilder sb = new StringBuilder(n + " " + m + "\n");
                    for (int i = 0; i < n * m; i++) {
                        sb.append((code >> i & 1) == 1 ? '*' : '.');
                        if (i % m == m - 1) sb.append('\n');
                    }
                    expect(sb.toString(), print(bruteForce(trees(sb.toString()))));
                }
            }
        }
        Random random = new Random(1148);
        for (int round = 0; round < 1000; round++) {
            String map = forest(1 + random.nextInt(12), 1 + random.nextInt(12), random.nextDouble() * 0.6, random);
            expect(map, print(bruteForce(trees(map))));
        }

        // The largest maps.
        int size = SLOW ? 40 : 1000;
        expect(forest(size, size, 0, random), print(emptyMap(size, size)));
        expect(forest(size, size, 1, random), print(new int[size + 1][size + 1]));
        expect(forest(1, size, 0, random), print(emptyMap(1, size)));
        expect(forest(size, 1, 0, random), print(emptyMap(size, 1)));
        for (double density : new double[] {0.05, 0.3}) {
            String map = forest(size, size, density, random);
            expect(map, print(bruteForce(trees(map))));
        }

        // The test inputs themselves must be valid.
        expectInvalid("0 1\n");
        expectInvalid("1 1001\n" + ".".repeat(1001) + "\n");
        expectInvalid("2 2\n..\n");
        expectInvalid("2 2\n..\n...\n");
        expectInvalid("1 2\n.#\n");

        System.out.println("PASS " + cases + " cases");
    }

    static int[][] emptyMap(int n, int m) {
        int[][] place = new int[n + 1][m + 1];
        for (int h = 1; h <= n; h++) {
            for (int w = 1; w <= m; w++) place[h][w] = (n - h + 1) * (m - w + 1);
        }
        return place;
    }

    static String print(int[][] place) {
        StringBuilder sb = new StringBuilder();
        for (int h = 1; h < place.length; h++) {
            for (int w = 1; w < place[h].length; w++) sb.append(place[h][w]).append(' ');
        }
        return sb.toString();
    }

    /** A map in which each square is a tree with the given probability. */
    static String forest(int n, int m, double trees, Random random) {
        StringBuilder sb = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) sb.append(random.nextDouble() < trees ? '*' : '.');
            sb.append('\n');
        }
        return sb.toString();
    }

    static boolean[][] trees(String input) {
        StringTokenizer t = new StringTokenizer(input);
        int n = Integer.parseInt(t.nextToken()), m = Integer.parseInt(t.nextToken());
        boolean[][] tree = new boolean[n][m];
        for (int r = 0; r < n; r++) {
            String row = t.nextToken();
            for (int c = 0; c < m; c++) tree[r][c] = row.charAt(c) == '*';
        }
        return tree;
    }

    static void requireValid(String input) {
        StringTokenizer t = new StringTokenizer(input);
        int n = Integer.parseInt(t.nextToken()), m = Integer.parseInt(t.nextToken());
        require(n >= 1 && n <= 1000 && m >= 1 && m <= 1000, "bad size");
        require(t.countTokens() == n, "bad number of rows");
        while (t.hasMoreTokens()) {
            String row = t.nextToken();
            require(row.length() == m, "bad row length");
            for (char c : row.toCharArray()) require(c == '.' || c == '*', "bad square");
        }
    }

    /** place[h][w]: in how many places an h x w building fits; every rectangle is grown square by square. */
    static int[][] bruteForce(boolean[][] tree) {
        int n = tree.length, m = tree[0].length;
        int[][] place = new int[n + 1][m + 1];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) {
                int limit = m - c;                               // free width of all rows r .. down
                for (int down = r; down < n && limit > 0; down++) {
                    int w = 0;
                    while (w < limit && !tree[down][c + w]) w++;
                    limit = w;
                    for (int width = 1; width <= limit; width++) place[down - r + 1][width]++;
                }
            }
        }
        return place;
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    /** Runs the program and compares its output with the expected one, number by number. */
    static void expect(String input, String want) throws Exception {
        requireValid(input);
        StringTokenizer a = new StringTokenizer(run(input));
        StringTokenizer b = new StringTokenizer(want);
        int at = 0;
        while (a.hasMoreTokens() && b.hasMoreTokens()) {
            String got = a.nextToken(), expected = b.nextToken();
            at++;
            if (!got.equals(expected)) fail(input, "number " + at + " is " + got + ", expected " + expected);
        }
        if (a.hasMoreTokens() || b.hasMoreTokens()) fail(input, "the output has the wrong length");
        cases++;
    }

    static void fail(String input, String message) {
        throw new AssertionError(message + "\ninput:\n" + (input.length() > 300 ? input.substring(0, 300) + "..." : input));
    }

    static void expectInvalid(String input) {
        try {
            requireValid(input);
        } catch (IllegalArgumentException e) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid test input: " + input);
    }

    static void require(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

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
}
