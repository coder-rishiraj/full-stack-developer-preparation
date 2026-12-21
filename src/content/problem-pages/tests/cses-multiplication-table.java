import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Multiplication Table page (run by `npm run problems:verify`).
 *
 * Every odd n up to 301 is compared with an independent count of how often each product occurs.
 * Larger answers come from the official CSES tests and from a separate search in this file.
 * The page's faster counting methods are also compared with a direct count for every x on small tables.
 *
 * Two rungs are too slow for the largest inputs: `sortWholeTable` stores n * n numbers and
 * `mergeRows` takes about n * n / 2 heap steps, so both stop at n = 1,501.
 */
class Tests {
    static int cases = 0;
    static final boolean SLOW = declares("sortWholeTable") || declares("mergeRows");

    public static void main(String[] args) throws Exception {
        // The examples and dry runs of the page.
        check(3, 3);
        check(5, 8);

        // Official CSES tests stored with the site (public/tests/cses/cses-multiplication-table.json).
        check(1, 1L);
        check(3, 3L);
        check(5, 8L);
        check(7, 12L);
        check(111111, 2304768932L);
        check(999997, 186681673010L);
        check(999999, 186682420008L);
        check(41, 336L);

        // Every odd n up to 301 against a tally of all products.
        for (int n = 1; n <= 301; n += 2) check(n, bruteForce(n));
        check(1501, bruteForce(1501));

        // Large n against a separate search, including values where n * n does not fit in an int.
        for (int n : new int[] {46_339, 46_341, 65_537, 99_999, 524_287, 999_983, 999_995, 999_999}) {
            if (!SLOW) check(n, reference(n));
        }

        // The page's counting helpers, for every x of small tables and random x of large ones.
        for (String name : new String[] {"countAtMost", "countBySymmetry", "countAlongHull"}) {
            if (declares(name)) checkCounter(name);
        }

        // The test inputs themselves must be valid.
        expectInvalid("0\n");
        expectInvalid("4\n");
        expectInvalid("1000000\n");
        expectInvalid("1000001\n");
        expectInvalid("-3\n");

        System.out.println("PASS " + cases + " cases");
    }

    static void check(int n, long want) throws Exception {
        if (SLOW && n > 1501) return;
        expect(n + "\n", want);
    }

    static void checkCounter(String name) throws Exception {
        Method counter = Main.class.getDeclaredMethod(name, long.class, long.class);
        counter.setAccessible(true);
        for (int n = 1; n <= 40; n++) {
            for (long x = 1; x <= (long) n * n; x++) compare(counter, n, x);
        }
        Random random = new Random(2422);
        for (int round = 0; round < 40; round++) {
            long n = 1 + random.nextInt(999_999);
            compare(counter, n, 1 + (long) (random.nextDouble() * n * n));
            compare(counter, n, 1 + (long) (random.nextDouble() * n));
            compare(counter, n, n * n);
            compare(counter, n, n * n - 1 < 1 ? 1 : n * n - 1);
        }
        cases++;
    }

    static void compare(Method counter, long n, long x) throws Exception {
        long got = (Long) counter.invoke(null, n, x);
        long want = staircase(n, x);
        if (got != want) throw new AssertionError(counter.getName() + "(" + n + ", " + x + ") = " + got + ", expected " + want);
    }

    /** Counts products <= x with a walk from the top right corner: no division at all. */
    static long staircase(long n, long x) {
        long count = 0, column = n;
        for (long row = 1; row <= n && column > 0; row++) {
            while (column > 0 && row * column > x) column--;
            count += column;
        }
        return count;
    }

    static long reference(long n) {
        long middle = n * n / 2 + 1, below = 0;                  // at most `below` products are too few
        for (long bit = 1L << 40; bit > 0; bit >>= 1) {
            if (staircase(n, below + bit) < middle) below += bit;
        }
        return below + 1;
    }

    /** Tallies every product, then walks up to the middle position. */
    static long bruteForce(int n) {
        int[] times = new int[n * n + 1];
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= n; j++) times[i * j]++;
        }
        int left = (n * n + 1) / 2, value = 0;
        while (left > 0) left -= times[++value];
        return value;
    }

    static void requireValid(String input) {
        long[] v = numbers(input);
        require(v.length == 1 && v[0] >= 1 && v[0] < 1_000_000 && v[0] % 2 == 1, "bad n");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    static void expect(String input, long want) throws Exception {
        requireValid(input);
        String got = run(input).trim();
        if (!got.equals(Long.toString(want))) {
            String shown = input.length() > 200 ? input.substring(0, 200) + "..." : input;
            throw new AssertionError("input:\n" + shown + "\nexpected " + want + ", got " + got);
        }
        cases++;
    }

    static void expectInvalid(String input) {
        try {
            requireValid(input);
        } catch (IllegalArgumentException e) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid test input: " + input);
    }

    static void require(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    static long[] numbers(String input) {
        String[] t = input.trim().split("\\s+");
        long[] v = new long[t.length];
        for (int i = 0; i < t.length; i++) v[i] = Long.parseLong(t[i]);
        return v;
    }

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
}
