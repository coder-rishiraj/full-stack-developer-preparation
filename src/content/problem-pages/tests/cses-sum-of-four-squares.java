import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Sum of Four Squares page (run by `npm run problems:verify`).
 * Many answers are correct, so nothing is compared with a fixed text: the output must have four non-negative
 * numbers per test, and their squares, added up as long values, must give n. This judge is tested itself first.
 * Slow rung: the program with four loops (method "tryAll") only gets tests with n up to 2,000. The program with
 * three loops gets everything, also 7,340,032, which costs it 583 million steps (about half a second).
 */
class Tests {
    static int cases = 0;
    static boolean fourLoops;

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

    /** Returns null if the output is right, and otherwise what is wrong. */
    static String judge(int[] numbers, String printed) {
        String[] got = printed.trim().split("\\s+");
        if (got.length != 4 * numbers.length) return "expected " + 4 * numbers.length + " numbers, got " + got.length;
        for (int k = 0; k < numbers.length; k++) {
            long sum = 0;
            for (int i = 0; i < 4; i++) {
                long x = Long.parseLong(got[4 * k + i]);
                if (x < 0 || x > 10_000) return "test " + (k + 1) + ": bad number " + x;
                sum += x * x;
            }
            if (sum != numbers[k]) return "test " + (k + 1) + ": the squares give " + sum + ", not " + numbers[k];
        }
        return null;
    }

    static void check(int... numbers) throws Exception {
        if (numbers.length < 1 || numbers.length > 1000) throw new IllegalStateException("bad number of tests");
        long total = 0;
        int max = 0;
        StringBuilder in = new StringBuilder().append(numbers.length).append('\n');
        for (int n : numbers) {
            if (n < 0) throw new IllegalStateException("negative number: " + n);
            total += n;
            max = Math.max(max, n);
            in.append(n).append('\n');
        }
        if (total > 10_000_000) throw new IllegalStateException("the sum is too large: " + total);
        if (fourLoops && max > 2000) return;
        String wrong = judge(numbers, run(in.toString()));
        if (wrong != null) throw new AssertionError(wrong + (in.length() < 300 ? " for\n" + in : ""));
        cases++;
    }

    static void refuse(int... numbers) throws Exception {
        try {
            check(numbers);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] repeat(int times, int n) {
        int[] numbers = new int[times];
        java.util.Arrays.fill(numbers, n);
        return numbers;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) fourLoops |= m.getName().equals("tryAll");
        refuse();
        refuse(-1);
        refuse(10_000_000, 1);
        refuse(new int[1001]);
        if (judge(new int[] {5}, "2 1 0 0") != null || judge(new int[] {5}, "1 1 1 1") == null
                || judge(new int[] {5}, "2 1 0") == null || judge(new int[] {5}, "2 -1 0 0") == null) {
            throw new IllegalStateException("the judge is wrong");
        }

        // Examples, dry runs and edge cases of the page
        check(5, 30, 322_266);
        check(5, 30);
        check(7, 28, 0);
        check(7);
        check(28);
        check(30);
        check(0);
        check(1);
        check(12);
        check(0, 10, 0);
        check(23, 32, 43, 48, 56);
        check(1792);
        // All numbers up to 2000
        for (int from = 0; from <= 2000; from += 100) {
            int[] numbers = new int[100];
            for (int i = 0; i < 100; i++) numbers[i] = Math.min(2000, from + i);
            check(numbers);
        }
        // The largest inputs: one large number, many equal ones, hard forms
        check(10_000_000);
        check(9_999_991);
        check(7_340_032);
        check(6_291_456);
        check(5_687_803);
        check(repeat(1000, 10_000));
        check(repeat(1000, 7168));
        check(repeat(1000, 0));
        for (int n = 1; n <= 9_000_000; n *= 2) check(n);
        for (int odd : new int[] {3, 5, 6, 7, 11, 15, 23}) for (int n = odd; n <= 10_000_000; n *= 4) check(n);

        Random random = new Random(3355);
        for (int round = 0; round < 12; round++) {
            int[] numbers = new int[1000];
            for (int i = 0; i < numbers.length; i++) numbers[i] = random.nextInt(round % 2 == 0 ? 10_000 : 2_001);
            check(numbers);
        }
        for (int round = 0; round < 10; round++) check(random.nextInt(10_000_001));
        System.out.println("PASS " + cases + " cases");
    }
}
