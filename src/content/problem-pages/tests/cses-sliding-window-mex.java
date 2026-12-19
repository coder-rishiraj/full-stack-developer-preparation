import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.PriorityQueue;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Sliding Window Mex page (run by `npm run problems:verify`).
 *
 * The page's two slow alternatives run these tests too. They are recognised by their method names,
 * `mexOfEachWindowFromScratch` and `mexByRescanningCounts` (both O(n * k) in the worst case), and
 * skip any input where (n - k + 1) * (k + 1) is above 3 * 10^7.
 */
class Tests {
    static int cases = 0;
    static int skipped = 0;
    static final boolean SLOW = declares("mexOfEachWindowFromScratch") || declares("mexByRescanningCounts");

    public static void main(String[] args) throws Exception {
        // Section 1 examples; the first is also the dry-run input of every approach.
        check("8 4\n0 2 1 7 0 3 1 2\n", "3 3 2 2 4");
        check("3 2\n5 5 5\n", "0 0");
        check("4 1\n0 1 0 2\n", "1 0 1 0");

        // The official CSES test stored with the site (public/tests/cses/cses-sliding-window-mex.json).
        check("100 5\n4 4 5 2 4 4 5 1 2 3 5 2 2 3 5 1 5 2 0 3 5 3 0 4 5 5 2 3 3 5 2 5 0 2 4 0 3 1 1 2 5 5 4 3 4 2 1 4 0 5 "
                + "4 4 4 0 0 3 5 4 0 5 0 5 1 1 0 2 1 3 5 4 2 0 4 2 3 4 1 4 0 4 5 5 2 1 4 1 4 4 4 1 5 0 5 3 5 5 4 3 0 4\n",
                "0 0 0 0 0 0 0 0 0 0 0 0 0 0 3 4 1 1 1 1 1 1 1 0 0 0 0 0 1 1 1 1 1 5 2 4 0 0 0 0 0 0 0 0 3 3 2 1 1 1 1 1 1 1 1 1 "
                + "1 1 2 2 2 3 3 4 4 0 0 1 1 1 1 1 0 0 2 2 2 1 1 0 0 0 0 0 0 0 0 2 2 2 1 1 0 0 1 1");

        // Edge cases from section 3.
        check("1 1\n0\n", "1");                           // n = 1 with the value 0
        check("1 1\n1000000000\n", "0");                  // the largest value, far above k
        check("3 3\n0 1 2\n", "3");                       // mex = k, the largest possible
        check("3 3\n0 1 3\n", "2");                       // the value k itself is counted
        check("3 3\n0 1 4\n", "2");                       // k + 1 is ignored
        check("5 2\n0 0 0 0 0\n", "1 1 1 1");             // duplicates of 0
        check("6 3\n2 1 0 2 1 0\n", "3 3 3 3");           // every window is a permutation of 0..k-1
        check("4 2\n1 0 1 0\n", "2 2 2");
        check("5 3\n1000000000 999999999 0 1 2\n", "1 2 3");
        check("4 3\n0 0 5 5\n", "1 1");                 // a copy of 0 stays after the first 0 leaves
        check("8 4\n0 2 1 7 0 3 1 2", "3 3 2 2 4");       // no final newline
        check("8 4\n0 2 1 7\n0 3 1 2\n", "3 3 2 2 4");    // numbers over two lines

        // Random small inputs against an independent nested-loop reference.
        Random random = new Random(20261219L);
        for (int t = 0; t < 2000; t++) {
            int n = 1 + random.nextInt(40);
            int k = 1 + random.nextInt(n);
            int[] x = new int[n];
            for (int i = 0; i < n; i++) {
                int kind = random.nextInt(10);
                x[i] = kind < 7 ? random.nextInt(k + 2) : kind < 9 ? random.nextInt(4) : 1_000_000_000 - random.nextInt(3);
            }
            check(input(x, k), byNestedLoops(x, k));
        }

        // Medium sizes: every program, the slow ones included.
        int medium = 3_000;
        for (int k : new int[] {1, 2, 50, 1_500, 3_000}) {
            int[] x = new int[medium];
            for (int i = 0; i < medium; i++) x[i] = random.nextInt(k + 1);
            check(input(x, k), byNestedLoops(x, k));
        }

        // The largest inputs, checked against an independent heap-based reference.
        int max = 200_000;
        int[] cycle = new int[max];                       // every window of size n/2 holds 0..k-1: mex = k
        for (int i = 0; i < max; i++) cycle[i] = i % (max / 2);
        check(input(cycle, max / 2), byLazyHeap(cycle, max / 2));
        int[] identity = new int[max];                    // k = n, the values 0..n-1: mex = n
        for (int i = 0; i < max; i++) identity[i] = i;
        check(input(identity, max), String.valueOf(max));
        int[] bits = new int[max];                        // k = 1
        for (int i = 0; i < max; i++) bits[i] = random.nextInt(2);
        check(input(bits, 1), byLazyHeap(bits, 1));
        int[] huge = new int[max];                        // only values far above k: every mex is 0
        for (int i = 0; i < max; i++) huge[i] = 1_000_000_000 - random.nextInt(10);
        check(input(huge, 1_000), byLazyHeap(huge, 1_000));
        for (int k : new int[] {2, 450, 100_000, 199_999}) {
            int[] mixed = new int[max];
            for (int i = 0; i < max; i++) {
                int kind = random.nextInt(4);
                mixed[i] = kind == 0 ? random.nextInt(k + 1) : kind == 1 ? random.nextInt(Math.min(k, 600) + 1)
                        : kind == 2 ? (i % (k + 1)) : 1_000_000_000;
            }
            check(input(mixed, k), byLazyHeap(mixed, k));
        }

        // The test inputs themselves must be valid.
        expectInvalid(new int[] {}, 1);                   // n below 1
        expectInvalid(new int[] {1, 2}, 3);               // k above n
        expectInvalid(new int[] {1, 2}, 0);               // k below 1
        expectInvalid(new int[] {-1}, 1);                 // a negative value
        expectInvalid(new int[200_001], 5);               // n above 2 * 10^5

        System.out.println("PASS " + cases + " cases" + (skipped > 0 ? " (" + skipped + " too slow for this approach, skipped)" : ""));
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    /** Independent reference for small inputs: for each window, test 0, 1, 2, ... by scanning the window. */
    static String byNestedLoops(int[] x, int k) {
        StringBuilder sb = new StringBuilder();
        for (int s = 0; s + k <= x.length; s++) {
            int mex = 0;
            boolean found = true;
            while (found) {
                found = false;
                for (int i = s; i < s + k; i++) {
                    if (x[i] == mex) {
                        found = true;
                        mex++;
                        break;
                    }
                }
            }
            if (s > 0) sb.append(' ');
            sb.append(mex);
        }
        return sb.toString();
    }

    /** Independent reference for large inputs: missing values in a PriorityQueue with lazy deletion. */
    static String byLazyHeap(int[] x, int k) {
        int[] count = new int[k + 1];
        PriorityQueue<Integer> missing = new PriorityQueue<>();
        for (int v = 0; v <= k; v++) missing.add(v);
        StringBuilder sb = new StringBuilder();
        for (int end = 0; end < x.length; end++) {
            if (x[end] <= k) count[x[end]]++;
            int s = end - k + 1;
            if (s < 0) continue;
            while (count[missing.peek()] > 0) missing.poll();
            if (s > 0) sb.append(' ');
            sb.append(missing.peek());
            if (x[s] <= k && --count[x[s]] == 0) missing.add(x[s]);
        }
        return sb.toString();
    }

    /** Null when (x, k) is a valid input, otherwise the reason it is not. */
    static String invalid(int[] x, int k) {
        if (x.length < 1 || x.length > 200_000) return "n must be in 1..2*10^5";
        if (k < 1 || k > x.length) return "k must be in 1..n";
        for (int v : x) {
            if (v < 0 || v > 1_000_000_000) return "value " + v + " outside 0..10^9";
        }
        return null;
    }

    static void expectInvalid(int[] x, int k) {
        if (invalid(x, k) == null) throw new AssertionError("the input guard accepted an invalid input");
    }

    static String input(int[] x, int k) {
        String problem = invalid(x, k);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        StringBuilder sb = new StringBuilder();
        sb.append(x.length).append(' ').append(k).append('\n');
        for (int i = 0; i < x.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(x[i]);
        }
        return sb.append('\n').toString();
    }

    static void check(String input, String expected) throws Exception {
        String[] head = input.trim().split("\\s+", 3);
        long n = Long.parseLong(head[0]), k = Long.parseLong(head[1]);
        if (SLOW && (n - k + 1) * (k + 1) > 30_000_000L) {
            skipped++;
            return;
        }
        String output = run(input);
        String[] got = output.trim().split("\\s+");
        String[] want = expected.trim().split("\\s+");
        if (got.length != n - k + 1 || !java.util.Arrays.equals(got, want)) {
            String shown = input.length() > 60 ? input.substring(0, 60) + "..." : input;
            String gotShown = output.length() > 200 ? output.substring(0, 200) + "..." : output;
            throw new AssertionError("input " + shown + "\nexpected " + (expected.length() > 200 ? expected.substring(0, 200) + "..." : expected)
                    + "\ngot " + gotShown);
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
