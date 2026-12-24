import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Inverse Inversions page (run by `npm run problems:verify`).
 * Many permutations are right, so the test checks that each number comes once and counts the inversions, with two
 * loops for small n and with a Fenwick tree for large n. All pairs n, k are tested for n up to 7.
 * Slow rungs, found by the name of a method: "place" tries all orders and stops there. "swap" swaps neighbours and
 * gets n up to 3,000, and 20,000 with a small k. "take" removes from a list and gets n up to 30,000.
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

    static long inversions(int[] p) {
        int n = p.length;
        long count = 0;
        if (n <= 300) {
            for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++) if (p[i] > p[j]) count++;
            return count;
        }
        int[] tree = new int[n + 1];
        for (int i = 0; i < n; i++) {
            int smaller = 0;
            for (int j = p[i]; j > 0; j -= j & -j) smaller += tree[j];
            count += i - smaller;
            for (int j = p[i]; j <= n; j += j & -j) tree[j]++;
        }
        return count;
    }

    static void check(int n, long k) throws Exception {
        if (n < 1 || n > 1000000 || k < 0 || k > (long) n * (n - 1) / 2) throw new IllegalStateException("bad n or k");
        String[] parts = run(n + " " + k + "\n").trim().split("\\s+");
        if (parts.length != n) throw new AssertionError(n + " " + k + ": " + parts.length + " numbers");
        int[] p = new int[n];
        boolean[] seen = new boolean[n + 1];
        for (int i = 0; i < n; i++) {
            p[i] = Integer.parseInt(parts[i]);
            if (p[i] < 1 || p[i] > n || seen[p[i]]) throw new AssertionError(n + " " + k + ": no permutation");
            seen[p[i]] = true;
        }
        long got = inversions(p);
        if (got != k) throw new AssertionError(n + " " + k + ": " + got + " inversions");
        cases++;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    public static void main(String[] args) throws Exception {
        boolean orders = has("place"), swaps = has("swap"), list = has("take");
        mustReject(() -> check(0, 0));
        mustReject(() -> check(3, 4));
        mustReject(() -> check(3, -1));
        mustReject(() -> check(1000001, 0));

        check(5, 4);                                        // the official example
        check(5, 6);                                        // the dry run
        for (int n = 1; n <= 7; n++) for (int k = 0; k <= n * (n - 1) / 2; k++) check(n, k);
        if (!orders) {
            Random random = new Random(2214);
            for (int i = 0; i < 300; i++) {
                int n = 8 + random.nextInt(290);
                check(n, (long) (random.nextDouble() * (n * (n - 1) / 2 + 1)));
            }
            check(300, 0);
            check(300, 300 * 299 / 2);
            check(3000, 3000L * 2999 / 2);
            check(20000, 0);
            check(20000, 100);
            if (!swaps) {
                check(20000, 20000L * 19999 / 2);
                check(30000, 123456789);
            }
            if (!swaps && !list) {
                long max = 1000000L * 999999 / 2;
                check(1000000, 0);
                check(1000000, max);
                check(1000000, max / 2);
                check(1000000, max - 1);
                check(1000000, 1L << 31);
                check(1000000, (long) (random.nextDouble() * max));
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
