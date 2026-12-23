import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Cut and Paste page (run by `npm run problems:verify`).
 * Small inputs are compared with a version that builds a new String with substring for each operation.
 * That would take too long for large inputs. There, the test takes 400 positions of the printed string and follows
 * each one back through all operations, from the last to the first, to the place in the first string where its
 * letter comes from. It also counts all letters. Both share no code with the page.
 * Slow rung: the program that works on the plain array (it has no method "split" or "cutAt") only gets inputs with
 * n * m up to 40 million.
 */
class Tests {
    static int cases = 0;
    static long mostWork = Long.MAX_VALUE;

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

    static void guard(String s, int[][] ops) {
        int n = s.length(), m = ops.length;
        if (n < 1 || n > 200_000 || m < 1 || m > 200_000) throw new IllegalStateException("bad size: " + n + " " + m);
        for (char c : s.toCharArray()) if (c < 'A' || c > 'Z') throw new IllegalStateException("bad letter: " + c);
        for (int[] g : ops) if (g[0] < 1 || g[0] > g[1] || g[1] > n) throw new IllegalStateException("bad range: " + g[0] + " " + g[1]);
    }

    static String plain(String s, int[][] ops) {
        for (int[] g : ops) {
            String front = s.substring(0, g[0] - 1), middle = s.substring(g[0] - 1, g[1]), behind = s.substring(g[1]);
            s = front + behind + middle;
        }
        return s;
    }

    /** The position (1..n) in the first string whose letter ends up at position p. */
    static int origin(int p, int n, int[][] ops) {
        for (int i = ops.length - 1; i >= 0; i--) {
            int a = ops[i][0], b = ops[i][1];
            int length = b - a + 1;
            if (p > n - length) p -= n - b;                  // it was inside of the piece
            else if (p >= a) p += length;                   // it stood behind the piece
        }
        return p;
    }

    static String answer(String s, int[][] ops) throws Exception {
        StringBuilder in = new StringBuilder().append(s.length()).append(' ').append(ops.length).append('\n').append(s).append('\n');
        for (int[] g : ops) in.append(g[0]).append(' ').append(g[1]).append('\n');
        return run(in.toString()).trim();
    }

    static void check(String s, int[][] ops, String want) throws Exception {
        guard(s, ops);
        if (!plain(s, ops).equals(want)) throw new IllegalStateException("bad expected string: " + want);
        for (int p = 1; p <= s.length(); p++) {              // both checks of this file must agree
            if (s.charAt(origin(p, s.length(), ops) - 1) != want.charAt(p - 1)) throw new IllegalStateException("bad check");
        }
        String got = answer(s, ops);
        if (!got.equals(want)) throw new AssertionError(s + " " + Arrays.deepToString(ops) + ": expected " + want + " but got " + got);
        cases++;
    }

    static void check(String s, String want, int... ends) throws Exception {
        int[][] ops = new int[ends.length / 2][];
        for (int i = 0; i < ops.length; i++) ops[i] = new int[] {ends[2 * i], ends[2 * i + 1]};
        check(s, ops, want);
    }

    static void refuse(String s, int... ends) throws Exception {
        try {
            check(s, s, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void large(Random random, int n, int[][] ops) throws Exception {
        if ((long) n * ops.length > mostWork) return;
        char[] letters = new char[n];
        int[] count = new int[128];
        for (int i = 0; i < n; i++) count[letters[i] = (char) ('A' + random.nextInt(26))]++;
        String s = new String(letters);
        guard(s, ops);
        String got = answer(s, ops);
        if (got.length() != n) throw new AssertionError("expected " + n + " letters, got " + got.length());
        for (int i = 0; i < n; i++) count[got.charAt(i)]--;
        for (int c : count) if (c != 0) throw new AssertionError("the letters are not the same ones");
        for (int k = 0; k < 400; k++) {
            int p = k == 0 ? 1 : k == 1 ? n : 1 + random.nextInt(n);
            if (got.charAt(p - 1) != s.charAt(origin(p, n, ops) - 1)) throw new AssertionError("n = " + n + ": wrong letter at " + p);
        }
        cases++;
    }

    static int[] range(Random random, int n) {
        int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
        return new int[] {Math.min(a, b), Math.max(a, b)};
    }

    public static void main(String[] args) throws Exception {
        boolean quick = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("split") || m.getName().equals("cutAt") || m.getName().equals("splay")) quick = true;
        }
        if (!quick) mostWork = 40_000_000;
        refuse("AB", 2, 1);
        refuse("AB", 0, 1);
        refuse("AB", 1, 3);
        refuse("Ab", 1, 1);
        refuse("AB");

        // Examples, dry runs and edge cases of the page
        check("AYBABTU", "AYABTUB", 3, 5, 3, 5);
        check("ABCDEFGH", "HCDEBFGA", 3, 5, 2, 4, 1, 1);
        check("ABCDE", "BCDEA", 1, 5, 5, 5, 1, 1);
        check("Q", "Q", 1, 1, 1, 1);
        check("ABCDE", "ABCDE", 1, 5);
        check("ABCDE", "ABCDE", 3, 5);
        check("ABCDE", "CDEAB", 1, 2);
        check("ABCDE", "ACDEB", 2, 2);
        check("AAAA", "AAAA", 1, 2, 2, 3, 1, 4);
        check("ABCDEF", "ABCDEF", 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1);
        check("ABCDEF", "FABCDE", 3, 6, 1, 5, 4, 6);
        check("AB", "BA", 1, 1);
        // The smallest stored official test
        check("QNJPEVJUXH", "QHNPUEVJJX", 10, 10, 7, 10, 2, 9, 4, 4, 7, 8, 5, 9, 9, 10, 9, 10, 5, 10, 8, 8);

        // Random small inputs
        Random random = new Random(2072);
        for (int round = 0; round < 3000; round++) {
            int n = 1 + random.nextInt(round % 10 == 0 ? 90 : 9), m = 1 + random.nextInt(round % 10 == 0 ? 120 : 12);
            int kinds = round % 3 == 0 ? 2 : 26;
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < n; i++) s.append((char) ('A' + random.nextInt(kinds)));
            int[][] ops = new int[m][];
            for (int i = 0; i < m; i++) ops[i] = range(random, n);
            check(s.toString(), ops, plain(s.toString(), ops));
        }
        // Large inputs
        int most = 200_000;
        int[][] some = new int[4000][], many = new int[most][], ends = new int[most][], inner = new int[most][];
        for (int i = 0; i < some.length; i++) some[i] = range(random, 10_000);
        for (int i = 0; i < most; i++) {
            many[i] = range(random, most);
            ends[i] = i % 3 == 0 ? new int[] {1, most} : i % 3 == 1 ? new int[] {1, 1} : new int[] {most, most};
            inner[i] = new int[] {50_000 + i % 7, 150_000 - i % 5};
        }
        large(random, 10_000, some);
        large(random, most, many);
        large(random, most, ends);
        large(random, most, inner);
        int[][] tiny = new int[most][];
        for (int i = 0; i < most; i++) tiny[i] = range(random, 3);
        large(random, 3, tiny);
        System.out.println("PASS " + cases + " cases");
    }
}
