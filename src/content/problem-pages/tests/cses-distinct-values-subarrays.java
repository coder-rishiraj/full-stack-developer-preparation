import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Distinct Values Subarrays page (run by `npm run problems:verify`).
 *
 * Expected answers come from two oracles that share no code with the page: a pairwise check of
 * every subarray for tiny inputs, and a count by start (sort value/index pairs, find the next
 * position of each value, then the furthest end reachable from each start) for large ones.
 *
 * The slow rungs are recognised by their method names. The cubic one
 * (`countByCheckingEverySubarray`) tries all n(n + 1)/2 subarrays whatever the input, so every large
 * case shrinks to n = 300 for it. The quadratic one (`countByExtendingEveryStart`) costs about
 * n * (longest valid length + 1), so it gets n = 5,000 on the inputs whose valid subarrays are long, and the full
 * n = 2 * 10^5 on those where they stay short (all equal, values from 1..100).
 */
class Tests {
    static int cases = 0;
    static final String OFFICIAL_INPUT = "100\n10 9 6 10 10 3 6 7 6 5 7 4 6 2 7 7 2 9 6 7 7 5 1 6 10 2 8 4 3 6 10 8 10 5 4 9 2 9 10 10 1 2 7 10 1 1 4 4 2 5 4 8 10 6 1 10 6 7 10 4 9 1 9 5 4 10 3 9 9 9 3 1 8 10 8 1 9 8 9 6 9 10 5 5 2 3 1 3 6 2 4 8 9 5 1 9 3 7 6 10\n";
    static final boolean CUBIC = declares("countByCheckingEverySubarray");
    static final boolean QUADRATIC = declares("countByExtendingEveryStart");

    public static void main(String[] args) throws Exception {
        // The CSES example, the page's second example and the dry-run and trace inputs.
        expect("4\n1 2 1 3\n", 8);
        expect("4\n1 2 2 1\n", 6);                          // the stale-position trap (no max prints 7)
        expect("5\n1 2 3 1 4\n", 13);
        expect("1\n7\n", 1);
        expect("3\n5 5 5\n", 3);
        expect("4\n4 8 15 16\n", 10);
        expect("3\n1000000000 1 1000000000\n", 5);
        expect("2\n1000000000 1000000000\n", 2);
        expect("3\n1\n2\n1\n", 5);                          // tokens split over lines

        // The official CSES test stored with the site (public/tests/cses/cses-distinct-values-subarrays.json).
        expect(OFFICIAL_INPUT, 370);

        // Random small inputs against the pairwise oracle (and the two oracles against each other).
        Random random = new Random(20261222L);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(12);
            int range = t % 3 == 0 ? 3 : t % 3 == 1 ? 8 : 1_000_000_000;
            int[] k = values(n, range, random);
            long want = pairwiseOracle(k);
            if (want != nextOccurrenceOracle(k)) throw new AssertionError("oracles disagree on " + Arrays.toString(k));
            expect(input(k), want);
        }

        // Largest n = 2 * 10^5 (smaller for the slow rungs, see the header).
        int max = 200_000;
        int shortRuns = CUBIC ? 300 : max;
        int longRuns = CUBIC ? 300 : QUADRATIC ? 5_000 : max;
        // All values different: n(n + 1)/2, which is 20,000,100,000 at n = 2 * 10^5 (needs a long).
        int[] distinct = distinctValues(longRuns, random);
        expect(input(distinct), (long) longRuns * (longRuns + 1) / 2);
        expectOracle(distinct);
        // All values equal to 10^9: only the n single elements.
        int[] same = new int[shortRuns];
        Arrays.fill(same, 1_000_000_000);
        expect(input(same), shortRuns);
        // Values from 1..100: valid subarrays of length at most 100.
        expectOracle(values(shortRuns, 100, random));
        // Random values in 1..10^9: few repeats, so long valid subarrays.
        expectOracle(values(longRuns, 1_000_000_000, random));
        // All different except the two ends, which are equal: everything but the whole array.
        int[] ends = distinctValues(longRuns, random);
        ends[longRuns - 1] = ends[0];
        expect(input(ends), (long) longRuns * (longRuns + 1) / 2 - 1);
        // Two copies of the same distinct values: every old position is stale later.
        int half = longRuns / 2;
        int[] twice = new int[2 * half];
        int[] base = distinctValues(half, random);
        System.arraycopy(base, 0, twice, 0, half);
        System.arraycopy(base, 0, twice, half, half);
        expect(input(twice), (long) half * (half + 1) / 2 + (long) half * half);
        expectOracle(twice);
        // Different values built to share a few HashMap buckets (section 9).
        int[] collide = colliding(longRuns, random);
        expect(input(collide), (long) longRuns * (longRuns + 1) / 2);

