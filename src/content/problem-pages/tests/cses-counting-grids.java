import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Counting Grids page (run by `npm run problems:verify`).
 * The reference for n <= 4 stores the smallest turn of each grid in a set. For larger n it works modulo 4 * (10^9 + 7), so it
 * can really divide by 4 and check that nothing is left over; up to n = 120 it is compared with the exact number.
 * Slow rungs: the program that lists all grids (method "quarterTurn") only gets n <= 4, the one that walks along the
 * loops (method "loopsByWalking") only gets n <= 1200. The others get every case up to n = 10^9.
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

    static final int MOST = 1_000_000_000;
    static final BigInteger FOUR = BigInteger.valueOf(4);
    static boolean lists, loops;

    static long bySet(int n) {
        Set<String> kinds = new HashSet<>();
        for (int code = 0; code < 1 << (n * n); code++) {
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < n * n; i++) text.append((code >> i) & 1);
            String grid = text.toString(), best = grid;
            for (int turn = 0; turn < 3; turn++) {
                StringBuilder turned = new StringBuilder();
                for (int r = 0; r < n; r++) for (int c = 0; c < n; c++) turned.append(grid.charAt((n - 1 - c) * n + r));
                grid = turned.toString();
                if (grid.compareTo(best) < 0) best = grid;
            }
            kinds.add(best);
        }
        return kinds.size();
    }

    /** The number of loops, counted from the shape: k rings of a grid with a middle square or without. */
    static BigInteger loops(long n, int size) {
        BigInteger all = BigInteger.valueOf(n).pow(2), middle = BigInteger.valueOf(n % 2);
        return all.subtract(middle).divide(BigInteger.valueOf(size)).add(middle);
    }

    static BigInteger quarterOf(BigInteger sum) {
        BigInteger[] parts = sum.divideAndRemainder(FOUR);
        if (parts[1].signum() != 0) throw new IllegalStateException("not divisible by 4");
        return parts[0];
    }

    static long reference(long n) {
        BigInteger mod = BigInteger.valueOf(4 * MOD), sum = BigInteger.ZERO;
        for (int size : new int[] {1, 4, 2, 4}) sum = sum.add(BigInteger.TWO.modPow(loops(n, size), mod));
        long result = quarterOf(sum.mod(mod)).longValueExact() % MOD;
        if (n <= 120) {
            BigInteger exact = BigInteger.ZERO;
            for (int size : new int[] {1, 4, 2, 4}) exact = exact.add(BigInteger.ONE.shiftLeft(loops(n, size).intValueExact()));
            if (quarterOf(exact).mod(BigInteger.valueOf(MOD)).longValueExact() != result) throw new IllegalStateException("the reference is wrong");
        }
        return result;
    }

    static void check(long n) throws Exception {
        if (n < 1 || n > MOST) throw new IllegalStateException("bad n");
        if (lists && n > 4 || loops && n > 1200) return;
        compare(n + "\n", reference(n));
    }

    static void expect(long n, long want) throws Exception {
        if (reference(n) != want) throw new IllegalStateException("bad expected value " + want);
        check(n);
    }

    public static void main(String[] args) throws Exception {
        lists = has("quarterTurn");
        loops = has("loopsByWalking");
        for (int n = 1; n <= 4; n++) if (bySet(n) != reference(n)) throw new IllegalStateException("the reference is wrong");
        refuse(() -> check(0));
        refuse(() -> check(MOST + 1L));

        // Examples, dry runs and edge cases of the page
        expect(4, 16456);
        expect(1, 2);
        expect(2, 6);
        expect(3, 140);
        expect(5, 8390720);
        expect(6, 179934857);
        expect(MOST, 179934857);
        for (int n = 1; n <= 120; n++) check(n);
        check(1199);
        check(1200);
        for (long n : new long[] {31_622, 31_623, 46_340, 46_341, 65_536, 92_682, 500_000_003, 999_999_999, 999_999_998}) check(n);
        Random random = new Random(2210);
        for (int round = 0; round < 200; round++) check(1 + random.nextInt(MOST));
        System.out.println("PASS " + cases + " cases");
    }
}
