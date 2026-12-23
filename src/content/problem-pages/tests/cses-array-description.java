import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Array Description page (run by `npm run problems:verify`).
 * Expected answers: all m^n arrays for small n and m, and for all sizes a table that is filled from the last
 * place to the first (the page fills it from the first to the last).
 * Slow rungs: the plain recursion (method "fill") gets at most 10 places. The recursion with memory (method
 * "remember") calls itself once per place and gets at most 2,000 places.
 */
class Tests {
    static final int MOD = 1_000_000_007;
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
        return String.join(" ", buf.toString("US-ASCII").trim().split("\\s+"));
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static String cut(String s) {
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    static String text(String first, int[] x) {
        StringBuilder sb = new StringBuilder(first).append('\n');
        for (int v : x) sb.append(v).append(' ');
        return sb.append('\n').toString();
    }

    static void compare(String input, long want) throws Exception {
        String got = run(input);
        if (!got.equals(Long.toString(want))) {
            throw new AssertionError(cut(input) + "got " + cut(got) + ", expected " + want);
        }
        cases++;
    }

    interface ThrowingCheck {
        void run() throws Exception;
    }

    static void refuse(ThrowingCheck c) throws Exception {
        try {
            c.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void validate(int m, int... x) {
        if (x.length < 1 || x.length > 100_000) throw new IllegalStateException("bad n: " + x.length);
        if (m < 1 || m > 100) throw new IllegalStateException("bad m: " + m);
        for (int v : x) if (v < 0 || v > m) throw new IllegalStateException("bad value: " + v);
    }

    /** Builds every array with values 1..m and compares it with the description. */
    static long brute(int m, int[] x) {
        int[] a = new int[x.length];
        Arrays.fill(a, 1);
        long count = 0;
        while (true) {
            boolean fits = true;
            for (int i = 0; i < a.length; i++) {
                if (x[i] != 0 && x[i] != a[i]) fits = false;
                if (i > 0 && Math.abs(a[i] - a[i - 1]) > 1) fits = false;
            }
            if (fits) count++;
            int i = 0;
            while (i < a.length && a[i] == m) a[i++] = 1;
            if (i == a.length) return count;
            a[i]++;
        }
    }

    static long fromTheBack(int m, int[] x) {
        long[] after = new long[m];
        for (int i = x.length - 1; i >= 0; i--) {
            long[] here = new long[m];
            for (int v = 0; v < m; v++) {
                if (x[i] != 0 && x[i] != v + 1) continue;
                if (i == x.length - 1) here[v] = 1;
                else for (int w = Math.max(0, v - 1); w <= Math.min(m - 1, v + 1); w++) here[v] += after[w];
                here[v] %= MOD;
            }
            after = here;
        }
        return Arrays.stream(after).sum() % MOD;
    }

    static void check(long want, int m, int... x) throws Exception {
        validate(m, x);
        if (fromTheBack(m, x) != want) throw new IllegalStateException("bad expected value " + want);
        if (Math.pow(m, x.length) <= 5000 && brute(m, x) != want) throw new IllegalStateException("the references differ");
        if (has("fill") && x.length > 10) return;
        if (has("remember") && x.length > 2_000) return;
        compare(text(x.length + " " + m, x), want);
    }

    public static void main(String[] args) throws Exception {
        refuse(() -> check(1, 5));
        refuse(() -> check(1, 0, 0));
        refuse(() -> check(1, 101, 1));
        refuse(() -> check(1, 5, 6));
        refuse(() -> check(1, 5, -1));
        refuse(() -> check(1, 5, new int[100_001]));
        refuse(() -> check(4, 5, 0));

        // Examples, dry runs, edge cases and traces on the page
        check(3, 5, 2, 0, 2);
        check(6, 3, 0, 2, 0, 3);
        check(41, 3, 0, 0, 0, 0);
        check(1, 5, 3);
        check(5, 5, 0);
        check(1, 1, 0, 0, 0);
        check(0, 3, 1, 3);
        check(0, 5, 2, 0, 5);
        check(1, 5, 2, 0, 4);
        check(2, 5, 2, 0, 3);
        check(0, 4, 0, 1, 0, 4);
        check(1, 1, 1);
        check(100, 100, 0);
        check(1_908_416, 100, new int[10]);
        for (int n : new int[] {15, 16, 20, 21, 2000}) check(fromTheBack(100, new int[n]), 100, new int[n]);

        Random random = new Random(1746);
        for (int t = 0; t < 2500; t++) {
            int n = 1 + random.nextInt(7), m = 1 + random.nextInt(t % 2 == 0 ? 4 : 9);
            int[] x = new int[n];
            // mostly a possible array with some places hidden, sometimes a wild one
            int v = 1 + random.nextInt(m);
            for (int i = 0; i < n; i++) {
                v = Math.max(1, Math.min(m, v + random.nextInt(3) - 1));
                x[i] = random.nextInt(3) > 0 ? 0 : t % 5 == 0 ? 1 + random.nextInt(m) : v;
            }
            check(fromTheBack(m, x), m, x);
        }
        for (int n : new int[] {1000, 100_000}) {
            int[] hidden = new int[n], full = new int[n], half = new int[n];
            for (int i = 0; i < n; i++) {
                full[i] = 50 + i % 2;
                half[i] = i % 50 == 0 ? 100 : 0;
            }
            check(1, 1, hidden);
            check(1, 100, full);
            check(fromTheBack(2, hidden), 2, hidden);
            check(fromTheBack(100, hidden), 100, hidden);
            check(fromTheBack(100, half), 100, half);
            full[n - 1] = 1;
            check(0, 100, full);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
