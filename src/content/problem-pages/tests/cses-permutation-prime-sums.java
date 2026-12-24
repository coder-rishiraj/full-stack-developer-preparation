import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Permutation Prime Sums page (run by `npm run problems:verify`).
 * Many answers are right, so the test checks that both rows are permutations and that every sum is prime (trial division).
 * There is always an answer. So the test never accepts IMPOSSIBLE.
 * Slow rungs, found by the name of a method: "choose" gets n up to 15, "findPartner" n up to 300 and 1000,
 * "largestFree" n up to 20,000.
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

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    static boolean prime(int x) {
        if (x < 2) return false;
        for (int d = 2; d * d <= x; d++) if (x % d == 0) return false;
        return true;
    }

    static int[] permutation(String line, int n) {
        StringTokenizer st = new StringTokenizer(line);
        if (st.countTokens() != n) throw new AssertionError(n + ": wrong number of values");
        boolean[] seen = new boolean[n + 1];
        int[] p = new int[n];
        for (int i = 0; i < n; i++) {
            p[i] = Integer.parseInt(st.nextToken());
            if (p[i] < 1 || p[i] > n || seen[p[i]]) throw new AssertionError(n + ": no permutation");
            seen[p[i]] = true;
        }
        return p;
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > 100000) throw new IllegalStateException("bad n");
        String[] lines = run(n + "\n").split("\n");
        if (lines.length != 2) throw new AssertionError(n + ": expected two lines");
        int[] a = permutation(lines[0], n), b = permutation(lines[1], n);
        for (int i = 0; i < n; i++) if (!prime(a[i] + b[i])) throw new AssertionError(n + ": " + a[i] + " + " + b[i]);
        cases++;
    }

    public static void main(String[] args) throws Exception {
        boolean search = has("choose"), matching = has("findPartner"), greedy = has("largestFree");
        mustReject(() -> check(0));
        mustReject(() -> check(100001));
        for (int n = 1; n <= 15; n++) check(n);             // with the official example 5 and the dry run 7
        if (!search) {
            for (int n = 16; n <= 300; n++) check(n);
            check(1000);
            if (!matching) {
                for (int n = 301; n <= 2000; n++) check(n);
                check(20000);
                if (!greedy) {
                    for (int n = 2001; n < 100000; n += 997) check(n);
                    check(31397);                           // the next prime is 72 away
                    check(99999);
                    check(100000);
                }
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
