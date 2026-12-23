import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Cyclic Array page (run by `npm run problems:verify`).
 * Small arrays are compared with a brute force that tries every set of cuts. Large arrays are built from
 * parts whose sum is exactly k and then rotated: the total is p * k, so no division can have fewer than
 * p parts, and p is the answer.
 * Slow rung: trying every start in full (method "partsFrom") takes n * n steps, so it skips n > 5,000.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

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

    /** The guard: a legal array, and a division exists. */
    static void legal(long[] x, long k) {
        if (x.length < 1 || x.length > 200_000) throw new IllegalStateException("bad n");
        if (k < 1 || k > 1_000_000_000_000_000_000L) throw new IllegalStateException("bad k");
        for (long v : x) {
            if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value");
            if (v > k) throw new IllegalStateException("no division exists");
        }
    }

    static void check(long[] x, long k, long expected) throws Exception {
        legal(x, k);
        if (slow && x.length > 5_000) return;
        StringBuilder s = new StringBuilder().append(x.length).append(' ').append(k).append('\n');
        for (int i = 0; i < x.length; i++) s.append(x[i]).append(i + 1 < x.length ? ' ' : '\n');
        String got = run(s.toString());
        if (!got.equals(Long.toString(expected))) {
            String text = s.length() > 200 ? s.substring(0, 200) + "..." : s.toString();
            throw new AssertionError(text + "expected " + expected + " but got " + got);
        }
        cases++;
    }

    static void refuse(long[] x, long k) throws Exception {
        try {
            check(x, k, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** Tries every set of cuts. Bit i means: a part starts at position i. */
    static int brute(long[] x, long k) {
        int n = x.length;
        if (Arrays.stream(x).sum() <= k) return 1;
        int best = n;
        for (int cuts = 1; cuts < 1 << n; cuts++) {
            if (Integer.bitCount(cuts) >= best) continue;
            int first = Integer.numberOfTrailingZeros(cuts);
            long sum = 0;
            boolean fits = true;
            for (int step = 0; step < n && fits; step++) {
                int i = (first + step) % n;
                if ((cuts >> i & 1) == 1) sum = 0;
                sum += x[i];
                fits = sum <= k;
            }
            if (fits) best = Integer.bitCount(cuts);
        }
        return best;
    }

    static void example(String input, int expected) throws Exception {
        StringTokenizer st = new StringTokenizer(input);
        long[] x = new long[Integer.parseInt(st.nextToken())];
        long k = Long.parseLong(st.nextToken());
        for (int i = 0; i < x.length; i++) x[i] = Long.parseLong(st.nextToken());
        if (st.hasMoreTokens()) throw new IllegalStateException("the input is too long");
        legal(x, k);
        if (brute(x, k) != expected) throw new IllegalStateException("bad expected value: " + input);
        check(x, k, expected);
    }

    /** Parts with sum exactly k and up to maxLen elements, rotated by a random amount. */
    static void planted(int n, int maxLen, long k, Random random) throws Exception {
        long[] x = new long[n];
        int parts = 0;
        for (int i = 0; i < n; parts++) {
            int len = Math.min(n - i, 1 + random.nextInt(maxLen));
            long left = k;
            for (int j = len; j >= 1; j--) {                // keep enough, and not too much, for the rest
                long low = Math.max(1, left - (j - 1) * 1_000_000_000L), high = Math.min(1_000_000_000L, left - (j - 1));
                long v = j == 1 ? left : low + (long) (random.nextDouble() * Math.min(high - low + 1, 2 * (left / j)));
                v = Math.min(high, Math.max(low, v));
                x[i++] = v;
                left -= v;
            }
        }
        int turn = random.nextInt(n);
        long[] y = new long[n];
        for (int i = 0; i < n; i++) y[(i + turn) % n] = x[i];
        check(y, k, parts);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("partsFrom")) slow = true;
        refuse(new long[] {3, 6}, 5);                       // 6 fits into no part
        refuse(new long[] {0, 1}, 5);
        refuse(new long[0], 5);
        refuse(new long[] {1}, 1_000_000_000_000_000_001L);

        example("8 5\n2 2 2 1 3 1 2 1\n", 3);               // the CSES example and all dry runs
        example("3 5\n2 5 3\n", 2);                         // only a division across the end is best
        example("3 10\n3 2 9\n", 2);
        example("4 10\n5 2 7 4\n", 2);
        example("4 6\n5 1 2 4\n", 2);
        example("3 10\n4 8 8\n", 3);                        // more than total / k
        example("5 10\n2 5 5 3 5\n", 2);
        example("1 1\n1\n", 1);
        example("1 7\n7\n", 1);
        example("4 10\n1 2 3 4\n", 1);                      // everything fits exactly
        example("4 9\n1 2 3 4\n", 2);                       // one less
        example("4 1000000000000000000\n1 2 3 4\n", 1);
        example("6 1\n1 1 1 1 1 1\n", 6);
        // Official CSES tests
        example("10 1\n1 1 1 1 1 1 1 1 1 1\n", 10);
        example("10 10\n2 4 1 5 5 3 2 5 2 1\n", 3);
        example("10 1000\n5 1 8 9 4 4 1 7 8 8\n", 1);
        example("10 1000000000\n8 10 3 4 2 2 2 9 5 2\n", 1);
        example("1 21\n20\n", 1);
        example("5 4\n1 2 2 1 2\n", 2);
        example("9 35\n2 17 30 35 14 21 22 6 12\n", 5);
        example("6 44\n20 19 22 5 16 4\n", 2);
        example("7 50\n3 17 4 9 24 25 2\n", 2);
        example("10 39\n9 7 7 8 4 11 11 8 1 9\n", 2);
        example("8 193\n15 41 6 40 46 1 36 43\n", 2);
        example("7 188\n59 129 50 182 45 81 64\n", 4);

        Random random = new Random(1191);
        for (int t = 0; t < 3_000; t++) {
            long[] x = new long[1 + random.nextInt(10)];
            int limit = new int[] {2, 5, 20, 1_000_000_000}[t % 4];
            long max = 0;
            for (int i = 0; i < x.length; i++) max = Math.max(max, x[i] = 1 + random.nextInt(limit));
            long k = max + (long) (random.nextDouble() * 3 * max);
            check(x, k, brute(x, k));
        }
        for (int t = 0; t < 200; t++) planted(1 + random.nextInt(300), 1 + random.nextInt(30), 1_000, random);
        planted(5_000, 40, 100_000, random);

        int n = 200_000;
        long[] ones = new long[n], huge = new long[n], mixed = new long[n];
        Arrays.fill(ones, 1);
        Arrays.fill(huge, 1_000_000_000L);
        check(ones, 1, n);
        check(ones, 2, n / 2);
        check(ones, 3, 66_667);
        check(ones, 199_999, 2);
        check(ones, 200_000, 1);
        check(huge, 1_000_000_000L, n);
        check(huge, 199_999_999_999_999L, 2);               // one less than the total
        check(huge, 200_000_000_000_000L, 1);
        check(huge, 1_000_000_000_000_000_000L, 1);
        for (int i = 0; i < n; i++) mixed[i] = i % 2 == 0 ? 1 : 1_000_000_000L;
        check(mixed, 1_000_000_000L, n);                    // no two neighbours fit together
        check(mixed, 1_000_000_001L, n / 2);
        planted(n, 1, 1_000_000_000L, random);
        planted(n, 5, 1_000_000_000L, random);
        planted(n, 700, 1_000_000_000L, random);
        planted(n, 90_000, 1_000_000_000L, random);
        System.out.println("PASS " + cases + " cases");
    }
}
