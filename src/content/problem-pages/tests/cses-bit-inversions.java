import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Bit Inversions page (run by `npm run problems:verify`).
 * Small cases are compared with a loop that starts at every place and walks as long as the bits are equal. Large
 * ones are compared with the runs of blocks of 512 bits: only the changed block is read again.
 * Slow rung: the program that reads the whole string after each change (method "scan") only gets inputs with
 * n * m of at most 100 million. All others get every input, also n = m = 200,000.
 */
class Tests {
    static int cases = 0;
    static long mostSteps = Long.MAX_VALUE;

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
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("answer " + (i + 1) + ": expected " + want[i] + " but got " + got[i]
                        + (input.length() < 500 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    static long[] plain(String text, int[] changes) {
        int n = text.length();
        boolean[] one = new boolean[n];
        for (int i = 0; i < n; i++) one[i] = text.charAt(i) == '1';
        long[] answers = new long[changes.length];
        for (int k = 0; k < changes.length; k++) {
            one[changes[k] - 1] = !one[changes[k] - 1];
            for (int a = 0; a < n; a++) {
                int b = a;
                while (b < n && one[b] == one[a]) b++;
                if (b - a > answers[k]) answers[k] = b - a;
            }
        }
        return answers;
    }

    /** The runs of one block: the first one, the last one, the longest one, and how many there are. */
    static int[] runs(boolean[] one, int b) {
        int from = 512 * b, to = Math.min(one.length, from + 512), first = 0, longest = 0, count = 0, begin = from;
        for (int i = from + 1; i <= to; i++) {
            if (i < to && one[i] == one[begin]) continue;
            if (count++ == 0) first = i - begin;
            longest = Math.max(longest, i - begin);
            if (i < to) begin = i;
        }
        return new int[] {first, to - begin, longest, count};
    }

    static long[] blocks(String text, int[] changes) {
        int n = text.length();
        boolean[] one = new boolean[n];
        for (int i = 0; i < n; i++) one[i] = text.charAt(i) == '1';
        int[][] block = new int[(n + 511) / 512][];
        for (int b = 0; b < block.length; b++) block[b] = runs(one, b);
        long[] answers = new long[changes.length];
        for (int k = 0; k < changes.length; k++) {
            int place = changes[k] - 1;
            one[place] = !one[place];
            block[place / 512] = runs(one, place / 512);
            int open = 0, best = 0;
            for (int b = 0; b < block.length; b++) {
                if (b > 0 && one[512 * b] != one[512 * b - 1]) open = 0;
                best = Math.max(best, Math.max(block[b][2], open + block[b][0]));
                open = block[b][3] == 1 ? open + block[b][0] : block[b][1];
            }
            answers[k] = best;
        }
        return answers;
    }

    static void check(String bits, int[] changes) throws Exception {
        int n = bits.length(), m = changes.length;
        if (n < 1 || n > 200_000 || m < 1 || m > 200_000) throw new IllegalStateException("bad size: " + n + " " + m);
        if (!bits.matches("[01]*+")) throw new IllegalStateException("not a bit string");
        StringBuilder in = new StringBuilder(bits).append('\n').append(m).append('\n');
        for (int x : changes) {
            if (x < 1 || x > n) throw new IllegalStateException("bad change: " + x);
            in.append(x).append(' ');
        }
        in.append('\n');
        if ((long) n * m > mostSteps) return;
        long[] want = blocks(bits, changes);
        if (n <= 300 && !Arrays.equals(want, plain(bits, changes))) throw new IllegalStateException("the reference is wrong");
        compare(in.toString(), want);
    }

    static void check(String bits, int[] changes, long... expected) throws Exception {
        if (!Arrays.equals(plain(bits, changes), expected)) throw new IllegalStateException("bad expected values");
        check(bits, changes);
    }

    static void refuse(String bits, int... changes) throws Exception {
        try {
            check(bits, changes);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** A string in which each bit differs from the one before with the given chance (in percent). */
    static String bits(Random random, int n, int percent) {
        char[] c = new char[n];
        c[0] = random.nextBoolean() ? '1' : '0';
        for (int i = 1; i < n; i++) c[i] = random.nextInt(100) < percent ? (char) (c[i - 1] ^ 1) : c[i - 1];
        return new String(c);
    }

    static int[] places(Random random, int n, int m) {
        int[] x = new int[m];
        for (int i = 0; i < m; i++) x[i] = 1 + random.nextInt(n);
        return x;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("scan")) mostSteps = 100_000_000;
        }
        refuse("01", 3);
        refuse("01", 0);
        refuse("012", 1);
        refuse("", 1);
        refuse("01");

        // Examples, dry runs and edge cases of the page
        check("001011", new int[] {3, 2, 5}, 4, 2, 3);
        check("00110111", new int[] {5, 4, 5, 1}, 6, 4, 3, 3);
        check("0", new int[] {1, 1}, 1, 1);
        check("0101", new int[] {2, 3}, 3, 2);
        check("11111", new int[] {1, 5, 3, 3}, 4, 3, 1, 3);
        check("00000", new int[] {3, 3}, 2, 5);
        check("000", new int[] {1, 2, 3}, 2, 2, 3);
        check("1111011", new int[] {5, 5}, 7, 4);

        // Every string up to length 9 with a change at every place, then a second change
        Random random = new Random(1188);
        for (int n = 1; n <= 9; n++) {
            for (int mask = 0; mask < 1 << n; mask++) {
                char[] c = new char[n];
                for (int i = 0; i < n; i++) c[i] = (mask >> i & 1) == 1 ? '1' : '0';
                int[] x = new int[2 * n];
                for (int i = 0; i < n; i++) x[i] = x[2 * n - 1 - i] = i + 1;
                check(new String(c), x);
            }
        }
        for (int n = 10; n <= 300; n += 7) {
            for (int percent : new int[] {2, 20, 50, 95}) check(bits(random, n, percent), places(random, n, 100));
        }
        // Medium inputs that every program can finish
        for (int n : new int[] {1000, 1023, 1024, 1025}) check(bits(random, n, 5), places(random, n, 5000));
        // Largest inputs: one long run, alternating bits, random bits, from all 0 to all 1
        int n = 200_000;
        check("0".repeat(n), places(random, n, n));
        check("01".repeat(n / 2), places(random, n, n));
        check(bits(random, 131_072, 50), places(random, 131_072, n));
        int[] all = new int[n];
        for (int i = 0; i < n; i++) all[i] = i + 1;
        check("0".repeat(n), all);
        System.out.println("PASS " + cases + " cases");
    }
}
