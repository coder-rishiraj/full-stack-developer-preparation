import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the List of Sums page (run by `npm run problems:verify`).
 * Several lists can be right, so the test adds up all pairs of the printed list and compares the sorted sums.
 * All lists with values up to 6 and n = 3 to 5 are tested, and the sums are given in random order.
 * Slow rungs: the program that tries all lists (method "choose") gets only n = 3 and 4 with values up to 5 and a few
 * short lists. The program that counts the first value up from 1 (method "countUp") gets values up to 300, or lists whose
 * smallest value is small. All others also get values up to 10^9 with n = 100.
 */
class Tests {
    static int cases = 0;
    static final Random random = new Random(2414);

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

    static void guard(int... a) {
        if (a.length < 3 || a.length > 100) throw new IllegalStateException("bad n");
        for (int v : a) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value " + v);
    }

    static void expectBad(int... a) {
        try {
            guard(a);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted " + Arrays.toString(a));
    }

    static long[] sums(long[] a) {
        long[] b = new long[a.length * (a.length - 1) / 2];
        int size = 0;
        for (int i = 0; i < a.length; i++) for (int j = i + 1; j < a.length; j++) b[size++] = a[i] + a[j];
        return b;
    }

    static void check(int... a) throws Exception {
        guard(a);
        long[] b = sums(Arrays.stream(a).asLongStream().toArray());
        for (int i = b.length - 1; i > 0; i--) {            // give the sums in random order
            int j = random.nextInt(i + 1);
            long t = b[i];
            b[i] = b[j];
            b[j] = t;
        }
        StringBuilder input = new StringBuilder().append(a.length).append('\n');
        for (long v : b) input.append(v).append(' ');
        String[] out = run(input.append('\n').toString()).trim().split("\\s+");
        cases++;
        String name = a.length <= 12 ? Arrays.toString(a) : "n = " + a.length;
        if (out.length != a.length) throw new AssertionError(name + ": " + out.length + " values");
        long[] found = new long[a.length];
        for (int i = 0; i < a.length; i++) {
            found[i] = Long.parseLong(out[i]);
            if (found[i] < 1) throw new AssertionError(name + ": the value " + found[i] + " is not positive");
        }
        long[] got = sums(found);
        Arrays.sort(got);
        Arrays.sort(b);
        if (!Arrays.equals(got, b)) throw new AssertionError(name + ": wrong sums for " + Arrays.toString(found));
    }

    static void all(int[] a, int k, int from, int max) throws Exception {
        if (k == a.length) {
            check(a);
            return;
        }
        for (int v = from; v <= max; v++) {
            a[k] = v;
            all(a, k + 1, v, max);
        }
    }

    public static void main(String[] args) throws Exception {
        boolean lists = false, slow = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("choose")) lists = true;
            if (m.getName().equals("countUp")) slow = true;
        }
        expectBad(1, 2);
        expectBad(1, 2, 0);
        expectBad(1, 2, 1_000_000_001);

        check(1, 3, 3, 3);                                  // the official example
        check(1, 4, 5, 6);                                  // the dry run
        check(1, 1, 1);
        check(2, 4, 5);
        check(1, 2, 3, 4);
        check(1, 1, 1, 7);
        check(4, 4, 4, 4, 4);
        check(1, 1, 2, 5, 5);
        for (int n = 3; n <= (lists ? 4 : 5); n++) all(new int[n], 0, 1, lists ? 5 : 6);
        if (!lists) {
            all(new int[6], 0, 1, 4);
            all(new int[8], 0, 1, 3);
            for (int round = 0; round < 300; round++) {
                int n = 3 + random.nextInt(round % 10 == 0 ? 98 : 10), max = 1 + random.nextInt(300);
                int[] a = new int[n];
                for (int i = 0; i < n; i++) a[i] = 1 + random.nextInt(max);
                check(a);
            }
            int[] steps = new int[100], same = new int[100], powers = new int[30];
            for (int i = 0; i < 100; i++) steps[i] = i + 1;
            Arrays.fill(same, 1);
            for (int i = 0; i < 30; i++) powers[i] = i == 29 ? 1 : 1 << i;
            check(steps);
            check(same);
            check(powers);
            if (!slow) {
                int max = 1_000_000_000;
                check(max, max, max);
                check(max - 2, max - 1, max);
                check(1, 1, max);
                int[] top = new int[100];
                for (int i = 0; i < 100; i++) top[i] = max - i;
                check(top);
                Arrays.fill(top, max);
                check(top);
                for (int round = 0; round < 40; round++) {
                    int n = round % 4 == 0 ? 100 : 3 + random.nextInt(60);
                    int[] a = new int[n];
                    for (int i = 0; i < n; i++) a[i] = round % 3 == 0 ? max - random.nextInt(200) : 1 + random.nextInt(max);
                    check(a);
                }
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
