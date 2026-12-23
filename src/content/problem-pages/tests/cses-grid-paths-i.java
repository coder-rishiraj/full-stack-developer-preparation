import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Grid Paths I page (run by `npm run problems:verify`).
 * Small grids are compared with a walk along every possible word of right and down moves. Large grids are
 * compared with a count that goes backwards from the end, diagonal by diagonal, and empty grids with an
 * exact binomial coefficient.
 * Slow rung: the plain recursion (method "ways") only gets grids up to n = 10, because its calls grow
 * about four times with each step of n.
 */
class Tests {
    static final long MOD = 1_000_000_007L;
    static int cases = 0;
    static int limit = 1000;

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

    /** Tries every word of n-1 downs and n-1 rights. */
    static long brute(String[] g) {
        int n = g.length, moves = 2 * n - 2;
        long found = 0;
        for (int word = 0; word < 1 << moves; word++) {
            if (Integer.bitCount(word) != n - 1) continue;
            int r = 0, c = 0;
            boolean free = g[0].charAt(0) == '.';
            for (int i = 0; i < moves && free; i++) {
                if ((word >> i & 1) == 1) r++;
                else c++;
                free = g[r].charAt(c) == '.';
            }
            if (free) found++;
        }
        return found % MOD;
    }

    /** Counts the ways from each cell to the end, one diagonal after the other, starting at the end. */
    static long backwards(String[] g) {
        int n = g.length;
        long[] next = new long[n + 1];                      // index = row, for the diagonal r + c = d + 1
        for (int d = 2 * n - 2; d >= 0; d--) {
            long[] now = new long[n + 1];
            for (int r = Math.max(0, d - n + 1); r <= Math.min(n - 1, d); r++) {
                if (g[r].charAt(d - r) == '*') continue;
                now[r] = d == 2 * n - 2 ? 1 : (next[r] + next[r + 1]) % MOD;
            }
            next = now;
        }
        return next[0];
    }

    static long binomial(int n) {
        BigInteger b = BigInteger.ONE;
        for (int i = 1; i < n; i++) b = b.multiply(BigInteger.valueOf(n - 1 + i)).divide(BigInteger.valueOf(i));
        return b.mod(BigInteger.valueOf(MOD)).longValue();
    }

    static void check(String... g) throws Exception {
        int n = g.length;
        if (n < 1 || n > 1000) throw new IllegalStateException("bad n: " + n);
        for (String line : g) {
            if (line.length() != n || !line.matches("[.*]*")) throw new IllegalStateException("bad line: " + line);
        }
        long want = backwards(g);
        if (n <= 6 && brute(g) != want) throw new AssertionError("the two references differ");
        if (n > limit) return;
        String got = run(n + "\n" + String.join("\n", g) + "\n").trim();
        if (!got.equals("" + want)) throw new AssertionError("n = " + n + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(long want, String... g) throws Exception {
        if (backwards(g) != want) throw new IllegalStateException("bad expected value " + want);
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

    static String[] open(int n) {
        String[] g = new String[n];
        Arrays.fill(g, ".".repeat(n));
        return g;
    }

    static String[] random(Random random, int n, double traps) {
        String[] g = new String[n];
        for (int r = 0; r < n; r++) {
            StringBuilder line = new StringBuilder();
            for (int c = 0; c < n; c++) line.append(random.nextDouble() < traps ? '*' : '.');
            g[r] = line.toString();
        }
        return g;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("ways")) limit = 10;
        }
        refuse();
        refuse("..", ".");
        refuse(".x", "..");
        refuse("...", "...");

        expect(3, "....", ".*..", "...*", "*...");
        expect(0, "*.", "..");
        expect(0, "..", ".*");
        expect(1, ".");
        expect(0, "*");
        expect(5, "..*", "...", "...");
        expect(3, ".*.", "...", "...");
        expect(3, "...", "*..", "...");
        expect(0, ".*", "*.");
        expect(0, "...", "***", "...");
        expect(20, open(4));
        expect(333606206, open(18));
        for (int n = 1; n <= 40; n++) expect(binomial(n), open(n));

        // Every grid of size 1, 2 and 3
        for (int n = 1; n <= 3; n++) {
            for (int mask = 0; mask < 1 << n * n; mask++) {
                String[] g = new String[n];
                for (int r = 0; r < n; r++) {
                    g[r] = "";
                    for (int c = 0; c < n; c++) g[r] += (mask >> (r * n + c) & 1) == 1 ? '*' : '.';
                }
                check(g);
            }
        }
        Random random = new Random(36);
        for (int t = 0; t < 300; t++) check(random(random, 1 + random.nextInt(6), random.nextDouble() * 0.5));
        for (int t = 0; t < 60; t++) check(random(random, 7 + random.nextInt(60), random.nextDouble() * 0.2));
        expect(965601742, open(1000));
        check(random(random, 1000, 0.01));
        check(random(random, 1000, 0.1));
        String[] blocked = open(1000);                      // closed around the start
        blocked[0] = ".*" + ".".repeat(998);
        blocked[1] = "*" + ".".repeat(999);
        expect(0, blocked);
        System.out.println("PASS " + cases + " cases");
    }
}