        // The test inputs themselves must be valid.
        expectInvalid(new int[] {});
        expectInvalid(new int[] {0});
        expectInvalid(new int[] {1_000_000_001});
        expectInvalid(new int[max + 1]);

        System.out.println("PASS " + cases + " cases");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    static void expectOracle(int[] k) throws Exception {
        expect(input(k), nextOccurrenceOracle(k));
    }

    static void expect(String in, long want) throws Exception {
        validate(in);
        String got = run(in).trim();
        if (!got.equals(String.valueOf(want))) {
            String shown = in.length() > 80 ? in.substring(0, 80) + "..." : in;
            throw new AssertionError("input " + shown.replace('\n', ' ') + ": expected " + want + ", got " + got);
        }
        cases++;
    }

    /** Checks an input against the statement: 1 <= n <= 2 * 10^5, 1 <= x_i <= 10^9, n values. */
    static void validate(String in) {
        String[] tok = in.trim().split("\\s+");
        int n = Integer.parseInt(tok[0]);
        if (n < 1 || n > 200_000) throw new IllegalArgumentException("n out of range: " + n);
        if (tok.length != n + 1) throw new IllegalArgumentException("expected " + n + " values");
        for (int i = 1; i <= n; i++) {
            long v = Long.parseLong(tok[i]);
            if (v < 1 || v > 1_000_000_000) throw new IllegalArgumentException("value out of range: " + v);
        }
    }

    static void expectInvalid(int[] k) {
        try {
            validate(k.length == 0 ? "0\n" : input(k));
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("an invalid input was accepted");
    }

    /** Number of subarrays with no two equal values, by comparing every pair inside every subarray. */
    static long pairwiseOracle(int[] k) {
        long count = 0;
        for (int i = 0; i < k.length; i++) {
            for (int j = i; j < k.length; j++) {
                boolean ok = true;
                for (int p = i; p <= j && ok; p++) {
                    for (int q = p + 1; q <= j; q++) {
                        if (k[p] == k[q]) {
                            ok = false;
                            break;
                        }
                    }
                }
                if (ok) count++;
            }
        }
        return count;
    }

    /**
     * next[i] = the next position holding k[i] (n if none). A subarray from start i stays valid up
     * to end reach[i] - 1, where reach[i] = min(next[i], reach[i + 1]); start i adds reach[i] - i.
     */
    static long nextOccurrenceOracle(int[] k) {
        int n = k.length;
        long[] pairs = new long[n];
        for (int i = 0; i < n; i++) pairs[i] = ((long) k[i] << 20) | i;
        Arrays.sort(pairs);
        int[] next = new int[n];
        for (int p = 0; p < n; p++) {
            int i = (int) (pairs[p] & ((1 << 20) - 1));
            boolean sameNext = p + 1 < n && (pairs[p + 1] >>> 20) == (pairs[p] >>> 20);
            next[i] = sameNext ? (int) (pairs[p + 1] & ((1 << 20) - 1)) : n;
        }
        int reach = n;
        long count = 0;
        for (int i = n - 1; i >= 0; i--) {
            reach = Math.min(reach, next[i]);
            count += reach - i;
        }
        return count;
    }

    static int[] values(int count, int range, Random random) {
        int[] v = new int[count];
        for (int i = 0; i < count; i++) v[i] = 1 + random.nextInt(range);
        return v;
    }

    /** count different values in 1..10^9, in random order. */
    static int[] distinctValues(int count, Random random) {
        int[] v = new int[count];
        int step = 1_000_000_000 / count;
        for (int i = 0; i < count; i++) v[i] = 1 + i * step + random.nextInt(step);
        shuffle(v, random);
        return v;
    }

    /**
     * Different values in 1..10^9 whose HashMap bucket index, (h ^ (h >>> 16)) & (2^19 - 1), is one
     * of the first few buckets (a table of 2^19 buckets is what `new HashMap<>(2 * n)` allocates).
     */
    static int[] colliding(int count, Random random) {
        int[] a = new int[count];
        int k = 0;
        for (int b = 0; k < count; b++) {
            for (int y = 0; y <= (1_000_000_000 >> 16) && k < count; y += 8) {
                int v = (y << 16) | ((b ^ y) & 0xffff);
                if (v < 1 || v > 1_000_000_000) continue;
                if (((v ^ (v >>> 16)) & ((1 << 19) - 1)) != b) throw new AssertionError("bad collision key");
                a[k++] = v;
            }
        }
        shuffle(a, random);
        return a;
    }

    static void shuffle(int[] a, Random random) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    static String input(int[] k) {
        StringBuilder sb = new StringBuilder();
        sb.append(k.length).append('\n');
        for (int i = 0; i < k.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(k[i]);
        }
        return sb.append('\n').toString();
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
