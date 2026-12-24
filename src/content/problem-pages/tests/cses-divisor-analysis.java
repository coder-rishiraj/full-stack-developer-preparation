import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Divisor Analysis page (run by `npm run problems:verify`).
 * Small numbers are compared with a plain search for divisors, with BigInteger. All other cases are compared with
 * other formulas: the sum by doubling (no inverse), and the product as one power per prime with BigInteger exponents.
 * Slow rungs: the program with a list of divisors (method "extend") only gets numbers with at most 2,000,000
 * divisors; the one with a loop over the exponents (method "addRows") only gets exponents with a sum up to 10^7.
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

    static final BigInteger MOD = BigInteger.valueOf(1_000_000_007);
    static long mostDivisors = Long.MAX_VALUE, mostRows = Long.MAX_VALUE;
    static int[] primes;

    /** 1 + x + ... + x^(terms - 1), by cutting the terms into two equal halves. */
    static long series(long x, long terms) {
        long mod = MOD.longValue(), sum = 0, power = 1;         // for the leading binary digits of terms
        for (int bit = 62; bit >= 0; bit--) {
            sum = sum * (power + 1) % mod;
            power = power * power % mod;
            if ((terms >> bit & 1) == 1) {
                sum = (sum + power) % mod;
                power = power * x % mod;
            }
        }
        return sum;
    }

    static String formulas(int[][] f) {
        BigInteger minus = MOD.subtract(BigInteger.ONE), twice = minus.shiftLeft(1);
        int n = f.length;
        BigInteger[] before = new BigInteger[n + 1], after = new BigInteger[n + 1];
        before[0] = after[n] = BigInteger.ONE;                  // products of (k + 1), modulo 2 * (p - 1)
        for (int i = 0; i < n; i++) before[i + 1] = before[i].multiply(BigInteger.valueOf(f[i][1] + 1L)).mod(twice);
        for (int i = n - 1; i >= 0; i--) after[i] = after[i + 1].multiply(BigInteger.valueOf(f[i][1] + 1L)).mod(twice);
        BigInteger number = BigInteger.ONE, sum = BigInteger.ONE, product = BigInteger.ONE;
        for (int i = 0; i < n; i++) {
            long k = f[i][1];
            BigInteger others = before[i].multiply(after[i + 1]);
            BigInteger exponent = BigInteger.valueOf(k * (k + 1) / 2).multiply(others).mod(minus);
            number = number.multiply(BigInteger.valueOf(k + 1)).mod(MOD);
            sum = sum.multiply(BigInteger.valueOf(series(f[i][0], k + 1))).mod(MOD);
            product = product.multiply(BigInteger.valueOf(f[i][0]).modPow(exponent, MOD)).mod(MOD);
        }
        return number + " " + sum + " " + product;
    }

    static String plain(int value) {
        BigInteger product = BigInteger.ONE;
        long number = 0, sum = 0;
        for (int d = 1; d <= value; d++) {
            if (value % d != 0) continue;
            number++;
            sum += d;
            product = product.multiply(BigInteger.valueOf(d));
        }
        return number + " " + sum + " " + product.mod(MOD);
    }

    static void check(int[]... f) throws Exception {
        if (f.length < 1 || f.length > 100_000) throw new IllegalStateException("bad size: " + f.length);
        boolean[] used = new boolean[1_000_001];
        double divisors = 1, value = 1;
        long rows = 0;
        StringBuilder in = new StringBuilder().append(f.length).append('\n');
        for (int[] g : f) {
            if (g[0] < 2 || g[0] > 1_000_000 || Arrays.binarySearch(primes, g[0]) < 0) throw new IllegalStateException("not a prime: " + g[0]);
            if (used[g[0]]) throw new IllegalStateException("not distinct: " + g[0]);
            if (g[1] < 1 || g[1] > 1_000_000_000) throw new IllegalStateException("bad exponent: " + g[1]);
            used[g[0]] = true;
            divisors *= g[1] + 1.0;
            value *= Math.pow(g[0], g[1]);
            rows += g[1];
            in.append(g[0]).append(' ').append(g[1]).append('\n');
        }
        if (divisors > mostDivisors || rows > mostRows) return;
        String want = formulas(f);
        if (value <= 100_000 && !want.equals(plain((int) Math.round(value)))) throw new IllegalStateException("the reference is wrong");
        compare(in.toString(), want);
    }

    static void expect(String want, int[]... f) throws Exception {
        if (!formulas(f).equals(want)) throw new IllegalStateException("expected value is " + formulas(f));
        check(f);
    }

    static int[] part(int x, int k) {
        return new int[] {x, k};
    }

    public static void main(String[] args) throws Exception {
        if (has("extend")) mostDivisors = 2_000_000;
        if (has("addRows")) mostRows = 10_000_000;
        boolean[] crossed = new boolean[1_000_001];
        int size = 0;
        primes = new int[78_498];
        for (int p = 2; p <= 1_000_000; p++) {
            if (crossed[p]) continue;
            primes[size++] = p;
            for (int m = 2 * p; m <= 1_000_000; m += p) crossed[m] = true;
        }
        refuse(() -> check());
        refuse(() -> check(part(4, 1)));
        refuse(() -> check(part(3, 0)));
        refuse(() -> check(part(3, 1), part(3, 2)));
        refuse(() -> check(part(3, 1_000_000_001)));
        refuse(() -> check(part(1_000_003, 1)));

        // Examples, dry runs and edge cases of the page
        expect("6 28 1728", part(2, 2), part(3, 1));
        expect("6 28 1728", part(3, 1), part(2, 2));
        expect("9 91 10077696", part(2, 2), part(3, 2));
        expect("2 3 2", part(2, 1));
        expect("3 7 8", part(2, 2));
        expect("8 72 810000", part(2, 1), part(3, 1), part(5, 1));
        expect("2 999984 999983", part(999_983, 1));
        expect("500000003 500000003 1000000006", part(5, 500_000_002));
        check(part(2, 1_000_000_000));
        check(part(999_983, 1_000_000_000));
        check(part(2, 1_000_000_000), part(3, 1_000_000_000));
        check(part(2, 500_000_002), part(3, 1));
        check(part(2, 1), part(3, 500_000_002), part(5, 2));

        // Every number from 2 to 400, given by its factorisation
        for (int v = 2; v <= 400; v++) {
            int[][] f = new int[0][];
            int rest = v;
            for (int p = 2; rest > 1; p++) {
                int k = 0;
                while (rest % p == 0) {
                    rest /= p;
                    k++;
                }
                if (k > 0) {
                    f = Arrays.copyOf(f, f.length + 1);
                    f[f.length - 1] = part(p, k);
                }
            }
            check(f);
        }
        // Random: small and large exponents, only even exponents (the number is a square)
        Random random = new Random(2182);
        for (int round = 0; round < 90; round++) {
            int[][] f = new int[1 + random.nextInt(round % 3 == 0 ? 5 : 30)][];
            int start = random.nextInt(primes.length - 100);
            int most = new int[] {4, 1000, 1_000_000_000}[round % 3];
            for (int i = 0; i < f.length; i++) {
                int k = 1 + random.nextInt(most);
                if (round % 2 == 1) k = Math.max(2, k - k % 2);
                f[i] = part(primes[start + i * 3], k);
            }
            check(f);
        }
        // Largest input: all 78,498 primes below 10^6, with small, random, largest and even exponents
        int[][] f = new int[primes.length][];
        for (int i = 0; i < f.length; i++) f[i] = part(primes[i], 1 + i % 100);
        check(f);
        for (int i = 0; i < f.length; i++) f[i] = part(primes[i], 1 + random.nextInt(1_000_000_000));
        check(f);
        for (int i = 0; i < f.length; i++) f[i] = part(primes[i], 1_000_000_000);
        check(f);
        System.out.println("PASS " + cases + " cases");
    }
}
