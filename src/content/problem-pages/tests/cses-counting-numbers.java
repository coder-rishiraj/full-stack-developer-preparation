import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Counting Numbers page (run by `npm run problems:verify`).
 * Small ranges are compared with a check of the text of every number. Large ones are compared with a count
 * that carries the number of good prefixes for each last digit from left to right.
 * Slow rungs: checking every number (method "isGood") only gets ranges of up to 700,000 numbers, and building
 * without memory (method "build") only gets b up to 2,000,000.
 */
class Tests {
    static final long MAX = 1_000_000_000_000_000_000L;
    static int cases = 0;
    static long widest = MAX, largest = MAX;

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

    static long everyNumber(long a, long b) {
        long found = 0;
        for (long x = a; x <= b; x++) {
            String s = Long.toString(x);
            boolean good = true;
            for (int i = 1; i < s.length(); i++) if (s.charAt(i) == s.charAt(i - 1)) good = false;
            if (good) found++;
        }
        return found;
    }

    /** Good numbers in 0..x: prefixes[d] = good prefixes that end in d and are smaller than the limit's. */
    static long byPrefixes(long x) {
        if (x < 0) return 0;
        String s = Long.toString(x);
        long[] prefixes = new long[10];
        boolean limitGood = true;
        for (int i = 0; i < s.length(); i++) {
            int own = s.charAt(i) - '0', before = i == 0 ? -1 : s.charAt(i - 1) - '0';
            long all = 0;
            for (long p : prefixes) all += p;
            long[] next = new long[10];
            for (int d = 0; d < 10; d++) {
                next[d] = all - prefixes[d];
                if (i > 0 && d > 0) next[d]++;              // a shorter number starts here
                if (limitGood && d < own && d != before && (i > 0 || d > 0)) next[d]++;
            }
            if (own == before) limitGood = false;
            prefixes = next;
        }
        long total = 1;                                     // the number 0
        for (long p : prefixes) total += p;
        return x > 0 && limitGood ? total + 1 : total;
    }

    static void check(long a, long b) throws Exception {
        if (a < 0 || a > b || b > MAX) throw new IllegalStateException("bad range: " + a + " " + b);
        if (b - a > widest || b > largest) return;
        long want = byPrefixes(b) - byPrefixes(a - 1);
        if (b - a <= 2_000 && everyNumber(a, b) != want) throw new IllegalStateException("references differ: " + a + " " + b);
        String got = run(a + " " + b + "\n");
        if (!got.equals("" + want)) throw new AssertionError(a + " " + b + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(long a, long b, long want) throws Exception {
        if (byPrefixes(b) - byPrefixes(a - 1) != want) throw new IllegalStateException("bad expected value: " + a + " " + b);
        check(a, b);
    }

    static void refuse(long a, long b) throws Exception {
        try {
            check(a, b);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + a + " " + b);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("isGood")) widest = 700_000;
            if (m.getName().equals("build")) largest = 2_000_000;
        }
        refuse(-1, 5);
        refuse(6, 5);
        refuse(0, MAX + 1);

        // Examples, dry runs, edge cases, and the official tests with their expected outputs
        expect(123, 321, 171);
        expect(0, 21, 21);
        expect(0, 321, 273);
        expect(0, 122, 102);
        expect(0, 0, 1);
        expect(0, 9, 10);
        expect(5, 5, 1);
        expect(11, 11, 0);
        expect(98, 101, 2);
        expect(0, 100, 91);
        expect(1, 100, 90);
        expect(2, 100, 89);
        expect(11, 12, 1);
        expect(1000, 1099, 81);
        expect(12345, 12378, 31);
        expect(555, 17171, 11432);
        expect(9123, 33333, 15946);
        expect(9213, 33433, 15865);
        expect(123456, 654321, 322926);
        // The largest numbers
        expect(0, MAX, 168856464709124011L);
        expect(1, MAX, 168856464709124010L);
        expect(MAX, MAX, 0);
        expect(MAX - 1, MAX, 0);
        expect(989898989898989898L, 989898989898989898L, 1);

        for (int a = 0; a <= 40; a++) for (int b = a; b <= 130; b += 3) check(a, b);
        Random random = new Random(368);
        for (int t = 0; t < 400; t++) {
            long a = random.nextInt(t % 2 == 0 ? 12_000 : 1_900_000);
            check(a, a + random.nextInt(2_000));
        }
        for (int t = 0; t < 20; t++) check(random.nextInt(500_000), 500_000 + random.nextInt(150_000));
        for (int t = 0; t < 2_000; t++) {
            long x = Math.floorMod(random.nextLong(), MAX + 1) / (1L << random.nextInt(50));
            long y = Math.floorMod(random.nextLong(), MAX + 1) / (1L << random.nextInt(50));
            check(Math.min(x, y), Math.max(x, y));
        }
        for (int t = 0; t < 200; t++) {
            long x = Math.floorMod(random.nextLong(), MAX - 1_000);
            check(x, x + random.nextInt(1_000));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
