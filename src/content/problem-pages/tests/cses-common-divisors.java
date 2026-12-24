import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Common Divisors page (run by `npm run problems:verify`).
 * Small cases are compared with the BigInteger gcd of every pair. Large cases are compared with
 * all divisors of all numbers, built from their prime factors. The primes below 10^6 have the answer 1.
 * Slow rung: the program that takes all pairs (method "allPairs") only gets arrays of up to 3,000 numbers.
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

    /** Compares token by token, so spaces and line ends do not matter. */
    static void compare(String input, String want) throws Exception {
        String[] got = run(input).trim().split("\\s+"), expected = want.trim().split("\\s+");
        if (got.length != expected.length) {
            throw new AssertionError("expected " + expected.length + " tokens, got " + got.length);
        }
        for (int i = 0; i < got.length; i++) {
            if (!got[i].equals(expected[i])) {
                throw new AssertionError("token " + (i + 1) + ": expected " + expected[i] + " but got " + got[i]
                        + (input.length() < 500 ? " for\n" + input : ""));
            }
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

    static final int MAX = 1_000_000;
    static int mostNumbers = 200_000;

    static int pairs(int[] x) {
        int best = 0;
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < i; j++) {
                best = Math.max(best, BigInteger.valueOf(x[i]).gcd(BigInteger.valueOf(x[j])).intValue());
            }
        }
        return best;
    }

    /** All divisors of all numbers from their prime factors; the largest one that turns up twice. */
    static int byFactors(int[] x) {
        int[] seen = new int[MAX + 1];
        int best = 1;
        for (int value : x) {
            int[] divisors = {1};
            int rest = value;
            for (int p = 2; rest > 1; p++) {
                if (p * p > rest) p = rest;
                int old = divisors.length, factor = 1;
                while (rest % p == 0) {
                    rest /= p;
                    factor *= p;
                    int size = divisors.length;
                    divisors = Arrays.copyOf(divisors, size + old);
                    for (int i = 0; i < old; i++) divisors[size + i] = divisors[i] * factor;
                }
            }
            for (int d : divisors) if (++seen[d] == 2) best = Math.max(best, d);
        }
        return best;
    }

    static void check(int[] x) throws Exception {
        if (x.length < 2 || x.length > 200_000) throw new IllegalStateException("bad size: " + x.length);
        StringBuilder in = new StringBuilder().append(x.length).append('\n');
        for (int v : x) {
            if (v < 1 || v > MAX) throw new IllegalStateException("bad value: " + v);
            in.append(v).append(' ');
        }
        if (x.length > mostNumbers) return;
        int want = byFactors(x);
        if (x.length <= 60 && want != pairs(x)) throw new IllegalStateException("the reference is wrong");
        compare(in.append('\n').toString(), "" + want);
    }

    static void expect(int want, int... x) throws Exception {
        if (pairs(x) != want) throw new IllegalStateException("bad expected value " + want);
        check(x);
    }

    public static void main(String[] args) throws Exception {
        if (has("allPairs")) mostNumbers = 3000;
        refuse(() -> check(new int[] {5}));
        refuse(() -> check(new int[] {5, 0}));
        refuse(() -> check(new int[] {5, MAX + 1}));

        // Examples, dry runs and edge cases of the page
        expect(7, 3, 14, 15, 7, 9);
        expect(6, 12, 18, 25, 30);
        expect(5, 4, 5, 5, 6);
        expect(1, 1, 1);
        expect(1, 1, 1_000_000);
        expect(1, 8, 9, 25);
        expect(1_000_000, 1_000_000, 1_000_000);
        expect(500_000, 1_000_000, 500_000);
        expect(8, 8, 16);
        expect(999_983, 999_983, 999_983, 1);
        expect(6, 36, 6);
        expect(12, 24, 36);

        // Random small arrays with few and with many common divisors
        Random random = new Random(1081);
        for (int round = 0; round < 60; round++) {
            int[] x = new int[2 + random.nextInt(40)];
            int most = new int[] {10, 100, 5000, MAX}[round % 4];
            for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(most);
            check(x);
        }
        int[] medium = new int[3000];
        for (int i = 0; i < medium.length; i++) medium[i] = 1 + random.nextInt(MAX);
        check(medium);
        // Largest inputs: random numbers, all equal, all different
        int[] x = new int[200_000], equal = new int[200_000];
        for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(MAX);
        Arrays.fill(equal, 720_720);
        check(x);
        check(equal);
        for (int i = 0; i < x.length; i++) x[i] = MAX - i;
        check(x);
        // Only primes and the number 1: the answer is 1, so no program can stop early
        boolean[] crossed = new boolean[MAX + 1];
        int size = 1;
        int[] primes = new int[80_000];
        primes[0] = 1;
        for (int p = 2; p <= MAX; p++) {
            if (crossed[p]) continue;
            primes[size++] = p;
            for (long j = (long) p * p; j <= MAX; j += p) crossed[(int) j] = true;
        }
        primes = Arrays.copyOf(primes, size);
        check(primes);
        primes[0] = primes[size - 1];
        check(primes);
        Set<Integer> seen = new HashSet<>();
        for (int p : primes) seen.add(p);
        if (seen.size() != 78_498) throw new IllegalStateException("expected 78498 primes");
        System.out.println("PASS " + cases + " cases");
    }
}
