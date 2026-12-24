import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Tests for every "public class Main" on the Monotone Subsequences page (run by `npm run problems:verify`).
 * Many permutations are right, so the test computes the longest monotone subsequence of the output itself.
 * Whether an answer exists is checked by a separate search over all permutations for n up to 7, and by n <= k * k above.
 * Slow rungs, found by the name of a method: "tryOrders" gets n up to 7 (and 8 where the search ends early),
 * "place" gets n up to 12 and large n only where k is large.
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

    static int longest(int[] p) {
        int n = p.length, best = 0;
        for (int sign = -1; sign <= 1; sign += 2) {
            int[] len = new int[n];
            for (int i = 0; i < n; i++) {
                len[i] = 1;
                for (int j = 0; j < i; j++) if (sign * p[j] < sign * p[i]) len[i] = Math.max(len[i], len[j] + 1);
                best = Math.max(best, len[i]);
            }
        }
        return best;
    }

    /** exists[k] = some permutation of 1 to n has the longest monotone length k. */
    static void all(int[] p, int i, boolean[] exists) {
        if (i == p.length) {
            exists[longest(p)] = true;
            return;
        }
        for (int j = i; j < p.length; j++) {
            int x = p[i];
            p[i] = p[j];
            p[j] = x;
            all(p, i + 1, exists);
            p[j] = p[i];
            p[i] = x;
        }
    }

    static boolean possible(int n, int k) {
        return n <= k * k;
    }

    static void check(int[]... queries) throws Exception {
        if (queries.length < 1 || queries.length > 1000) throw new IllegalStateException("bad t");
        StringBuilder in = new StringBuilder().append(queries.length).append('\n');
        for (int[] q : queries) {
            if (q[1] < 1 || q[1] > q[0] || q[0] > 100) throw new IllegalStateException("bad n or k");
            in.append(q[0]).append(' ').append(q[1]).append('\n');
        }
        String[] lines = run(in.toString()).split("\n");
        if (lines.length != queries.length) throw new AssertionError("wrong number of lines");
        for (int i = 0; i < lines.length; i++) {
            int n = queries[i][0], k = queries[i][1];
            String name = n + " " + k + ": ";
            if (lines[i].trim().equals("IMPOSSIBLE")) {
                if (possible(n, k)) throw new AssertionError(name + "an answer exists");
                continue;
            }
            if (!possible(n, k)) throw new AssertionError(name + "no answer exists");
            String[] parts = lines[i].trim().split(" +");
            if (parts.length != n) throw new AssertionError(name + parts.length + " numbers");
            int[] p = new int[n];
            boolean[] seen = new boolean[n + 1];
            for (int j = 0; j < n; j++) {
                p[j] = Integer.parseInt(parts[j]);
                if (p[j] < 1 || p[j] > n || seen[p[j]]) throw new AssertionError(name + "no permutation");
                seen[p[j]] = true;
            }
            if (longest(p) != k) throw new AssertionError(name + "the longest has " + longest(p));
        }
        cases += queries.length;
    }

    public static void main(String[] args) throws Exception {
        boolean orders = has("tryOrders"), labels = has("place");
        mustReject(() -> check(new int[] {5, 6}));
        mustReject(() -> check(new int[] {101, 50}));
        mustReject(() -> check(new int[] {5, 0}));

        for (int n = 1; n <= 7; n++) {                      // the rule n <= k * k, compared with all permutations
            int[] p = new int[n];
            for (int i = 0; i < n; i++) p[i] = i + 1;
            boolean[] exists = new boolean[n + 1];
            all(p, 0, exists);
            for (int k = 1; k <= n; k++) if (exists[k] != possible(n, k)) throw new AssertionError("rule " + n + " " + k);
        }

        check(new int[] {5, 3}, new int[] {5, 2}, new int[] {7, 7});    // the official example
        check(new int[] {4, 2});
        check(new int[] {1, 1});
        check(new int[] {2, 1});
        List<int[]> small = new ArrayList<>();
        for (int n = 1; n <= 7; n++) for (int k = 1; k <= n; k++) small.add(new int[] {n, k});
        check(small.toArray(new int[0][]));
        check(new int[] {8, 3}, new int[] {8, 8});
        if (orders) {
            System.out.println("PASS " + cases + " cases");
            return;
        }
        check(new int[] {9, 3}, new int[] {10, 3}, new int[] {12, 5}, new int[] {100, 9}, new int[] {100, 100});
        if (!labels) {
            List<int[]> every = new ArrayList<>();
            for (int n = 1; n <= 100; n++) {
                for (int k = 1; k <= n; k++) {
                    every.add(new int[] {n, k});
                    if (every.size() == 1000 || n == 100 && k == 100) {
                        check(every.toArray(new int[0][]));
                        every.clear();
                    }
                }
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
