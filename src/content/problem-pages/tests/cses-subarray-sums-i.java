import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Subarray Sums I page (run by `npm run problems:verify`).
 *
 * Expected answers come from two independent references written here: a brute force over every
 * subarray (small inputs) and a count over sorted prefix sums with a two-sided merge (large inputs).
 *
 * The page's slow alternatives are recognised by their method names: `countFromScratch` (O(n^3))
 * gets the large inputs at n = 300, and `countByPrefixPairs` (O(n^2)) at n = 4,000, instead of
 * n = 2 * 10^5. The fast approaches run every large input at n = 2 * 10^5.
 */
class Tests {
    static int cases = 0;
    static final boolean CUBIC = declares("countFromScratch");
    static final boolean QUADRATIC = declares("countByPrefixPairs");
    static final int MAX = 200_000;
    static final int BIG = 1_000_000_000;

    public static void main(String[] args) throws Exception {
        // The references must agree with each other and with hand-counted answers.
        selfCheck();

        // The CSES example and the page's other examples, dry runs and mistakes.
        expect("5 7\n2 4 1 2 7\n", 3);
        expect("4 2\n1 1 1 1\n", 3);
        expect("2 1000000000\n1000000000 1000000000\n", 2);    // the largest window sum, 2 * 10^9

        // The official CSES tests stored with the site (public/tests/cses/cses-subarray-sums-i.json).
        expect(input(filled(100, 1), 50), 51);
        expect(input(filled(100, BIG), BIG), 100);
        expect("100 61\n7 6 4 6 2 9 4 8 10 4 10 3 7 10 2 9 4 1 7 4 5 9 9 7 9 6 5 10 8 4 7 10 5 3 3 1 6 7 6 1 5 7 7"
                + " 7 7 2 3 5 10 8 4 8 7 5 8 6 8 6 7 9 3 10 6 6 8 1 5 8 5 9 9 5 8 8 4 6 6 3 1 2 1 2 9 2 10 9 9 6 5 7 9"
                + " 10 5 8 2 7 4 1 4 7\n", 19);
        expect(input(filled(20, 268_435_456), 536_870_912), 19);
        expect("10 7\n1 1 1 1 1 1 1 1 3 4\n", 4);
        expect("5 1\n10 9 1 1 2\n", 2);

        // Edge cases from section 3.
        expect("1 5\n5\n", 1);                                  // n = 1, equal
        expect("1 5\n3\n", 0);                                  // n = 1, different
        expect("3 2\n5 6 7\n", 0);                              // every value above x
        expect("3 100\n1 2 3\n", 0);                            // total below x
        expect("6 1\n1 1 1 1 1 1\n", 6);                        // all ones, x = 1
        expect("3 1000000000\n1000000000 1000000000 1000000000\n", 3);
        expect("3 6\n1 2 3\n", 1);                              // the whole array
        expect("4 3\n1 2 1 2\n", 3);                            // overlapping matches
        expect("2 1\n1000000000 1\n", 1);

        // Random small inputs against the brute force.
        Random random = new Random(20261222L);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(14);
            int range = t % 3 == 0 ? 3 : t % 3 == 1 ? 20 : BIG;
            int[] a = values(n, range, random);
            long x;
            if (random.nextBoolean()) {                          // a target that some subarray hits
                int i = random.nextInt(n), j = i + random.nextInt(n - i);
                x = 0;
                for (int k = i; k <= j; k++) x += a[k];
                if (x > BIG) x = 1 + random.nextInt(BIG);
            } else {
                x = 1 + random.nextInt((int) Math.min(BIG, 3L * range));
            }
            String input = input(a, x);
            expect(input, bruteForce(a, x));
        }

        // Large inputs: n = 2 * 10^5 for the fast approaches.
        int size = CUBIC ? 300 : QUADRATIC ? 4_000 : MAX;
        int[] ones = new int[size];
        Arrays.fill(ones, 1);
        expect(input(ones, 1), size);                           // every element alone
        expect(input(ones, 100), size - 99);                    // every window of length 100
        int[] tops = new int[size];
        Arrays.fill(tops, BIG);
        expect(input(tops, BIG), size);                         // window sums reach 2 * 10^9
        expect(input(tops, 1), 0);                              // every value above x
        expect(input(ones, BIG), 0);                            // total below x
        for (int t = 0; t < 3; t++) {
            int[] a = values(size, t == 0 ? 10 : t == 1 ? 1000 : BIG, random);
            long x = t == 0 ? 50 : t == 1 ? 25_000 : BIG;
            String input = input(a, x);
            expect(input, reference(a, x));
        }

