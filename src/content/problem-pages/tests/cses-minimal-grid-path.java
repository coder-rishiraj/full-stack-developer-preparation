import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Minimal Grid Path page (run by `npm run problems:verify`).
 * The expected string comes from the other direction: every square gets the rank of its best string to the
 * end among the squares of its diagonal, and a walk from the start follows the smaller rank. For n up to 6
 * this reference is itself compared with a list of all paths.
 * Slow rungs: trying every path (method "best") only gets n up to 9, and one string per square (method
 * "smaller") only gets n up to 300, because it copies n^3 letters. The others also get n = 3000.
 */
class Tests {
    static int cases = 0;
    static int limit = 3000;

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

    /** Every path is a number with 2n - 2 bits, n - 1 of them set (moves down). */
    static String allPaths(String[] g) {
        int n = g.length, moves = 2 * n - 2;
        String best = null;
        for (int bits = 0; bits < 1 << moves; bits++) {
            if (Integer.bitCount(bits) != n - 1) continue;
            StringBuilder s = new StringBuilder().append(g[0].charAt(0));
            for (int i = 0, r = 0, c = 0; i < moves; i++) {
                if ((bits >> i & 1) == 1) r++;
                else c++;
                s.append(g[r].charAt(c));
            }
            if (best == null || s.toString().compareTo(best) < 0) best = s.toString();
        }
        return best;
    }

    static String byRanks(String[] g) {
        int n = g.length;
        int[][] rank = new int[n][n];
        for (int d = 2 * n - 3; d >= 0; d--) {
            int[] place = new int[26 * n + 1];              // counting sort by (letter, rank of the rest)
            for (int pass = 0; pass < 2; pass++) {
                for (int r = Math.max(0, d - n + 1); r <= Math.min(d, n - 1); r++) {
                    int c = d - r, rest = n;
                    if (r + 1 < n) rest = Math.min(rest, rank[r + 1][c]);
                    if (c + 1 < n) rest = Math.min(rest, rank[r][c + 1]);
                    int key = (g[r].charAt(c) - 'A') * n + rest;
                    if (pass == 0) place[key + 1] = 1;
                    else rank[r][c] = place[key];
                }
                if (pass == 0) for (int k = 1; k < place.length; k++) place[k] += place[k - 1];
            }
        }
        StringBuilder s = new StringBuilder().append(g[0].charAt(0));
        for (int r = 0, c = 0; r + c < 2 * n - 2; ) {
            if (c == n - 1 || r < n - 1 && rank[r + 1][c] < rank[r][c + 1]) r++;
            else c++;
            s.append(g[r].charAt(c));
        }
        return s.toString();
    }

    static void check(String... g) throws Exception {
        int n = g.length;
        if (n < 1 || n > 3000) throw new IllegalStateException("bad n: " + n);
        for (String row : g) {
            if (row.length() != n) throw new IllegalStateException("bad row length: " + row.length());
            for (int c = 0; c < n; c++) {
                if (row.charAt(c) < 'A' || row.charAt(c) > 'Z') throw new IllegalStateException("bad letter");
            }
        }
        if (n > limit) return;
        String want = byRanks(g);
        if (n <= 6 && !allPaths(g).equals(want)) throw new IllegalStateException("the references differ");
        String got = run(n + "\n" + String.join("\n", g) + "\n");
        if (!got.equals(want)) {
            throw new AssertionError("n = " + n + (n < 9 ? " " + String.join(" ", g) : "") + ": expected "
                + (n < 60 ? want : "another string") + " but got " + (n < 60 ? got : "a wrong one"));
        }
        cases++;
    }

    static void expect(String want, String... g) throws Exception {
        if (!byRanks(g).equals(want)) throw new IllegalStateException("bad expected value " + want);
        check(g);
    }

    static void refuse(String... g) throws Exception {
        try {
            check(g);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static String[] grid(int n, int letters, Random random) {
        String[] g = new String[n];
        for (int r = 0; r < n; r++) {
            StringBuilder row = new StringBuilder(n);
            for (int c = 0; c < n; c++) row.append((char) ('A' + random.nextInt(letters)));
            g[r] = row.toString();
        }
        return g;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("best")) limit = 9;
            if (m.getName().equals("smaller")) limit = 300;
        }
        refuse();
        refuse("AB");
        refuse("AB", "A");
        refuse("Ab", "AA");
        refuse("A ", "AA");

        // Examples, dry runs, edge cases
        expect("AAABACA", "AACA", "BABC", "ABDA", "AACA");
        expect("AAAAAAA", "AAAA", "ABAB", "BAAA", "AAAA");
        expect("A", "A");
        expect("Z", "Z");
        expect("ABA", "AC", "BA");
        expect("AAA", "AA", "BA");
        expect("ZZZ", "ZZ", "ZZ");
        expect("AAAAA", "AAA", "AAA", "AAA");
        expect("AAAAABA", "AAAA", "AAAA", "BBBB", "AAAA");
        expect("CBCABABBACBBABACBBA", "CBCDCCDBCA", "DDACDDCACA", "DBBCDCBAAA", "DAABBACBDC", "ACDBACBBBA",
            "DDADCCCABA", "BCABDCABDC", "ADCBADCDAB", "CCBBBDDDCB", "BCDBDBDCAA");

        Random random = new Random(36);
        for (int t = 0; t < 400; t++) check(grid(1 + random.nextInt(6), 1 + random.nextInt(4), random));
        for (int t = 0; t < 40; t++) check(grid(7 + random.nextInt(3), 1 + random.nextInt(3), random));
        for (int t = 0; t < 40; t++) check(grid(10 + random.nextInt(60), 1 + random.nextInt(26), random));
        check(grid(300, 1, random));
        check(grid(300, 2, random));
        if (limit == 3000) {                                // the largest grids
            check(grid(3000, 1, random));
            check(grid(3000, 2, random));
            check(grid(3000, 26, random));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
