import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.TreeSet;

/**
 * Tests for every "public class Main" on the Apple Division page (run by `npm run problems:verify`).
 * Expected values come from an independent method: the set of all reachable differences, built
 * apple by apple (a TreeSet). The slowest rung checks 20 * 2^20 bits for n = 20, a fraction of a
 * second, so every rung gets every case; only a handful of them have n = 20.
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
        return buf.toString("US-ASCII").trim();
    }

    /** Every reachable |group 1 - group 2| after each apple. */
    static long brute(long[] p) {
        TreeSet<Long> differences = new TreeSet<>();
        differences.add(0L);
        for (long w : p) {
            TreeSet<Long> next = new TreeSet<>();
            for (long d : differences) {
                next.add(d + w);
                next.add(Math.abs(d - w));
            }
            differences = next;
        }
        return differences.first();
    }

    static void check(long... p) throws Exception {
        boolean valid = p.length >= 1 && p.length <= 20;
        for (long w : p) valid &= w >= 1 && w <= 1_000_000_000;
        if (!valid) throw new IllegalStateException("bad test case: " + Arrays.toString(p));
        StringBuilder input = new StringBuilder().append(p.length).append('\n');
        for (long w : p) input.append(w).append(' ');
        String got = run(input.append('\n').toString());
        long want = brute(p);
        if (!got.equals(Long.toString(want))) {
            throw new AssertionError(Arrays.toString(p) + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(long want, long... p) throws Exception {
        if (brute(p) != want) throw new IllegalStateException("bad expected value " + want + " for " + Arrays.toString(p));
        check(p);
    }

    static void refuse(long... p) throws Exception {
        try {
            check(p);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(p));
    }

    static long[] same(int n, long w) {
        long[] p = new long[n];
        Arrays.fill(p, w);
        return p;
    }

    public static void main(String[] args) throws Exception {
        refuse();
        refuse(0);
        refuse(1_000_000_001);
        refuse(same(21, 1));

        // Examples, dry runs, edge cases and traces on the page
        expect(1, 3, 2, 7, 4, 1);
        expect(1, 3, 2, 4);
        expect(0, 8, 7, 6, 5, 4);
        expect(7, 7);
        expect(1_000_000_000, 1_000_000_000);
        expect(0, 1, 1);
        expect(0, 5, 5);
        expect(85, 100, 10, 5);
        expect(999_999_981, 1_000_000_000, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1);
        expect(0, same(20, 1_000_000_000));
        expect(1_000_000_000, same(19, 1_000_000_000));
        expect(1, same(19, 1));
        expect(1_000_000_000, 1_000_000_000, 1_000_000_000, 1_000_000_000);
        long[] powers = new long[20];
        for (int i = 0; i < 20; i++) powers[i] = 1L << i;
        expect(1, powers);

        Random random = new Random(19);
        for (int t = 0; t < 400; t++) {
            int n = 1 + random.nextInt(10);
            int max = t % 3 == 0 ? 10 : t % 3 == 1 ? 100 : 1_000_000_000;
            check(random.longs(n, 1, max + 1L).toArray());
        }
        for (int t = 0; t < 2; t++) check(random.longs(20, 900_000_000, 1_000_000_001L).toArray());
        System.out.println("PASS " + cases + " cases");
    }
}
