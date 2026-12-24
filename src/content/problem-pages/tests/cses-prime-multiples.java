import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Prime Multiples page (run by `npm run problems:verify`).
 * Small n: the reference marks all multiples in an array. Large n: it adds one prime after the other to a list of
 * signed products with BigInteger, and cuts products above n. Slow rung: the program that tests every number
 * (method "hasDivisor") only gets n * k <= 100 million. The others get every input, also n = 10^18 with 20 primes.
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

    static final long MOST = 1_000_000_000_000_000_000L;
    static boolean slow;

    static long marked(int n, long[] a) {
        boolean[] mark = new boolean[n + 1];
        for (long p : a) for (long m = p; m <= n; m += p) mark[(int) m] = true;
        long count = 0;
        for (boolean b : mark) if (b) count++;
        return count;
    }

    static long signed(long n, long[] a) {
        BigInteger limit = BigInteger.valueOf(n), left = limit;     // left = numbers without any of the primes
        List<BigInteger> products = new ArrayList<>();
        products.add(BigInteger.ONE);
        for (long p : a) {
            int size = products.size();
            for (int i = 0; i < size; i++) {
                BigInteger next = products.get(i).multiply(BigInteger.valueOf(-p));
                if (next.abs().compareTo(limit) > 0) continue;
                products.add(next);
                BigInteger multiples = limit.divide(next.abs());
                left = next.signum() > 0 ? left.add(multiples) : left.subtract(multiples);
            }
        }
        return limit.subtract(left).longValueExact();
    }

    static void check(long n, long... a) throws Exception {
        if (n < 1 || n > MOST || a.length < 1 || a.length > 20) throw new IllegalStateException("bad size");
        for (int i = 0; i < a.length; i++) {
            if (a[i] < 2 || a[i] > n || !BigInteger.valueOf(a[i]).isProbablePrime(30)) throw new IllegalStateException("bad prime: " + a[i]);
            for (int j = 0; j < i; j++) if (a[i] == a[j]) throw new IllegalStateException("not distinct: " + a[i]);
        }
        if (slow && n > 100_000_000 / a.length) return;
        long want = signed(n, a);
        if (n <= 1_000_000 && want != marked((int) n, a)) throw new IllegalStateException("the reference is wrong");
        StringBuilder in = new StringBuilder().append(n).append(' ').append(a.length).append('\n');
        for (long p : a) in.append(p).append(' ');
        compare(in.append('\n').toString(), "" + want);
    }

    static void expect(long want, long n, long... a) throws Exception {
        if (signed(n, a) != want) throw new IllegalStateException("bad expected value " + want);
        check(n, a);
    }

    static long[] firstPrimes(int k) {
        long[] a = new long[k];
        long next = 2;
        for (int i = 0; i < k; next++) if (BigInteger.valueOf(next).isProbablePrime(30)) a[i++] = next;
        return a;
    }

    /** The largest k primes that are at most limit, the largest first. */
    static long[] lastPrimes(long limit, int k) {
        long[] a = new long[k];
        for (int i = 0; i < k; limit--) if (BigInteger.valueOf(limit).isProbablePrime(30)) a[i++] = limit;
        return a;
    }

    public static void main(String[] args) throws Exception {
        slow = has("hasDivisor");
        refuse(() -> check(20));
        refuse(() -> check(0, 2));
        refuse(() -> check(20, 4));
        refuse(() -> check(20, 1));
        refuse(() -> check(20, 23));
        refuse(() -> check(20, 5, 2, 5));
        refuse(() -> check(MOST + 1, 2));
        refuse(() -> check(100, firstPrimes(21)));

        // Examples, dry runs and edge cases of the page
        expect(12, 20, 2, 5);
        expect(22, 30, 2, 3, 5);
        expect(22, 30, 5, 3, 2);
        expect(1, 2, 2);
        expect(1, 7, 7);
        expect(4, 7, 5, 7, 3);
        expect(MOST / 2, MOST, 2);
        expect(1, 999_999_999_999_999_989L, 999_999_999_999_999_989L);
        check(MOST, 999_999_937, 1_000_000_007);
        check(MOST, firstPrimes(20));
        check(71, firstPrimes(20));
        check(MOST, lastPrimes(MOST, 20));
        check(MOST, lastPrimes(1_000_000_000, 20));
        check(MOST, lastPrimes(1_000_000, 20));
        check(MOST, 2, 999_999_999_999_999_989L, 3, 1_000_000_007);

        // Random small cases in any order of the primes
        Random random = new Random(2185);
        long[] pool = firstPrimes(20);
        List<Long> order = new ArrayList<>();
        for (long p : pool) order.add(p);
        for (int round = 0; round < 120; round++) {
            Collections.shuffle(order, random);
            long n = 71 + random.nextInt(round % 2 == 0 ? 500 : 200_000);
            long[] a = new long[1 + random.nextInt(round < 100 ? 8 : 20)];
            for (int i = 0; i < a.length; i++) a[i] = order.get(i);
            check(n, a);
        }
        // Random large cases: primes of all sizes
        for (int round = 0; round < 12; round++) {
            long n = MOST - random.nextInt(1_000_000_000);
            long[] a = new long[20];
            for (int i = 0; i < 20; i++) {
                do {
                    a[i] = BigInteger.probablePrime(3 + random.nextInt(round % 3 == 0 ? 56 : 12), random).longValueExact();
                    for (int j = 0; j < i; j++) if (a[j] == a[i]) a[i] = 0;
                } while (a[i] == 0 || a[i] > n);
            }
            check(n, a);
        }
        if (Arrays.stream(firstPrimes(20)).max().getAsLong() != 71) throw new IllegalStateException("bad primes");
        System.out.println("PASS " + cases + " cases");
    }
}
