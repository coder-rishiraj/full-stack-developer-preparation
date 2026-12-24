import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Triangle Number Sums page (run by `npm run problems:verify`).
 * Numbers up to 20,000 are compared with a reference that marks all sums of one, two and three triangle numbers,
 * without using any theorem. For large n, "1" and "2" are built from chosen triangle numbers, and "3" is confirmed
 * by a prime with the remainder 3 modulo 4 that divides 4n + 1 exactly once (chosen, not searched for).
 * Slow rungs: the table over all values (method "fillTable") only gets n up to 20,000. The binary searches
 * (method "searchPartners") get large n too, but only in inputs with at most five tests.
 */
class Tests {
    static final long MAX = 1_000_000_000_000L;
    static int cases = 0;
    static boolean table, partners;
    static int[] small;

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

    static long triangle(long k) {
        return k * (k + 1) / 2;
    }

    /** marks[v] = fewest triangle numbers for v, by adding every triangle number to everything found before. */
    static int[] reference(int max) {
        int[] marks = new int[max + 1];
        List<Integer> last = new ArrayList<>(List.of(0));
        for (int count = 1; !last.isEmpty(); count++) {
            List<Integer> next = new ArrayList<>();
            for (int v : last) {
                for (int k = 1; v + triangle(k) <= max; k++) {
                    int sum = v + (int) triangle(k);
                    if (marks[sum] == 0) {
                        marks[sum] = count;
                        next.add(sum);
                    }
                }
            }
            last = next;
        }
        for (int v = 1; v <= max; v++) if (marks[v] < 1 || marks[v] > 3) throw new IllegalStateException("theorem fails at " + v);
        return marks;
    }

    static void check(long[] numbers, int[] want) throws Exception {
        if (numbers.length < 1 || numbers.length > 100 || want.length != numbers.length) throw new IllegalStateException("bad number of tests");
        long max = 0;
        StringBuilder in = new StringBuilder().append(numbers.length).append('\n');
        for (int i = 0; i < numbers.length; i++) {
            if (numbers[i] < 1 || numbers[i] > MAX) throw new IllegalStateException("n is not allowed: " + numbers[i]);
            if (numbers[i] < small.length && small[(int) numbers[i]] != want[i]) throw new IllegalStateException("bad expected value");
            max = Math.max(max, numbers[i]);
            in.append(numbers[i]).append('\n');
        }
        if (table && max > 20_000 || partners && max > 1_000_000_000L && numbers.length > 5) return;
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) throw new AssertionError("n = " + numbers[i] + ": expected " + want[i] + " but got " + got[i]);
        }
        cases++;
    }

    static void one(long n, int want) throws Exception {
        check(new long[] {n}, new int[] {want});
    }

    static void refuse(long n, int want) throws Exception {
        try {
            one(n, want);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n);
    }

    static boolean isPrime(long p) {
        for (long d = 2; d * d <= p; d++) if (p % d == 0) return false;
        return p > 1;
    }

    /** A number n up to MAX whose 4n + 1 has the prime p = 4j + 3 exactly once, so two triangle numbers are not enough. */
    static long needsThree(Random random, long p) {
        while (true) {
            long most = (4 * MAX + 1) / p;
            long other = most - most % 4 + 3 - 4 * (random.nextInt(1000) % (most / 4 + 1));
            if (other > most) other -= 4;
            if (other > 0 && other % p != 0) return (p * other - 1) / 4;
        }
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            table |= m.getName().equals("fillTable");
            partners |= m.getName().equals("searchPartners");
        }
        small = reference(20_000);
        refuse(0, 1);
        refuse(MAX + 1, 3);
        refuse(5, 2);

        // Examples, dry runs and edge cases of the page
        check(new long[] {1, 2, 3, 42, 1337}, new int[] {1, 2, 1, 2, 3});
        check(new long[] {5, 12, 8, 15}, new int[] {3, 2, 3, 1});
        one(1, 1);
        one(2, 2);
        one(5, 3);
        one(12, 2);
        one(8, 3);
        one(MAX, 2);
        one(MAX - 2, 3);
        one(triangle(1_414_213), 1);
        one(triangle(1_414_212) + 1, 2);
        // All numbers up to 20,000
        for (int from = 1; from <= 20_000; from += 100) {
            long[] numbers = new long[100];
            int[] want = new int[100];
            for (int i = 0; i < 100; i++) want[i] = small[(int) (numbers[i] = from + i)];
            check(numbers, want);
        }
        // Large numbers with a known answer
        Random random = new Random(3406);
        long[] bad = {3, 7, 11, 1019, 99_991, 999_983, 1_414_211, 1_999_979, 1_999_993, 2_000_003, 10_000_019};
        for (int round = 0; round < 12; round++) {
            int size = round < 8 ? 5 : 100;
            long[] numbers = new long[size];
            int[] want = new int[size];
            for (int i = 0; i < size; i++) {
                long p = bad[random.nextInt(bad.length)];
                int kind = round == 8 ? 3 : 1 + random.nextInt(3);
                if (kind == 3 && p % 4 == 3 && isPrime(p)) {
                    numbers[i] = needsThree(random, p);
                    want[i] = 3;
                } else if (kind == 1) {
                    numbers[i] = triangle(1 + random.nextInt(1_414_213));
                    want[i] = 1;
                } else {
                    long a = 1 + random.nextInt(1_000_000), b = 1 + random.nextInt(999_999), n = triangle(a) + triangle(b);
                    long root = Math.round(Math.sqrt(2.0 * n) - 0.5);
                    numbers[i] = n;
                    want[i] = triangle(root) == n ? 1 : 2;
                }
            }
            check(numbers, want);
        }
        long[] numbers = new long[100];
        int[] want = new int[100];
        java.util.Arrays.fill(numbers, MAX - 2);
        java.util.Arrays.fill(want, 3);
        check(numbers, want);
        System.out.println("PASS " + cases + " cases");
    }
}
