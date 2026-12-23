import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Coding Company page (run by `npm run problems:verify`).
 * Up to 8 coders are compared with an enumeration of all divisions: every coder gets a team label. Larger
 * cases are compared with a count by first member: the team of the weakest open coder is chosen as a whole
 * (method "byTeams", up to 12 coders). For 100 coders the levels are only 0 and 100, so that the answers
 * follow from Bell numbers.
 * Slow rungs: placing coder by coder (method "place") only gets up to 9 coders, and the recursion without
 * memory (method "decide") up to 12. The recursion with memory (method "remember") runs everything,
 * but skips most of the repeated random cases, since it clears a large table for each input.
 */
class Tests {
    static final long MOD = 1_000_000_007L;
    static int cases = 0;
    static int most = 100;
    static boolean bigTable = false;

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
        return buf.toString("US-ASCII").trim();
    }

    /** Labels 0, 1, 2, ... in order of first appearance: each division once. */
    static long labels(int[] t, int x) {
        int n = t.length;
        int[] label = new int[n];
        long found = 0;
        while (true) {
            int teams = 0;
            boolean valid = true;
            for (int v : label) {
                if (v > teams) valid = false;
                if (v == teams) teams++;
            }
            if (valid) {
                int penalty = 0;
                for (int k = 0; k < teams; k++) {
                    int lo = 1000, hi = -1;
                    for (int i = 0; i < n; i++) {
                        if (label[i] == k) {
                            lo = Math.min(lo, t[i]);
                            hi = Math.max(hi, t[i]);
                        }
                    }
                    penalty += hi - lo;
                }
                if (penalty <= x) found++;
            }
            int i = n - 1;
            while (i >= 0 && label[i] == i) label[i--] = 0;
            if (i < 0) return found;
            label[i]++;
        }
    }

    /** exact[set][p]: divisions of the set with penalty p. The team of the lowest member is chosen as a whole. */
    static long byTeams(int[] t, int x) {
        int n = t.length, all = (1 << n) - 1;
        int cap = Math.min(x, 100 * (n / 2));
        long[][] exact = new long[1 << n][cap + 1];
        exact[0][0] = 1;
        for (int set = 1; set <= all; set++) {
            int first = set & -set, rest = set ^ first;
            for (int more = rest; ; more = (more - 1) & rest) {
                int team = more | first, lo = 1000, hi = -1;
                for (int i = 0; i < n; i++) {
                    if ((team >> i & 1) == 1) {
                        lo = Math.min(lo, t[i]);
                        hi = Math.max(hi, t[i]);
                    }
                }
                for (int p = hi - lo; p <= cap; p++) exact[set][p] += exact[set ^ team][p - (hi - lo)];
                if (more == 0) break;
            }
        }
        long total = 0;
        for (long w : exact[all]) total += w;
        return total % MOD;
    }

    static String text(int x, int[] t) {
        StringBuilder sb = new StringBuilder().append(t.length).append(' ').append(x).append('\n');
        for (int v : t) sb.append(v).append(' ');
        return sb.append('\n').toString();
    }

    static void guard(int x, int[] t) {
        if (t.length < 1 || t.length > 100 || x < 0 || x > 5000) throw new IllegalStateException("bad size or x");
        for (int v : t) if (v < 0 || v > 100) throw new IllegalStateException("bad skill level " + v);
    }

    static void expect(long want, int x, int... t) throws Exception {
        guard(x, t);
        if (t.length <= 8 && labels(t, x) != want) throw new IllegalStateException("bad expected value: " + text(x, t));
        if (t.length > most) return;
        String got = run(text(x, t));
        if (!got.equals("" + want)) throw new AssertionError(text(x, t) + "expected " + want + " but got " + got);
        cases++;
    }

    static void check(int x, int... t) throws Exception {
        guard(x, t);
        expect(byTeams(t, x), x, t);
    }

    static void refuse(int x, int... t) throws Exception {
        try {
            check(x, t);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + text(x, t));
    }

    static int[] same(int n, int v) {
        int[] t = new int[n];
        Arrays.fill(t, v);
        return t;
    }

    /** The number of divisions of n people, by the triangle of Bell numbers. */
    static long bell(int n) {
        long[] row = {1};
        for (int i = 1; i < n; i++) {
            long[] next = new long[i + 1];
            next[0] = row[i - 1];
            for (int j = 1; j <= i; j++) next[j] = (next[j - 1] + row[j - 1]) % MOD;
            row = next;
        }
        return row[row.length - 1];
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("place")) most = 9;
            if (m.getName().equals("decide")) most = 12;
            if (m.getName().equals("remember")) bigTable = true;
        }
        refuse(0);
        refuse(-1, 1, 2);
        refuse(5001, 1, 2);
        refuse(3, 1, 101);
        refuse(3, -1, 100);
        refuse(3, new int[101]);

        // Examples, dry runs, edge cases
        expect(3, 2, 2, 5, 3);
        expect(5, 3, 2, 5, 3);
        expect(2, 1, 2, 5, 3);
        expect(1, 0, 2, 5, 3);
        expect(5, 2, 4, 4, 4);
        expect(5, 1, 5, 5, 5);
        expect(1, 0, 7);
        expect(1, 5000, 0);
        expect(1, 99, 0, 100);
        expect(2, 100, 0, 100);
        expect(2, 100, 100, 0);
        expect(2, 0, 3, 3);
        check(4, 1, 2, 4, 7);
        check(5000, 1, 2, 4, 7);
        // Everybody together, or all divisions allowed
        for (int n = 1; n <= 12; n++) {
            expect(bell(n), 0, same(n, 50));
            expect(bell(n), 5000, same(n, 100));
        }
        expect(bell(100), 0, same(100, 0));
        int[] halves = new int[100];
        for (int i = 50; i < 100; i++) halves[i] = 100;
        expect(bell(100), 5000, halves);                    // the largest possible penalty is 50 * 100
        expect((bell(100) + MOD - factorial(50)) % MOD, 4999, halves);
        expect(bell(50) * bell(50) % MOD, 99, halves);      // no mixed team at all

        Random random = new Random(1665);
        for (int r = 0; r < (bigTable ? 60 : 400); r++) {
            int n = 1 + random.nextInt(8), top = r % 3 == 0 ? 4 : r % 3 == 1 ? 15 : 100;
            check(random.nextInt(n * top / 2 + 2), random.ints(n, 0, top + 1).toArray());
        }
        for (int r = 0; r < 4; r++) {
            int n = 9 + r;
            check(20 + random.nextInt(100), random.ints(n, 0, 60).toArray());
        }
        System.out.println("PASS " + cases + " cases");
    }

    static long factorial(int n) {
        long f = 1;
        for (int i = 2; i <= n; i++) f = f * i % MOD;
        return f;
    }
}
