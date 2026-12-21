import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tests for every "public class Main" on the Distinct Values Subarrays II page (run by `npm run problems:verify`).
 *
 * Expected answers come from references written here: a brute force over every subarray (small
 * inputs), closed forms (k = n, all equal, k = 1), and for large random inputs a count built on a
 * different idea: for each right end, the (k+1)-th largest "last occurrence" among the values seen
 * so far gives the first allowed start. Its values are kept to at most 30 different ones, so that
 * reference stays fast.
 *
 * The page's slow alternatives are recognised by their method names: `countFromScratch` (O(n^3))
 * gets the large inputs at n = 250, and `countPerStart` (O(n^2) when k is large) at n = 4,000,
 * instead of n = 2 * 10^5. The fast approaches run every large input at n = 2 * 10^5.
 */
class Tests {
    static int cases = 0;
    static final boolean CUBIC = declares("countFromScratch");
    static final boolean QUADRATIC = declares("countPerStart");
    static final int MAX = 200_000;
    static final int BIG = 1_000_000_000;

    public static void main(String[] args) throws Exception {
        selfCheck();

        // The CSES example, the page's other examples, dry runs and mistakes.
        expect("5 2\n1 2 3 1 1\n", 10);
        expect("4 1\n1 1 2 2\n", 6);                            // the `if` bug prints 7

        // The official CSES tests stored with the site (public/tests/cses/cses-distinct-values-subarrays-ii.json).
        expect("100 3\n3 2 3 4 3 3 4 2 3 1 4 4 1 3 4 4 3 1 3 1 4 2 2 3 4 3 2 1 1 1 4 1 1 2 2 1 3 2 4 3 1 3 4 2 1 3"
                + " 2 2 2 1 4 4 1 4 3 3 3 1 2 1 2 3 1 2 4 3 1 2 4 3 1 4 3 2 1 4 3 4 1 2 3 3 2 2 2 4 4 4 3 2 2 3 4 2 4 2"
                + " 4 3 1 1\n", 641);
        expect("5 2\n1 2 3 1 1\n", 10);

        // Edge cases from section 3.
        expect("1 1\n7\n", 1);                                  // n = 1
        expect("1 1\n1000000000\n", 1);
        expect("4 4\n1 2 3 4\n", 10);                           // k = n
        expect("4 1\n1 2 3 4\n", 4);                            // k = 1, all different
        expect("4 1\n5 5 5 5\n", 10);                           // all equal
        expect("3 1\n1 1000000000 1\n", 3);                     // the value limits
        expect("3 2\n1 1000000000 1\n", 6);
        expect("6 2\n1 2 1 2 1 2\n", 21);                       // two values: everything counts
        expect("6 1\n1 2 1 2 1 2\n", 6);

        // Random small inputs against the brute force.
        Random random = new Random(20261222L);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(14);
            int k = 1 + random.nextInt(n);
            int range = t % 3 == 0 ? 2 : t % 3 == 1 ? 5 : BIG;
            int[] a = values(n, range, random);
            expect(input(a, k), bruteForce(a, k));
        }

        // Large inputs: n = 2 * 10^5 for the fast approaches.
        int size = CUBIC ? 250 : QUADRATIC ? 4_000 : MAX;
        long all = (long) size * (size + 1) / 2;
        int[] distinctValues = new int[size];
        for (int i = 0; i < size; i++) distinctValues[i] = BIG - 5 * i;
        expect(input(distinctValues, size), all);               // k = n: every subarray, 2 * 10^10 at n = 2 * 10^5
        expect(input(distinctValues, 1), size);                 // k = 1, all different
        int[] equal = new int[size];
        Arrays.fill(equal, BIG);
        expect(input(equal, 1), all);                           // all equal
        int[] edges = new int[size];
        for (int i = 0; i < size; i++) edges[i] = i % 2 == 0 ? 1 : BIG;
        expect(input(edges, 1), size);                          // alternating 1 and 10^9
        expect(input(edges, 2), all);
        int[] shuffled = distinctValues.clone();
        shuffle(shuffled, random);
        long windows = 0;                                       // all different: min(r + 1, k) starts per end
        for (int r = 0; r < size; r++) windows += Math.min(r + 1, size / 2);
        expect(input(shuffled, size / 2), windows);
        for (int t = 0; t < 4; t++) {
            int range = t < 2 ? 3 : 30;
            int[] a = new int[size];
            for (int i = 0; i < size; i++) a[i] = BIG - random.nextInt(range) * 7_919;
            int k = 1 + random.nextInt(Math.min(range, size));
            expect(input(a, k), byLastOccurrence(a, k));
        }

