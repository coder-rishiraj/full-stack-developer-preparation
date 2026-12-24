import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Permutation Order page (run by `npm run problems:verify`).
 * For n up to 6, all permutations are listed in lexicographical order by a recursion, and every one is asked in both
 * directions. For larger n the number of a permutation is computed with BigInteger from the definition: for each
 * place, count the permutations that agree before it and have a smaller number there.
 * Slow rung: the program that steps from permutation to permutation (method "step") only gets inputs with at most
 * 5 million steps in total. All others get n = 20 and k up to 20!.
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

    static final BigInteger[] fact = new BigInteger[21];

    /** Collects tests; each one is asked in both directions. */
    static class Batch {
        final StringBuilder in = new StringBuilder(), out = new StringBuilder();
        long steps = 0;
        int tests = 0;

        void add(int[] p, long k) {
            guard(p, k);
            if (has("step") && steps + 2 * k > 5_000_000) return;
            StringBuilder text = new StringBuilder();
            for (int x : p) text.append(' ').append(x);
            in.append("1 ").append(p.length).append(' ').append(k).append('\n');
            in.append("2 ").append(p.length).append(text).append('\n');
            out.append(text).append('\n').append(k).append('\n');
            steps += 2 * k;
            tests += 2;
            if (tests > 1000) throw new IllegalStateException("too many tests");
        }

        void check() throws Exception {
            if (tests > 0) compare(tests + "\n" + in, out.toString());
        }
    }

    static void guard(int[] p, long k) {
        int n = p.length;
        if (n < 1 || n > 20) throw new IllegalStateException("bad n");
        boolean[] seen = new boolean[n + 1];
        for (int x : p) {
            if (x < 1 || x > n || seen[x]) throw new IllegalStateException("not a permutation");
            seen[x] = true;
        }
        if (!number(p).equals(BigInteger.valueOf(k))) throw new IllegalStateException("wrong number");
    }

    static BigInteger number(int[] p) {
        BigInteger k = BigInteger.ONE;
        for (int i = 0; i < p.length; i++) {
            for (int x = 1; x < p[i]; x++) {
                boolean before = false;
                for (int j = 0; j < i; j++) before |= p[j] == x;
                if (!before) k = k.add(fact[p.length - i - 1]);
            }
        }
        return k;
    }

    static void list(int[] p, int i, List<int[]> all) {
        if (i == p.length) {
            all.add(p.clone());
            return;
        }
        for (int x = 1; x <= p.length; x++) {
            boolean before = false;
            for (int j = 0; j < i; j++) before |= p[j] == x;
            if (before) continue;
            p[i] = x;
            list(p, i + 1, all);
        }
    }

    public static void main(String[] args) throws Exception {
        fact[0] = BigInteger.ONE;
        for (int i = 1; i <= 20; i++) fact[i] = fact[i - 1].multiply(BigInteger.valueOf(i));
        refuse(() -> guard(new int[] {1, 1}, 1));
        refuse(() -> guard(new int[] {2, 1}, 1));
        refuse(() -> guard(new int[] {1, 2}, 0));
        refuse(() -> guard(new int[21], 1));

        compare("6\n1 4 1\n1 4 2\n2 4 1 2 3 4\n2 4 1 2 4 3\n1 5 42\n2 5 2 4 5 3 1\n",
                "1 2 3 4\n1 2 4 3\n1\n2\n2 4 5 3 1\n42\n");
        compare("4\n1 4 15\n2 4 3 2 1 4\n1 3 6\n2 1 1\n", "3 2 1 4\n15\n3 2 1\n1\n");
        compare("1\n1 1 1\n", "1");
        for (int n = 1; n <= 6; n++) {
            List<int[]> all = new ArrayList<>();
            list(new int[n], 0, all);
            for (int from = 0; from < all.size(); from += 240) {
                Batch batch = new Batch();
                for (int i = from; i < Math.min(all.size(), from + 240); i++) batch.add(all.get(i), i + 1);
                batch.check();
            }
        }
        Random random = new Random(3397);
        for (int n = 7; n <= 20; n++) {                     // first, second, and the last two
            List<Integer> up = new ArrayList<>();
            for (int i = 1; i <= n; i++) up.add(i);
            int[] p = up.stream().mapToInt(x -> x).toArray();
            Batch batch = new Batch();
            batch.add(p.clone(), 1);
            p[n - 2] = n;
            p[n - 1] = n - 1;
            batch.add(p.clone(), 2);
            for (int i = 0; i < n; i++) p[i] = n - i;
            long last = fact[n].longValueExact();
            batch.add(p.clone(), last);
            p[n - 2] = 1;
            p[n - 1] = 2;
            batch.add(p.clone(), last - 1);
            batch.check();

            Batch mixed = new Batch();
            for (int round = 0; round < 480; round++) {
                Collections.shuffle(up, random);
                int[] q = up.stream().mapToInt(x -> x).toArray();
                mixed.add(q, number(q).longValueExact());
            }
            mixed.check();
        }
        if (!has("step")) {
            compare("2\n1 20 2432902008176640000\n1 20 2432902008176639999\n",
                    "20 19 18 17 16 15 14 13 12 11 10 9 8 7 6 5 4 3 2 1 20 19 18 17 16 15 14 13 12 11 10 9 8 7 6 5 4 3 1 2");
        }
        System.out.println("PASS " + cases + " cases");
    }
}
