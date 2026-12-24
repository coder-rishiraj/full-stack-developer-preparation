import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Writing Numbers page (run by `npm run problems:verify`).
 * For small n the answers come from a reference that writes the numbers as text and counts all ten characters.
 * For large n an answer x is judged by counting the digits of 1..x and 1..x + 1 with BigInteger, digit by digit
 * from the left (a different method than the one on the page): x must fit for every key, and x + 1 must not.
 * Slow rung: the program that presses every key (method "typeAll") only gets n up to 2,000,000.
 */
class Tests {
    static int cases = 0;
    static long mostN = Long.MAX_VALUE;
    static final long MAX = 1_000_000_000_000_000_000L;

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

    /** The largest number of presses that any key needs for 1..x. */
    static BigInteger mostPresses(long x) {
        String text = "" + x;
        BigInteger[] sum = new BigInteger[10];
        for (int d = 0; d < 10; d++) sum[d] = BigInteger.ZERO;
        // Numbers with fewer digits than x: the first digit is 1..9, the others are free.
        for (int length = 1; length < text.length(); length++) {
            for (int first = 1; first <= 9; first++) block(sum, new int[10], first, length - 1);
        }
        // Numbers with as many digits: equal to x up to some place, then smaller.
        int[] fixed = new int[10];
        for (int i = 0; i < text.length(); i++) {
            int digit = text.charAt(i) - '0';
            for (int d = i == 0 ? 1 : 0; d < digit; d++) block(sum, fixed, d, text.length() - 1 - i);
            fixed[digit]++;
        }
        BigInteger most = BigInteger.ZERO;
        for (int d = 0; d < 10; d++) most = most.max(sum[d].add(BigInteger.valueOf(fixed[d])));
        return most;
    }

    /** Adds all numbers with the given fixed digits, one more digit, and `free` digits of any kind. */
    static void block(BigInteger[] sum, int[] fixed, int more, int free) {
        BigInteger count = BigInteger.TEN.pow(free);
        for (int d = 0; d < 10; d++) {
            int front = fixed[d] + (d == more ? 1 : 0);
            sum[d] = sum[d].add(count.multiply(BigInteger.valueOf(front)));
            if (free > 0) sum[d] = sum[d].add(BigInteger.TEN.pow(free - 1).multiply(BigInteger.valueOf(free)));
        }
    }

    static void check(long n) throws Exception {
        if (n < 1 || n > MAX) throw new IllegalStateException("n is not allowed: " + n);
        if (n > mostN) return;
        long x = Long.parseLong(run(n + "\n").trim());
        BigInteger limit = BigInteger.valueOf(n);
        if (x < 1 || mostPresses(x).compareTo(limit) > 0) throw new AssertionError("n = " + n + ": " + x + " needs too many presses");
        if (mostPresses(x + 1).compareTo(limit) <= 0) throw new AssertionError("n = " + n + ": " + x + " is not the last number");
        cases++;
    }

    static void check(long n, long expected) throws Exception {
        if (mostPresses(expected).compareTo(BigInteger.valueOf(n)) > 0
                || mostPresses(expected + 1).compareTo(BigInteger.valueOf(n)) <= 0) throw new IllegalStateException("bad expected value");
        check(n);
    }

    static void refuse(long n) throws Exception {
        try {
            check(n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid n was accepted: " + n);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("typeAll")) mostN = 2_000_000;
        refuse(0);
        refuse(-5);
        refuse(MAX + 1);

        // The reference itself against numbers written as text; the answers for all small n
        int[] used = new int[10];
        int most = 0;
        for (int x = 1, n = 1; n <= 1500; x++) {
            for (char c : ("" + x).toCharArray()) most = Math.max(most, ++used[c - '0']);
            if (!mostPresses(x).equals(BigInteger.valueOf(most))) throw new IllegalStateException("the reference is wrong at " + x);
            for (; n < most && n <= 1500; n++) check(n, x - 1);
        }
        // Examples and edge cases of the page
        check(5, 12);
        check(1, 9);
        check(2, 10);
        check(3, 10);
        check(20, 99);
        check(21, 100);
        check(19, 90);
        check(199_981);
        check(MAX);
        // Official CSES tests with large n
        check(94_890_823_191_271_942L, 52_561_721_422_388_200L);
        check(127_452_219_003_395_933L, 72_962_648_875_589_630L);

        // Around the values where all numbers with k digits fit: k * 10^(k - 1) presses
        long power = 1;
        for (int k = 1; k <= 17; k++, power *= 10) {
            for (long n = Math.max(1, k * power - 2); n <= k * power + 2; n++) check(n);
            for (int more = 1; more <= 9; more++) check(Math.min(MAX, k * power + more * power / 3));
        }
        Random random = new Random(1086);
        for (int i = 0; i < 3000; i++) {
            long top = 1;
            for (int k = random.nextInt(19); k > 0; k--) top *= 10;
            check(Math.min(MAX, 1 + Math.floorMod(random.nextLong(), top)));
        }
        for (long n = MAX - 50; n <= MAX; n++) check(n);
        check(2_000_000);
        System.out.println("PASS " + cases + " cases");
    }
}