        // The test inputs themselves must be valid.
        expectInvalid(new int[] {}, 5);
        expectInvalid(new int[] {0}, 5);
        expectInvalid(new int[] {-1}, 5);
        expectInvalid(new int[] {1}, 0);
        expectInvalid(new int[] {1}, BIG + 1L);
        expectInvalid(new int[] {BIG + 1}, 5);
        expectInvalid(new int[MAX + 1], 5);

        System.out.println("PASS " + cases + " cases");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    static int[] filled(int count, int value) {
        int[] v = new int[count];
        Arrays.fill(v, value);
        return v;
    }

    static int[] values(int count, int range, Random random) {
        int[] v = new int[count];
        for (int i = 0; i < count; i++) v[i] = 1 + random.nextInt(range);
        return v;
    }

    /** Every subarray, summed with a running total. */
    static long bruteForce(int[] a, long x) {
        long count = 0;
        for (int i = 0; i < a.length; i++) {
            long sum = 0;
            for (int j = i; j < a.length; j++) {
                sum += a[j];
                if (sum == x) count++;
            }
        }
        return count;
    }

    /** Pairs of prefix sums P(j) - P(i) == x, found by merging the sorted prefix array with itself shifted by x. */
    static long reference(int[] a, long x) {
        long[] p = new long[a.length + 1];
        for (int i = 0; i < a.length; i++) p[i + 1] = p[i] + a[i];
        long[] sorted = p.clone();
        Arrays.sort(sorted);
        long count = 0;
        int i = 0, j = 0;
        while (i < sorted.length && j < sorted.length) {
            long d = sorted[j] - sorted[i];
            if (d == x) {
                long v = sorted[i], w = sorted[j];
                long ci = 0, cj = 0;
                while (i < sorted.length && sorted[i] == v) { i++; ci++; }
                while (j < sorted.length && sorted[j] == w) { j++; cj++; }
                count += ci * cj;
            } else if (d < x) {
                j++;
            } else {
                i++;
            }
        }
        return count;
    }

    static void selfCheck() {
        Random random = new Random(7);
        for (int t = 0; t < 500; t++) {
            int[] a = values(1 + random.nextInt(10), 1 + random.nextInt(6), random);
            long x = 1 + random.nextInt(15);
            if (bruteForce(a, x) != reference(a, x)) throw new AssertionError("references disagree");
        }
        if (bruteForce(new int[] {2, 4, 1, 2, 7}, 7) != 3) throw new AssertionError("brute force is wrong");
    }

    /** Null when the input is valid, otherwise the reason it is not. */
    static String invalid(int[] a, long x) {
        if (a.length < 1 || a.length > MAX) return "n must be in 1..2*10^5";
        if (x < 1 || x > BIG) return "x must be in 1..10^9";
        for (int v : a) if (v < 1 || v > BIG) return "value " + v + " outside 1..10^9";
        return null;
    }

    static void expectInvalid(int[] a, long x) {
        if (invalid(a, x) == null) throw new AssertionError("the input guard accepted an invalid input");
    }

    static String input(int[] a, long x) {
        String problem = invalid(a, x);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        StringBuilder sb = new StringBuilder();
        sb.append(a.length).append(' ').append(x).append('\n');
        for (int i = 0; i < a.length; i++) sb.append(i > 0 ? " " : "").append(a[i]);
        return sb.append('\n').toString();
    }

    static void expect(String input, long expected) throws Exception {
        String[] t = input.trim().split("\\s+");
        int n = Integer.parseInt(t[0]);
        int[] a = new int[t.length - 2];
        for (int i = 0; i < a.length; i++) a[i] = Integer.parseInt(t[i + 2]);
        if (a.length != n || invalid(a, Long.parseLong(t[1])) != null) {
            throw new IllegalArgumentException("invalid test: " + input);
        }
        String output = run(input).trim();
        if (!output.equals(Long.toString(expected))) {
            String shown = input.length() > 80 ? input.substring(0, 80) + "..." : input;
            throw new AssertionError("input " + shown + "\nexpected " + expected + ", got " + output);
        }
        cases++;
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
