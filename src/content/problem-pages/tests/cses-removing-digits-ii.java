import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Removing Digits II page (run by `npm run problems:verify`).
 * Numbers up to 300,000 are compared with a table that tries every digit, so the greedy choice is not taken for
 * granted. Larger ones are compared with a recursion on (places, maximum before them, value) with a hash map.
 * Slow rungs: the table over all numbers (method "tryAllDigits") gets n up to 300,000, the step-by-step greedy
 * (without the methods "walk" and "countDown") up to 5,000,000, and the one with blocks of 100 (method "walk")
 * up to 130,000,000.
 */
class Tests {
    static final long MAX = 1_000_000_000_000_000_000L;
    static final int SMALL = 300_000;
    static int cases = 0;
    static long limit = 5_000_000;
    static int[] table = new int[SMALL + 1];
    static Map<String, long[]> known = new HashMap<>();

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

    /** Steps until the last places (now worth value, all below size) go below 0, and the distance below 0. */
    static long[] fall(long size, int before, long value) {
        if (size == 1) return before == 0 ? new long[] {0, 0} : new long[] {1, before};
        String key = size + " " + before + " " + value;
        long[] saved = known.get(key);
        if (saved != null) return saved;
        long part = size / 10, steps = 0, left = value;
        while (left >= 0) {
            int digit = (int) (left / part), max = Math.max(before, digit);
            if (part == 1) {
                if (max == 0) break;
                left -= max;
                steps++;
            } else {
                long[] inner = fall(part, max, left % part);
                steps += inner[0];
                if (max == 0) {
                    left = 0;
                    break;
                }
                left = digit * part - inner[1];
            }
        }
        long[] result = {steps, -left};
        known.put(key, result);
        return result;
    }

    static long reference(long n) {
        if (n == MAX) return 1 + reference(MAX - 1);        // the only digit that is not 0 is a 1
        return fall(MAX, 0, n)[0];
    }

    static void check(long n) throws Exception {
        if (n < 1 || n > MAX) throw new IllegalStateException("bad n: " + n);
        if (n > limit) return;
        long want = reference(n);
        if (n <= SMALL && table[(int) n] != want) throw new IllegalStateException("the references differ for " + n);
        String got = run(n + "\n");
        if (!got.equals("" + want)) throw new AssertionError("n = " + n + ": expected " + want + " but got " + got);
        cases++;
    }

    static void expect(long n, long want) throws Exception {
        if (reference(n) != want) throw new IllegalStateException("bad expected value for " + n);
        check(n);
    }

    static void refuse(long n) throws Exception {
        try {
            check(n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("tryAllDigits")) limit = SMALL;
            if (m.getName().equals("walk")) limit = 130_000_000;
            if (m.getName().equals("countDown")) limit = MAX;
        }
        for (int v = 1; v <= SMALL; v++) {
            int best = Integer.MAX_VALUE;
            for (char c : Integer.toString(v).toCharArray()) if (c != '0') best = Math.min(best, table[v - (c - '0')]);
            table[v] = best + 1;
        }
        refuse(0);
        refuse(-5);
        refuse(MAX + 1);

        // Examples, dry runs, edge cases, and the official tests with their expected outputs
        expect(27, 5);
        expect(352, 61);
        expect(1, 1);
        expect(5, 1);
        expect(9, 1);
        expect(10, 2);
        expect(99, 16);
        expect(100, 17);
        expect(1005, 154);
        expect(123, 22);
        expect(123_456, 16_715);
        expect(1_000_000, 128_207);
        expect(123_456_789, 15_122_687);
        expect(1_000_000_000, 119_919_937);
        expect(12_345_678_987_654_321L, 1_410_755_450_940_085L);
        expect(717_368_321_110_468_608L, 81_652_331_806_189_230L);
        expect(724_686_190_928_347_136L, 82_486_273_240_170_550L);
        expect(MAX - 1, 113_502_443_819_651_914L);
        expect(MAX, 113_502_443_819_651_915L);

        for (int n = 1; n <= 1_200; n++) check(n);
        Random random = new Random(370);
        for (int t = 0; t < 60; t++) check(1 + random.nextInt(SMALL));
        for (int t = 0; t < 8; t++) check(1 + random.nextInt(20_000_000));
        for (int t = 0; t < 5; t++) check(1 + random.nextInt(1_000_000_000));
        for (int t = 0; t < 1_500; t++) {
            check(1 + Math.floorMod(random.nextLong(), MAX) / (1L << random.nextInt(45)));
        }
        long power = 1;
        for (int places = 1; places <= 18; places++) {
            power *= 10;
            check(power - 1);
            check(power);
            if (power < MAX) check(power + 1);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
