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
 * Tests for every "public class Main" on the Counting Necklaces page (run by `npm run problems:verify`).
 * Tiny inputs: the reference stores the smallest turn of every row in a set. Up to n = 1500 it computes the exact sum with
 * BigInteger, divides by n and checks that nothing is left over. Large n: a sum over the divisors with a table of phi.
 * Slow rungs: the program that lists all rows (method "nextRow") only gets m^n <= 300,000, the one that walks along the
 * loops (method "loopsByWalking") only gets n <= 3000. The others get every case, also n = m = 10^6.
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

    /** The program must print exactly one number, spaces and line ends do not matter. */
    static void compare(String input, long want) throws Exception {
        String got = run(input).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("expected " + want + " but got " + got + (input.length() < 500 ? " for\n" + input : ""));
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

    static final long MOD = 1_000_000_007;

    static final int MOST = 1_000_000;
    static final BigInteger BIG = BigInteger.valueOf(MOD);
    static int[] phi = new int[MOST + 1];
    static boolean lists, loops;

    static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    static long bySet(int n, int m) {
        int all = 1;
        for (int i = 0; i < n; i++) all *= m;
        Set<String> kinds = new HashSet<>();
        for (int code = 0; code < all; code++) {
            StringBuilder row = new StringBuilder();
            for (int i = 0, rest = code; i < n; i++, rest /= m) row.append((char) ('a' + rest % m));
            String best = row.toString();
            for (int s = 1; s < n; s++) {
                String turned = row.substring(s) + row.substring(0, s);
                if (turned.compareTo(best) < 0) best = turned;
            }
            kinds.add(best);
        }
        return kinds.size();
    }

    static long exact(int n, int m) {
        BigInteger[] power = new BigInteger[n + 1];
        power[0] = BigInteger.ONE;
        for (int i = 1; i <= n; i++) power[i] = power[i - 1].multiply(BigInteger.valueOf(m));
        BigInteger sum = BigInteger.ZERO;
        for (int turn = 0; turn < n; turn++) sum = sum.add(power[gcd(turn, n)]);
        BigInteger[] parts = sum.divideAndRemainder(BigInteger.valueOf(n));
        if (parts[1].signum() != 0) throw new IllegalStateException("not divisible by n");
        return parts[0].mod(BIG).longValueExact();
    }

    static long byDivisors(int n, int m) {
        BigInteger sum = BigInteger.ZERO;
        for (int d = 1; d <= n; d++) {
            if (n % d == 0) sum = sum.add(BigInteger.valueOf(m).modPow(BigInteger.valueOf(d), BIG).multiply(BigInteger.valueOf(phi[n / d])));
        }
        return sum.multiply(BigInteger.valueOf(n).modInverse(BIG)).mod(BIG).longValueExact();
    }

    static void check(int n, int m) throws Exception {
        if (n < 1 || n > MOST || m < 1 || m > MOST) throw new IllegalStateException("bad size");
        boolean tiny = n * Math.log(m) <= Math.log(300_000) && n <= 1000;
        if (lists && !tiny || loops && n > 3000) return;
        long want = byDivisors(n, m);
        if (n <= 150 && want != exact(n, m)) throw new IllegalStateException("the reference is wrong");
        if (m <= 26 && n <= 12 && n * Math.log(m) <= Math.log(5000) && want != bySet(n, m)) throw new IllegalStateException("the reference is wrong");
        compare(n + " " + m + "\n", want);
    }

    static void expect(long want, int n, int m) throws Exception {
        if (byDivisors(n, m) != want) throw new IllegalStateException("bad expected value " + want);
        check(n, m);
    }

    public static void main(String[] args) throws Exception {
        lists = has("nextRow");
        loops = has("loopsByWalking");
        for (int i = 0; i <= MOST; i++) phi[i] = i;
        for (int p = 2; p <= MOST; p++) if (phi[p] == p) for (int i = p; i <= MOST; i += p) phi[i] -= phi[i] / p;
        refuse(() -> check(0, 3));
        refuse(() -> check(3, 0));
        refuse(() -> check(MOST + 1, 3));
        refuse(() -> check(3, MOST + 1));

        // Examples, dry runs and edge cases of the page
        expect(24, 4, 3);
        expect(6, 4, 2);
        expect(14, 6, 2);
        expect(7, 1, 7);
        expect(MOST, 1, MOST);
        expect(1, 12, 1);
        expect(1, MOST, 1);
        expect(11165, 7, 5);
        expect(352, 12, 2);
        for (int n = 1; n <= 12; n++) for (int m = 1; m <= 12; m++) check(n, m);
        for (int n = 13; n <= 18; n++) check(n, 2);
        for (int n = 1; n <= 100; n++) check(n, 1 + n * 7919 % 1000);
        if (exact(1500, 999_983) != byDivisors(1500, 999_983)) throw new IllegalStateException("the reference is wrong");
        check(1500, 999_983);
        check(2520, MOST);
        check(2999, 2);
        Random random = new Random(2209);
        for (int round = 0; round < 12; round++) check(1 + random.nextInt(MOST), 1 + random.nextInt(MOST));
        for (int n : new int[] {MOST, 720_720, 999_983, 524_288, 999_999, 998_001, 994_009}) check(n, MOST - n % 1000);
        expect(905621449, MOST, MOST);
        if (Arrays.stream(phi, 1, 11).sum() != 32) throw new IllegalStateException("bad phi");
        System.out.println("PASS " + cases + " cases");
    }
}
