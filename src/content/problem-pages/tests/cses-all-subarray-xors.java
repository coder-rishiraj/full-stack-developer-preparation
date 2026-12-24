import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the All Subarray Xors page (run by `npm run problems:verify`).
 * Small cases are compared with a plain loop over all subarrays. For large ones the reference takes each possible
 * value z and searches for a prefix xor p so that p ^ z is a prefix xor too; it stops at the first one it finds.
 * Slow rungs: the program that looks at all subarrays (method "extendEachStart") and the one that looks at all pairs of
 * different prefix xors (method "pairUp") get inputs up to n = 10,000. All others get every input, also n = 200,000.
 */
class Tests {
    static int cases = 0;
    static int largest = 200_000;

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
        if (x.length < 1 || x.length > 200_000) throw new IllegalStateException("bad size: " + x.length);
        for (int v : x) if (v < 0 || v > 1_000_000) throw new IllegalStateException("bad value: " + v);
    }

    static long[] pack(boolean[] seen) {
        long[] out = new long[seen.length + 1];
        int size = 1;
        for (int v = 0; v < seen.length; v++) if (seen[v]) out[size++] = v;
        out[0] = size - 1;
        return Arrays.copyOf(out, size);
    }

    static long[] plain(int[] x) {
        boolean[] seen = new boolean[1 << 20];
        for (int end = 0; end < x.length; end++) {
            int xor = 0;
            for (int i = end; i >= 0; i--) seen[xor ^= x[i]] = true;
        }
        return pack(seen);
    }

    static long[] reference(int[] x) {
        boolean[] in = new boolean[1 << 20], seen = new boolean[1 << 20];
        int[] list = new int[x.length + 1];
        int size = 1, p = 0, all = 0;
        in[0] = true;
        for (int v : x) {
            p ^= v;
            all |= p;
            if (in[p]) seen[0] = true;
            else list[size++] = p;
            in[p] = true;
        }
        for (int z = 1; z < seen.length; z++) {
            if ((z & ~all) != 0) continue;                  // a bit that no prefix has
            for (int i = 0; i < size && !seen[z]; i++) seen[z] = in[list[i] ^ z];
        }
        return pack(seen);
    }

    static void check(int[] x) throws Exception {
        validate(x);
        if (x.length > largest) return;
        long[] want = reference(x);
        if (x.length <= 100 && !Arrays.equals(want, plain(x))) throw new IllegalStateException("the reference is wrong");
        compare(text("" + x.length, x), want);
    }

    static void expect(int[] x, long... want) throws Exception {
        if (!Arrays.equals(want, plain(x))) throw new IllegalStateException("bad expected values");
        check(x);
    }

    static void refuse(int... x) throws Exception {
        try {
            check(x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("extendEachStart") || m.getName().equals("pairUp")) largest = 10_000;
        }
        refuse();
        refuse(-1);
        refuse(1_000_001);
        refuse(new int[200_001]);

        // Examples, dry runs and edge cases of the page
        expect(new int[] {5, 1, 5, 9}, 7, 1, 4, 5, 8, 9, 12, 13);
        expect(new int[] {2, 3}, 3, 1, 2, 3);
        expect(new int[] {2, 2}, 2, 0, 2);
        expect(new int[] {7}, 1, 7);
        expect(new int[] {0}, 1, 0);
        expect(new int[] {0, 0, 0}, 1, 0);
        expect(new int[] {4, 0}, 2, 0, 4);
        expect(new int[] {1, 2, 4}, 6, 1, 2, 3, 4, 6, 7);
        expect(new int[] {1_000_000, 48_575}, 3, 48_575, 1_000_000, 1_048_575);

        Random random = new Random(3233);
        for (int round = 0; round < 250; round++) {
            int bits = 1 + random.nextInt(20);
            check(random(random, 1 + random.nextInt(12), Math.min(1_000_000, (1 << bits) - 1)));
        }
        check(random(random, 100, 1_000_000));
        check(random(random, 100, 30));
        check(random(random, 1500, 4000));
        check(random(random, 10_000, 1000));

        int n = 200_000;
        check(random(random, n, 1_000_000));
        check(new int[n]);
        int[] gray = new int[n], sparse = random(random, n, 1023), same = new int[n];
        for (int i = 0; i < n; i++) {
            gray[i] = Integer.lowestOneBit(i + 1);          // the prefix xors are all different
            int spread = 0;
            for (int b = 0; b < 10; b++) spread |= (sparse[i] >> b & 1) << 2 * b;
            sparse[i] = spread;                             // only every second bit is used
            same[i] = 1_000_000;
        }
        check(gray);
        check(sparse);
        check(same);
        System.out.println("PASS " + cases + " cases");
    }
}
