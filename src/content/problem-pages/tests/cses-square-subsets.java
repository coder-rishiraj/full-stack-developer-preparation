import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Square Subsets page (run by `npm run problems:verify`).
 * The reference computes the rank with columns: one bit list of length n per prime, combined with each other. For n up
 * to 12 it is itself compared with all subsets, whose products are tested with BigInteger.sqrt().
 * Slow rungs: the program that tries all subsets (method "takeOrSkip") gets inputs up to n = 10, the one with tables
 * over sets of small primes (method "addTables") up to n = 100. All others get every input, also n = 5000.
 */
class Tests {
    static int cases = 0;
    static int largest = 5000;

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

    static void compare(String input, long[] want) throws Exception {
        String printed = run(input).trim();
        String[] got = printed.isEmpty() ? new String[0] : printed.split("\\s+");
        if (got.length != want.length) {
            throw new AssertionError("expected " + want.length + " numbers, got " + got.length
                    + (input.length() < 500 ? " for\n" + input : ""));
        }
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("number " + (i + 1) + ": expected " + want[i] + " but got " + got[i]
                        + (input.length() < 500 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    static String text(String firstLine, int[] x) {
        StringBuilder in = new StringBuilder(firstLine).append('\n');
        for (int v : x) in.append(v).append(' ');
        return in.append('\n').toString();
    }

    static int[] random(Random random, int n, int most) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = random.nextInt(most + 1);
        return x;
    }
    static void validate(int[] x) {
        if (x.length < 1 || x.length > 5000) throw new IllegalStateException("bad size: " + x.length);
        for (int v : x) if (v < 1 || v > 5000) throw new IllegalStateException("bad value: " + v);
    }

    static long plain(int[] x) {
        long count = 0;
        for (int mask = 0; mask < 1 << x.length; mask++) {
            BigInteger product = BigInteger.ONE;
            for (int i = 0; i < x.length; i++) if ((mask >> i & 1) == 1) product = product.multiply(BigInteger.valueOf(x[i]));
            BigInteger root = product.sqrt();
            if (root.multiply(root).equals(product)) count++;
        }
        return count;
    }

    static long reference(int[] x) {
        List<BitSet> columns = new ArrayList<>();
        for (int p = 2; p <= 5000; p++) {
            boolean prime = true;
            for (int d = 2; d * d <= p; d++) if (p % d == 0) prime = false;
            if (!prime) continue;
            BitSet odd = new BitSet(x.length);
            for (int i = 0; i < x.length; i++) for (int v = x[i]; v % p == 0; v /= p) odd.flip(i);
            columns.add(odd);
        }
        int rank = 0;
        for (int c = 0; c < columns.size(); c++) {
            int first = columns.get(c).nextSetBit(0);
            if (first < 0) continue;
            rank++;
            for (int d = c + 1; d < columns.size(); d++) if (columns.get(d).get(first)) columns.get(d).xor(columns.get(c));
        }
        return BigInteger.TWO.modPow(BigInteger.valueOf(x.length - rank), BigInteger.valueOf(1_000_000_007)).longValue();
    }

    static void check(int[] x) throws Exception {
        validate(x);
        if (x.length > largest) return;
        long want = reference(x);
        if (x.length <= 12 && plain(x) != want) throw new IllegalStateException("the reference is wrong");
        compare(text("" + x.length, x), new long[] {want});
    }

    static void refuse(int... x) throws Exception {
        try {
            check(x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void expect(long want, int... x) throws Exception {
        if (reference(x) != want) throw new IllegalStateException("the reference is wrong");
        int before = cases;
        check(x);
        if (cases == before) throw new IllegalStateException("a page case was skipped");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("takeOrSkip")) largest = 10;
            if (m.getName().equals("addTables")) largest = 100;
        }
        refuse();
        refuse(0);
        refuse(5001);
        refuse(new int[5001]);

        // Examples, dry runs and edge cases of the page
        expect(4, 2, 2, 3, 6);
        expect(4, 6, 10, 15, 4);
        expect(2, 1);
        expect(1, 2);
        expect(2, 64);
        expect(8, 4, 9, 4900);
        expect(4, 5, 5, 5);
        expect(1, 71, 142);
        expect(2, 71, 142, 2);
        expect(2, 4999, 4999);
        expect(1, 4999, 5000);
        expect(4, 142, 213, 6, 71, 71);

        Random random = new Random(3193);
        int[] friendly = {2, 3, 6, 10, 15, 30, 71, 142, 213, 426, 73, 146, 219, 1, 4, 72, 98, 5000, 4999, 4489, 4757};
        for (int round = 0; round < 30; round++) {
            int[] x = new int[1 + random.nextInt(10)];
            for (int i = 0; i < x.length; i++) x[i] = round % 2 == 0 ? friendly[random.nextInt(friendly.length)] : 1 + random.nextInt(60);
            check(x);
        }
        for (int most : new int[] {10, 200, 5000}) {
            int[] x = new int[100];
            for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(most);
            check(x);
        }

        int n = 5000;
        int[] all = new int[n], ones = new int[n], largePrimes = new int[n], any = new int[n];
        for (int i = 0; i < n; i++) {
            all[i] = i + 1;
            largePrimes[i] = n - i;
            any[i] = 1 + random.nextInt(n);
        }
        Arrays.fill(ones, 1);
        check(all);
        check(ones);
        check(largePrimes);
        check(any);
        System.out.println("PASS " + cases + " cases");
    }
}
