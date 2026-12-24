import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Third Permutation page (run by `npm run problems:verify`).
 * Many answers are right, so the test checks that c is a permutation and differs from a and b at every place.
 * IMPOSSIBLE is accepted only for n = 2; a separate search confirms this for all b with a = 1..n, n up to 6.
 * Slow rung, found by the name of a method: "fill" recurses n deep and gets n up to 2000.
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

    static boolean exists(int[] a, int[] b, int i, int used) {
        if (i == a.length) return true;
        for (int v = 1; v <= a.length; v++) {
            if ((used >> v & 1) == 0 && v != a[i] && v != b[i] && exists(a, b, i + 1, used | 1 << v)) return true;
        }
        return false;
    }

    static void requirePermutation(int[] p) {
        boolean[] seen = new boolean[p.length + 1];
        for (int v : p) {
            if (v < 1 || v > p.length || seen[v]) throw new IllegalStateException("no permutation");
            seen[v] = true;
        }
    }

    static void check(int[] a, int[] b) throws Exception {
        int n = a.length;
        if (n < 2 || n > 100000 || b.length != n) throw new IllegalStateException("bad n");
        requirePermutation(a);
        requirePermutation(b);
        for (int i = 0; i < n; i++) if (a[i] == b[i]) throw new IllegalStateException("a and b are equal at a place");
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int v : a) in.append(v).append(' ');
        in.append('\n');
        for (int v : b) in.append(v).append(' ');
        String out = run(in.append('\n').toString()).trim();
        if (n <= 6 && exists(a, b, 0, 0) == (n == 2)) throw new AssertionError("the rule about n = 2 is wrong");
        if (out.equals("IMPOSSIBLE") != (n == 2)) throw new AssertionError(n + ": IMPOSSIBLE is wrong or missing");
        if (n > 2) {
            StringTokenizer st = new StringTokenizer(out);
            if (st.countTokens() != n) throw new AssertionError(n + ": wrong number of values");
            boolean[] seen = new boolean[n + 1];
            for (int i = 0; i < n; i++) {
                int v = Integer.parseInt(st.nextToken());
                if (v < 1 || v > n || seen[v]) throw new AssertionError(n + ": no permutation");
                if (v == a[i] || v == b[i]) throw new AssertionError(n + ": conflict at place " + i);
                seen[v] = true;
            }
        }
        cases++;
    }

    static int[] sorted(int n) {
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = i + 1;
        return p;
    }

    /** All b without a common place with a = 1..n. */
    static void all(int[] b, int i) throws Exception {
        if (i == b.length) {
            check(sorted(b.length), b);
            return;
        }
        for (int j = i; j < b.length; j++) {
            int x = b[i];
            b[i] = b[j];
            b[j] = x;
            if (b[i] != i + 1) all(b, i + 1);
            b[j] = b[i];
            b[i] = x;
        }
    }

    static int[] shuffled(int n, Random random) {
        int[] p = sorted(n);
        for (int i = n - 1; i > 0; i--) {
            int j = random.nextInt(i + 1), x = p[i];
            p[i] = p[j];
            p[j] = x;
        }
        return p;
    }

    /** b = a moved along cycles of the given length; the places are in random order. */
    static void cycles(int n, int length, Random random) throws Exception {
        int[] a = shuffled(n, random), b = new int[n], order = shuffled(n, random);
        int start = 0;
        while (start < n) {
            int end = Math.min(n, start + length);
            if (n - end == 1) end = n;
            for (int i = start; i < end; i++) b[order[i] - 1] = a[order[i + 1 < end ? i + 1 : start] - 1];
            start = end;
        }
        check(a, b);
    }

    public static void main(String[] args) throws Exception {
        boolean search = has("fill");
        mustReject(() -> check(new int[] {1, 2, 3}, new int[] {1, 3, 2}));
        mustReject(() -> check(new int[] {1, 2, 2}, new int[] {2, 3, 1}));
        mustReject(() -> check(new int[] {1}, new int[] {1}));

        check(new int[] {1, 3, 2, 5, 4}, new int[] {4, 1, 3, 2, 5});    // the official example
        check(new int[] {1, 2, 3, 4, 5}, new int[] {2, 1, 4, 5, 3});    // the dry run
        for (int n = 2; n <= 6; n++) all(sorted(n), 0);
        Random random = new Random(3422);
        for (int i = 0; i < 300; i++) {
            int n = 3 + random.nextInt(60);
            cycles(n, 2 + random.nextInt(n - 1), random);
        }
        cycles(2000, 2, random);
        cycles(2000, 2000, random);
        if (!search) {
            for (int length : new int[] {2, 3, 5, 99998, 100000}) cycles(100000, length, random);
            cycles(99999, 2, random);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
