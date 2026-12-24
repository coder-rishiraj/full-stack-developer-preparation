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
 * Tests for every "public class Main" on the Permutation Rounds page (run by `npm run problems:verify`).
 * Small permutations are compared with a simulation of single elements, that is, without cycles. Large ones are
 * built from chosen cycle lengths; the expected answer is the exact least common multiple of these lengths.
 * Slow rung: the simulation of the whole array (method "move") needs n steps per round. It only gets inputs with
 * at most 20 million steps in total. All others run with n = 200,000.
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

    static void guard(int[] p) {
        int n = p.length;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad n");
        boolean[] seen = new boolean[n + 1];
        for (int x : p) {
            if (x < 1 || x > n || seen[x]) throw new IllegalStateException("not a permutation");
            seen[x] = true;
        }
    }

    static void check(int[] p, BigInteger rounds) throws Exception {
        guard(p);
        BigInteger steps = rounds.multiply(BigInteger.valueOf(p.length));
        if (has("move") && steps.compareTo(BigInteger.valueOf(20_000_000)) > 0) return;
        StringBuilder in = new StringBuilder().append(p.length).append('\n');
        for (int x : p) in.append(x).append(' ');
        compare(in.append('\n').toString(), rounds.mod(BigInteger.valueOf(MOD)).toString());
    }

    /** The first round r in which every single element is back at its place. */
    static long simulate(int[] p) {
        int[] at = new int[p.length];
        for (int i = 0; i < at.length; i++) at[i] = i;
        for (long r = 1;; r++) {
            boolean home = true;
            for (int i = 0; i < at.length; i++) {
                at[i] = p[at[i]] - 1;
                home &= at[i] == i;
            }
            if (home) return r;
        }
    }

    static void small(int... p) throws Exception {
        guard(p);
        check(p, BigInteger.valueOf(simulate(p)));
    }

    /** A permutation with these cycle lengths; the rest are fixed places. */
    static void cycles(int n, boolean shuffle, Random random, int... lengths) throws Exception {
        List<Integer> places = new ArrayList<>();
        for (int i = 1; i <= n; i++) places.add(i);
        if (shuffle) Collections.shuffle(places, random);
        int[] p = new int[n];
        for (int i = 1; i <= n; i++) p[i - 1] = i;
        BigInteger rounds = BigInteger.ONE;
        int at = 0;
        for (int length : lengths) {
            for (int i = 0; i < length; i++) p[places.get(at + i) - 1] = places.get(at + (i + 1) % length);
            at += length;
            BigInteger l = BigInteger.valueOf(length);
            rounds = rounds.divide(rounds.gcd(l)).multiply(l);
        }
        check(p, rounds);
    }

    static void all(int[] p, int i) throws Exception {
        if (i == p.length) {
            small(p);
            return;
        }
        for (int j = i; j < p.length; j++) {
            int[] q = p.clone();
            q[i] = p[j];
            q[j] = p[i];
            all(q, i + 1);
        }
    }

    public static void main(String[] args) throws Exception {
        refuse(() -> small());
        refuse(() -> small(1, 1));
        refuse(() -> small(0, 1));
        refuse(() -> small(1, 3));

        compare("8\n5 3 2 6 4 1 8 7\n", "4");
        compare("10\n4 7 1 9 10 2 5 6 3 8\n", "12");
        small(5, 3, 2, 6, 4, 1, 8, 7);
        small(4, 7, 1, 9, 10, 2, 5, 6, 3, 8);
        small(1);
        small(1, 2, 3, 4, 5);
        small(2, 1);
        small(2, 3, 4, 5, 1);
        small(14, 8, 1, 13, 2, 9, 4, 5, 11, 7, 6, 3, 16, 15, 10, 12);
        Random random = new Random(3398);
        cycles(100, false, random, 2, 3, 5, 7, 11, 13, 17, 19, 23);     // 223092870
        cycles(129, false, random, 2, 3, 5, 7, 11, 13, 17, 19, 23, 29); // 6469693230, above the modulus
        for (int n = 1; n <= 6; n++) {
            int[] p = new int[n];
            for (int i = 0; i < n; i++) p[i] = i + 1;
            all(p, 0);
        }
        for (int round = 0; round < 200; round++) {
            List<Integer> p = new ArrayList<>();
            int n = 7 + random.nextInt(30);
            for (int i = 1; i <= n; i++) p.add(i);
            Collections.shuffle(p, random);
            small(p.stream().mapToInt(x -> x).toArray());
        }

        int max = 200_000;
        cycles(max, false, random);                         // sorted
        cycles(max, false, random, max);                    // one cycle, neighbours
        cycles(max, true, random, max);                     // one cycle, mixed
        cycles(max, true, random, 199_999);                 // a prime
        cycles(max, true, random, 131_072, 59_049, 8192);
        int[] twos = new int[max / 2];
        java.util.Arrays.fill(twos, 2);
        cycles(max, true, random, twos);
        int[] different = new int[631];                     // 1 + 2 + ... + 631 = 199,396
        for (int i = 0; i < 631; i++) different[i] = i + 1;
        cycles(max, true, random, different);
        List<Integer> primes = new ArrayList<>();
        int sum = 0;
        for (int q = 2; sum + q <= max; q++) {
            if (BigInteger.valueOf(q).isProbablePrime(30)) {
                primes.add(q);
                sum += q;
            }
        }
        cycles(max, true, random, primes.stream().mapToInt(x -> x).toArray());
        for (int round = 0; round < 3; round++) {
            List<Integer> p = new ArrayList<>();
            int left = max;
            while (left > 0) {
                int length = 1 + random.nextInt(Math.min(left, round == 0 ? 100 : round == 1 ? 2000 : left));
                p.add(length);
                left -= length;
            }
            cycles(max, true, random, p.stream().mapToInt(x -> x).toArray());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
