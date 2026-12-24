import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;

/**
 * Tests for every "public class Main" on the Collecting Numbers Distribution page (run by `npm run problems:verify`).
 * For n up to 7 all arrays are listed and the rounds are really played. For n up to 60 the reference uses exact
 * BigInteger numbers and the sum of (-1)^j (n+1 over j) (k-j)^n. For large n the tests check the sum n!, the
 * symmetry, and closed formulas for k = 1, 2, 3.
 * Slow rungs: the list of all arrays (method "fill") only gets n up to 7, the table with the place of the last
 * number (method "insert") only n up to 120. The others also get n = 5000.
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

    static void guard(int n) {
        if (n < 1 || n > 5000) throw new IllegalStateException("bad n");
    }

    static boolean skip(int n) {
        return has("fill") && n > 7 || has("insert") && n > 120;
    }

    /** Plays the rounds of the statement. */
    static int play(int[] x) {
        int next = 1, rounds = 0;
        while (next <= x.length) {
            rounds++;
            for (int v : x) if (v == next) next++;
        }
        return rounds;
    }

    static void place(int[] x, int i, long[] found) {
        if (i == x.length) {
            found[play(x)]++;
            return;
        }
        for (int v = 1; v <= x.length; v++) {
            boolean used = false;
            for (int j = 0; j < i; j++) used |= x[j] == v;
            if (used) continue;
            x[i] = v;
            place(x, i + 1, found);
        }
    }

    static BigInteger exact(int n, int k) {
        BigInteger sum = BigInteger.ZERO, choose = BigInteger.ONE;
        for (int j = 0; j < k; j++) {
            BigInteger term = choose.multiply(BigInteger.valueOf(k - j).pow(n));
            sum = j % 2 == 0 ? sum.add(term) : sum.subtract(term);
            choose = choose.multiply(BigInteger.valueOf(n + 1 - j)).divide(BigInteger.valueOf(j + 1));
        }
        return sum;
    }

    static long power(long base, int e) {
        return BigInteger.valueOf(base).modPow(BigInteger.valueOf(e), BigInteger.valueOf(MOD)).longValue();
    }

    static void large(int n) throws Exception {
        guard(n);
        if (skip(n)) return;
        String[] got = run(n + "\n").trim().split("\\s+");
        if (got.length != n) throw new AssertionError("expected " + n + " numbers, got " + got.length);
        long sum = 0, factorial = 1;
        for (int k = 1; k <= n; k++) {
            long x = Long.parseLong(got[k - 1]);
            if (x < 0 || x >= MOD) throw new AssertionError("not a remainder: " + x);
            if (!got[k - 1].equals(got[n - k])) throw new AssertionError("not symmetric at " + k);
            sum = (sum + x) % MOD;
            factorial = factorial * k % MOD;
        }
        if (sum != factorial) throw new AssertionError("the sum is not n! for n = " + n);
        long two = ((power(2, n) - n - 1) % MOD + MOD) % MOD;
        long three = ((power(3, n) - (n + 1) * power(2, n) + n * (n + 1L) / 2) % MOD + MOD) % MOD;
        if (!got[0].equals("1") || !got[1].equals("" + two) || !got[2].equals("" + three)) {
            throw new AssertionError("wrong first numbers for n = " + n);
        }
        cases++;
    }

    public static void main(String[] args) throws Exception {
        refuse(() -> guard(0));
        refuse(() -> guard(5001));
        compare("3\n", "1 4 1");
        compare("4\n", "1 11 11 1");
        for (int n = 1; n <= 60; n++) {
            guard(n);
            if (skip(n)) continue;
            long[] found = new long[n + 1];
            if (n <= 7) place(new int[n], 0, found);
            StringBuilder want = new StringBuilder();
            for (int k = 1; k <= n; k++) {
                BigInteger x = exact(n, k);
                if (n <= 7 && x.longValue() != found[k]) throw new IllegalStateException("the reference is wrong");
                want.append(x.mod(BigInteger.valueOf(MOD))).append(' ');
            }
            compare(n + "\n", want.toString());
        }
        for (int n : new int[] {13, 100, 119, 120, 666, 999, 4999, 5000}) large(n);
        System.out.println("PASS " + cases + " cases");
    }
}
