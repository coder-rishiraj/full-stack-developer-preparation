import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

/**
 * Tests for every "public class Main" on the Counting Permutations page (run by `npm run problems:verify`).
 * The reference cuts 1..n into pieces of glued numbers with a table (one table answers every n up to 1000). For n <= 8
 * it is checked against a list of all permutations. Slow rungs: the program that builds every row (method "place") only
 * gets n <= 10, the one with a table over sets (method "countBySets") only gets n <= 14. The others get every n.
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

    /** The program must print exactly one number, spaces and line ends do not matter. */
    static void compare(String input, long want) throws Exception {
        String got = run(input).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("expected " + want + " but got " + got + (input.length() < 500 ? " for\n" + input : ""));
        }
        cases++;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    interface Case {
        void run() throws Exception;
    }

    /** The guard must refuse this case. */
    static void refuse(Case invalid) throws Exception {
        try {
            invalid.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static final long MOD = 1_000_000_007;

    static final int MOST = 1000;
    static long[] answer;
    static boolean lists, sets;

    /** pieces[p][n] = ways to cut 1..n into p pieces, where a piece of two or more numbers counts twice. */
    static long[] byPieces() {
        long[][] pieces = new long[MOST + 1][MOST + 1];
        pieces[0][0] = 1;
        for (int p = 1; p <= MOST; p++) {
            long longer = 0;                                    // sum of pieces[p - 1][0..n - 2]
            for (int n = 1; n <= MOST; n++) {
                if (n >= 2) longer = (longer + pieces[p - 1][n - 2]) % MOD;
                pieces[p][n] = (pieces[p - 1][n - 1] + 2 * longer) % MOD;
            }
        }
        long[] result = new long[MOST + 1];
        for (int n = 1; n <= MOST; n++) {
            long orders = 1;
            for (int p = 1; p <= n; p++) {
                orders = orders * p % MOD;
                long term = pieces[p][n] * orders % MOD;
                result[n] = (result[n] + ((n - p) % 2 == 0 ? term : MOD - term)) % MOD;
            }
        }
        return result;
    }

    /** Swaps through all permutations and looks at each finished one. */
    static long byList(int[] row, int from) {
        if (from == row.length) {
            for (int i = 1; i < row.length; i++) if (Math.abs(row[i] - row[i - 1]) == 1) return 0;
            return 1;
        }
        long total = 0;
        for (int i = from; i < row.length; i++) {
            int x = row[i];
            row[i] = row[from];
            row[from] = x;
            total += byList(row, from + 1);
            row[from] = row[i];
            row[i] = x;
        }
        return total;
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > MOST) throw new IllegalStateException("bad n");
        if (lists && n > 10 || sets && n > 14) return;
        compare(n + "\n", answer[n]);
    }

    static void expect(int n, long want) throws Exception {
        if (answer[n] != want) throw new IllegalStateException("bad expected value " + want);
        check(n);
    }

    public static void main(String[] args) throws Exception {
        lists = has("place");
        sets = has("countBySets");
        answer = byPieces();
        for (int n = 1; n <= 8; n++) {
            int[] row = new int[n];
            for (int i = 0; i < n; i++) row[i] = i + 1;
            if (byList(row, 0) != answer[n]) throw new IllegalStateException("the reference is wrong for " + n);
        }
        refuse(() -> check(0));
        refuse(() -> check(1001));

        // Examples, dry runs and edge cases of the page
        expect(1, 1);
        expect(2, 0);
        expect(3, 0);
        expect(4, 2);
        expect(5, 14);
        expect(6, 90);
        expect(10, 479306);
        expect(14, 661506141);
        expect(34, 763134799);
        expect(1000, 711794305);
        for (int n = 1; n <= 250; n++) check(n);
        for (int n = 251; n <= MOST; n += 13) check(n);
        check(999);
        check(1000);
        System.out.println("PASS " + cases + " cases");
    }
}