        // The test inputs themselves must be valid.
        expectInvalid(new int[] {}, 1);
        expectInvalid(new int[] {1}, 0);
        expectInvalid(new int[] {1}, 2);                        // k > n
        expectInvalid(new int[] {0}, 1);
        expectInvalid(new int[] {BIG + 1}, 1);
        expectInvalid(new int[MAX + 1], 1);

        System.out.println("PASS " + cases + " cases");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    static int[] values(int count, int range, Random random) {
        int[] v = new int[count];
        for (int i = 0; i < count; i++) v[i] = 1 + random.nextInt(range);
        return v;
    }

    static void shuffle(int[] a, Random random) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    /** Every subarray, with a set grown from each start. */
    static long bruteForce(int[] a, int k) {
        long count = 0;
        for (int i = 0; i < a.length; i++) {
            Set<Integer> seen = new HashSet<>();
            for (int j = i; j < a.length; j++) {
                seen.add(a[j]);
                if (seen.size() <= k) count++;
            }
        }
        return count;
    }

    /**
     * For each right end r, the subarray a[l..r] has at most k distinct values exactly when l is
     * after the (k+1)-th largest last-occurrence position among all values seen so far.
     */
    static long byLastOccurrence(int[] a, int k) {
        Map<Integer, Integer> last = new HashMap<>();
        TreeSet<Integer> positions = new TreeSet<>();
        long count = 0;
        for (int r = 0; r < a.length; r++) {
            Integer old = last.put(a[r], r);
            if (old != null) positions.remove(old);
            positions.add(r);
            int firstStart = 0;
            if (positions.size() > k) {
                Iterator<Integer> it = positions.descendingIterator();
                int p = -1;
                for (int s = 0; s <= k; s++) p = it.next();
                firstStart = p + 1;
            }
            count += r - firstStart + 1;
        }
        return count;
    }

    static void selfCheck() {
        Random random = new Random(7);
        for (int t = 0; t < 500; t++) {
            int n = 1 + random.nextInt(12);
            int[] a = values(n, 1 + random.nextInt(5), random);
            int k = 1 + random.nextInt(n);
            if (bruteForce(a, k) != byLastOccurrence(a, k)) throw new AssertionError("references disagree");
        }
        if (bruteForce(new int[] {1, 2, 3, 1, 1}, 2) != 10) throw new AssertionError("brute force is wrong");
    }

    /** Null when the input is valid, otherwise the reason it is not. */
    static String invalid(int[] a, int k) {
        int n = a.length;
        if (n < 1 || n > MAX) return "n must be in 1..2*10^5";
        if (k < 1 || k > n) return "k must be in 1..n";
        for (int v : a) if (v < 1 || v > BIG) return "value " + v + " outside 1..10^9";
        return null;
    }

    static void expectInvalid(int[] a, int k) {
        if (invalid(a, k) == null) throw new AssertionError("the input guard accepted an invalid input");
    }

    static String input(int[] a, int k) {
        String problem = invalid(a, k);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        StringBuilder sb = new StringBuilder();
        sb.append(a.length).append(' ').append(k).append('\n');
        for (int i = 0; i < a.length; i++) sb.append(i > 0 ? " " : "").append(a[i]);
        return sb.append('\n').toString();
    }

    static void expect(String input, long expected) throws Exception {
        String[] t = input.trim().split("\\s+");
        int n = Integer.parseInt(t[0]);
        int[] a = new int[t.length - 2];
        for (int i = 0; i < a.length; i++) a[i] = Integer.parseInt(t[i + 2]);
        if (a.length != n || invalid(a, Integer.parseInt(t[1])) != null) {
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
