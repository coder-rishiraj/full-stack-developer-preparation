import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Apples and Bananas page (run by `npm run problems:verify`).
 * If there are at most 4 million pairs, the expected answer comes from looking at every pair. Larger answers are
 * checked without computing them: the output is read as a polynomial, and its value at three random places modulo
 * 1,000,000,007 must be the product of the values of the two inputs. The sum of the output must be n * m.
 * Slow rungs: the method "tryAllPairs" only gets inputs with at most 100 million pairs, "multiplyDirectly" only
 * inputs with (weights with an apple) * k of at most 100 million, "karatsuba" only k up to 70,000.
 * All others also get k = n = m = 200,000.
 */
class Tests {
    static final long P = 1_000_000_007;
    static int cases = 0;
    static String slow = "";
    static final Random random = new Random(2111);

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

    static long[] everyPair(int k, int[] a, int[] b) {
        long[] ways = new long[2 * k - 1];
        for (int x : a) for (int y : b) ways[x + y - 2]++;
        return ways;
    }

    /** The value of the polynomial with these coefficients, by Horner's rule. */
    static long value(long[] coefficients, long x) {
        long v = 0;
        for (int i = coefficients.length - 1; i >= 0; i--) v = (v * x + coefficients[i]) % P;
        return v;
    }

    static long[] counts(int k, int[] weights) {
        long[] c = new long[k];
        for (int w : weights) c[w - 1]++;
        return c;
    }

    static boolean tooSlow(int k, int[] a, int[] b) {
        long used = 0;
        for (long c : counts(k, a)) if (c > 0) used++;
        return switch (slow) {
            case "tryAllPairs" -> (long) a.length * b.length > 100_000_000;
            case "multiplyDirectly" -> used * k > 100_000_000;
            case "karatsuba" -> k > 70_000;
            default -> false;
        };
    }

    static void check(int k, int[] a, int[] b) throws Exception {
        int n = a.length, m = b.length;
        if (k < 1 || k > 200_000 || n < 1 || n > 200_000 || m < 1 || m > 200_000) throw new IllegalStateException("bad size");
        for (int w : a) if (w < 1 || w > k) throw new IllegalStateException("bad weight: " + w);
        for (int w : b) if (w < 1 || w > k) throw new IllegalStateException("bad weight: " + w);
        if (tooSlow(k, a, b)) return;

        StringBuilder in = new StringBuilder().append(k).append(' ').append(n).append(' ').append(m).append('\n');
        for (int w : a) in.append(w).append(' ');
        in.append('\n');
        for (int w : b) in.append(w).append(' ');
        in.append('\n');
        String[] parts = run(in.toString()).trim().split("\\s+");
        if (parts.length != 2 * k - 1) throw new AssertionError("expected " + (2 * k - 1) + " numbers, got " + parts.length);
        long[] got = new long[parts.length];
        long sum = 0;
        for (int s = 0; s < got.length; s++) {
            got[s] = Long.parseLong(parts[s]);
            if (got[s] < 0) throw new AssertionError("negative number for weight " + (s + 2));
            sum += got[s];
        }
        if (sum != (long) n * m) throw new AssertionError("the sum is " + sum + ", but there are " + (long) n * m + " pairs");
        if ((long) n * m <= 4_000_000) {
            long[] want = everyPair(k, a, b);
            if (!Arrays.equals(want, got)) {
                throw new AssertionError("wrong answer" + (in.length() < 300 ? " for\n" + in + Arrays.toString(got) : ""));
            }
        }
        long[] ca = counts(k, a), cb = counts(k, b);
        for (int round = 0; round < 3; round++) {
            long x = 2 + random.nextInt(1_000_000_000);
            if (value(got, x) != value(ca, x) * value(cb, x) % P) throw new AssertionError("wrong product for k = " + k);
        }
        cases++;
    }

    static void check(int k, int[] a, int[] b, long... expected) throws Exception {
        if (!Arrays.equals(everyPair(k, a, b), expected)) throw new IllegalStateException("bad expected values");
        check(k, a, b);
    }

    static void refuse(int k, int[] a, int[] b) throws Exception {
        try {
            check(k, a, b);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] weights(int count, int from, int to) {
        int[] w = new int[count];
        for (int i = 0; i < count; i++) w[i] = from + random.nextInt(to - from + 1);
        return w;
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            String name = method.getName();
            if (name.equals("tryAllPairs") || name.equals("multiplyDirectly") || name.equals("karatsuba")) slow = name;
        }
        refuse(0, new int[] {1}, new int[] {1});
        refuse(2, new int[] {3}, new int[] {1});
        refuse(2, new int[] {1}, new int[] {0});
        refuse(2, new int[0], new int[] {1});
        refuse(200_001, new int[] {1}, new int[] {1});

        // Examples, dry runs and edge cases of the page
        check(5, new int[] {5, 2, 5}, new int[] {4, 3, 2, 3}, 0, 0, 1, 2, 1, 2, 4, 2, 0);
        check(2, new int[] {2, 1, 2}, new int[] {1, 2, 2, 1, 2, 1, 2}, 3, 10, 8);
        check(1, new int[] {1, 1, 1}, new int[] {1, 1}, 6);
        check(1, new int[] {1}, new int[] {1}, 1);
        check(4, new int[] {4}, new int[] {1}, 0, 0, 0, 1, 0, 0, 0);
        check(3, new int[] {3, 3}, new int[] {3, 3, 3}, 0, 0, 0, 0, 6);
        check(3, new int[] {1, 1}, new int[] {1, 1, 1}, 6, 0, 0, 0, 0);

        // Random small inputs, also sizes around powers of two
        for (int round = 0; round < 400; round++) {
            int k = 1 + random.nextInt(round < 200 ? 9 : 70);
            check(k, weights(1 + random.nextInt(30), 1, k), weights(1 + random.nextInt(30), 1, k));
        }
        for (int k : new int[] {63, 64, 65, 127, 128, 129, 255, 256, 257, 1000, 1024, 1025}) {
            check(k, weights(1500, 1, k), weights(2000, 1, k));
        }
        // Counts above the primes used on the page and above the range of int
        int[] same = new int[40_000];
        Arrays.fill(same, 1);
        check(2, same, same);
        check(3, weights(100_000, 1, 3), weights(100_000, 1, 3));
        check(10_000, weights(10_000, 1, 10_000), weights(10_000, 1, 10_000));
        check(65_536, weights(1000, 1, 65_536), weights(200_000, 1, 65_536));
        // The largest sizes
        int max = 200_000;
        check(max, weights(max, 1, max), weights(max, 1, max));
        check(131_072, weights(max, 1, 131_072), weights(max, 1, 131_072));
        check(131_073, weights(max, 1, 131_073), weights(max, 1, 131_073));
        int[] top = new int[max];
        Arrays.fill(top, max);
        check(max, top, top);                               // one answer of 40,000,000,000
        check(max, weights(max, max - 1, max), weights(max, 1, 2));
        System.out.println("PASS " + cases + " cases");
    }
}
