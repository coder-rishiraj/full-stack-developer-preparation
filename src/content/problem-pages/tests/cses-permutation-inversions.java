import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Permutation Inversions page (run by `npm run problems:verify`).
 * For n up to 7 all permutations are listed and their inversions counted; every k is asked. For larger n the
 * reference builds a whole table row by row with the rule f(i, j) = f(i, j - 1) + f(i - 1, j) - f(i - 1, j - i), and
 * checks that each row adds up to i!. Four large answers are official CSES results.
 * Slow rungs: the list of all permutations (method "count") only gets n up to 8. The program with three loops
 * (method "insert") only gets inputs with n * n * k up to 200 million. The others get n = 500 with every kind of k.
 */
class Tests {
    static final long MOD = 1_000_000_007;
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

    /** Runs the program and compares all printed tokens. */
    static void compare(String input, String want) throws Exception {
        String[] got = run(input).trim().split("\\s+"), expected = want.trim().split("\\s+");
        for (int i = 0; i < Math.max(got.length, expected.length); i++) {
            String g = i < got.length ? got[i] : "nothing", e = i < expected.length ? expected[i] : "nothing";
            if (!g.equals(e)) {
                throw new AssertionError("token " + (i + 1) + ": expected " + e + " but got " + g
                        + (input.length() < 300 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    interface Action {
        void run() throws Exception;
    }

    /** The guard must refuse this case. */
    static void refuse(Action action) throws Exception {
        try {
            action.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static long[][] table;

    static void guard(int n, int k) {
        if (n < 1 || n > 500 || k < 0 || k > n * (n - 1) / 2) throw new IllegalStateException("bad input");
    }

    /** Row i holds the answers for all j; rows are only kept where they are needed. */
    static void build(int most) {
        table = new long[most + 1][];
        long[] row = {1};
        long factorial = 1;
        table[1] = row;
        for (int i = 2; i <= most; i++) {
            long[] next = new long[i * (i - 1) / 2 + 1];
            long total = 0;
            for (int j = 0; j < next.length; j++) {
                long x = j > 0 ? next[j - 1] : 0;
                if (j < row.length) x += row[j];
                if (j >= i) x += MOD - row[j - i];
                next[j] = x % MOD;
                total += next[j];
            }
            factorial = factorial * i % MOD;
            if (total % MOD != factorial) throw new IllegalStateException("the reference is wrong");
            row = next;
            if (i <= 60 || i % 50 == 0 || i >= 499) table[i] = row;
        }
    }

    static void check(int n, int k) throws Exception {
        guard(n, k);
        if (has("count") && n > 8) return;
        if (has("insert") && (long) n * n * k > 200_000_000) return;
        compare(n + " " + k + "\n", "" + table[n][k]);
    }

    static int[] brute(int n) {
        int[] found = new int[n * (n - 1) / 2 + 1];
        place(new int[n], 0, found);
        return found;
    }

    static void place(int[] p, int i, int[] found) {
        if (i == p.length) {
            int wrong = 0;
            for (int a = 0; a < i; a++) for (int b = a + 1; b < i; b++) if (p[a] > p[b]) wrong++;
            found[wrong]++;
            return;
        }
        for (int x = 1; x <= p.length; x++) {
            boolean used = false;
            for (int j = 0; j < i; j++) used |= p[j] == x;
            if (used) continue;
            p[i] = x;
            place(p, i + 1, found);
        }
    }

    public static void main(String[] args) throws Exception {
        refuse(() -> guard(0, 0));
        refuse(() -> guard(501, 0));
        refuse(() -> guard(4, 7));
        refuse(() -> guard(4, -1));
        build(500);
        compare("4 3\n", "6");
        compare("5 4\n", "20");
        for (int n = 1; n <= 7; n++) {
            int[] found = brute(n);
            for (int k = 0; k < found.length; k++) {
                if (found[k] != table[n][k]) throw new IllegalStateException("the reference is wrong");
                check(n, k);
            }
        }
        for (int k = 0; k <= 28; k++) check(8, k);
        if (table[500][42] != 419492620 || table[500][0] != 1) throw new IllegalStateException("the reference is wrong");
        Random random = new Random(2229);
        for (int round = 0; round < 200; round++) {
            int n = 1 + random.nextInt(60);
            check(n, random.nextInt(n * (n - 1) / 2 + 1));
        }
        if (!has("count") && !has("insert")) compare("123 123\n", "85465268");
        int all = 500 * 499 / 2;
        for (int k : new int[] {0, 1, 2, 42, 499, 500, 501, all / 2 - 1, all / 2, all / 2 + 1, all - 1, all}) check(500, k);
        check(499, 499 * 498 / 4);
        for (int round = 0; round < 6; round++) check(500, random.nextInt(all + 1));
        System.out.println("PASS " + cases + " cases");
    }
}
