import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Playlist page (run by `npm run problems:verify`).
 *
 * Expected answers come from two oracles that share no code with the page: a pairwise check of
 * every run for tiny inputs, and a "next occurrence" computation (sort value/index pairs, find the
 * next position of each value, then the furthest end reachable from each start) for large ones.
 *
 * The slow rungs are recognised by their method names. The cubic one
 * (`longestByCheckingEverySubarray`) tries all n(n + 1)/2 runs whatever the input, so every large
 * case shrinks to n = 300 for it. The quadratic one (`longestByExtendingEveryStart`) costs about
 * n * (answer + 1), so it gets n = 5,000 on the inputs whose runs are long, and the full
 * n = 2 * 10^5 on those whose runs stay short (all equal, ids from 1..100).
 */
class Tests {
    static int cases = 0;
    static final boolean CUBIC = declares("longestByCheckingEverySubarray");
    static final boolean QUADRATIC = declares("longestByExtendingEveryStart");

    public static void main(String[] args) throws Exception {
        // The CSES example, the page's second example and the dry-run and trace inputs.
        expect("8\n1 2 1 3 2 7 4 2\n", 5);
        expect("4\n1 2 2 1\n", 2);                          // the stale-position trap (no max prints 3)
        expect("5\n1 2 3 1 4\n", 4);                        // resetting the window prints 3
        expect("3\n1 2 3\n", 3);                            // a zero-filled last-position array prints 2
        expect("4\n1 2 2 3\n", 2);                          // 3 distinct ids, but the best run is 2
        expect("1\n7\n", 1);
        expect("3\n5 5 5\n", 1);
        expect("4\n4 8 15 16\n", 4);
        expect("3\n1000000000 1 1000000000\n", 2);
        expect("2\n1000000000 1000000000\n", 1);
        expect("3\n1\n2\n1\n", 2);                          // tokens split over lines

        // The official CSES tests stored with the site (public/tests/cses/cses-playlist.json).
        expect("10\n1 1 1 1 1 1 1 1 1 1\n", 1);
        expect("10\n2 2 1 1 2 1 2 1 2 1\n", 2);
        expect("10\n3 3 3 3 5 1 5 1 1 4\n", 3);
        expect("10\n45 9 37 81 69 99 49 71 90 30\n", 10);
        expect("10\n372869721 745347772 7844865 407111219 83020106 177963453 122424219 493937023 469468920 316110714\n", 10);
        expect("5\n1 2 3 4 1\n", 4);
        expect("8\n1 2 3 4 5 1 2 3\n", 5);
        expect("1\n1\n", 1);
        expect("5\n1 2 1 3 4\n", 4);

        // Random small inputs against the pairwise oracle (and the two oracles against each other).
        Random random = new Random(20261222L);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(12);
            int range = t % 3 == 0 ? 3 : t % 3 == 1 ? 8 : 1_000_000_000;
            int[] k = values(n, range, random);
            int want = pairwiseOracle(k);
            if (want != nextOccurrenceOracle(k)) throw new AssertionError("oracles disagree on " + Arrays.toString(k));
            expect(input(k), want);
        }

        // Largest n = 2 * 10^5 (smaller for the slow rungs, see the header).
        int max = 200_000;
        int shortRuns = CUBIC ? 300 : max;
        int longRuns = CUBIC ? 300 : QUADRATIC ? 5_000 : max;
        // All ids different: the answer is n, the worst case for the slow rungs.
        int[] distinct = distinctValues(longRuns, random);
        expectOracle(distinct);
        // All ids equal to 10^9: answer 1.
        int[] same = new int[shortRuns];
        Arrays.fill(same, 1_000_000_000);
        expect(input(same), 1);
        // Ids from 1..100: runs of at most 100.
        expectOracle(values(shortRuns, 100, random));
        // Random ids in 1..10^9: few repeats, so long runs.
        expectOracle(values(longRuns, 1_000_000_000, random));
        // All different except the two ends, which are equal: answer n - 1.
        int[] ends = distinctValues(longRuns, random);
        ends[longRuns - 1] = ends[0];
        expect(input(ends), longRuns - 1);
        // Two halves of the same distinct ids: answer n / 2, and every old position is stale later.
        int half = longRuns / 2;
        int[] twice = new int[2 * half];
        int[] base = distinctValues(half, random);
        System.arraycopy(base, 0, twice, 0, half);
        System.arraycopy(base, 0, twice, half, half);
        expect(input(twice), half);
        // Different ids built to share a few HashMap buckets (section 9).
        expect(input(colliding(longRuns, random)), longRuns);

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

    /** Checks an input against the statement: 1 <= n <= 2 * 10^5, 1 <= k_i <= 10^9, n ids. */
    static void validate(String in) {
        String[] tok = in.trim().split("\\s+");
        int n = Integer.parseInt(tok[0]);
        if (n < 1 || n > 200_000) throw new IllegalArgumentException("n out of range: " + n);
        if (tok.length != n + 1) throw new IllegalArgumentException("expected " + n + " ids");
        for (int i = 1; i <= n; i++) {
            long v = Long.parseLong(tok[i]);
            if (v < 1 || v > 1_000_000_000) throw new IllegalArgumentException("id out of range: " + v);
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

    /** Longest run with no two equal ids, by comparing every pair inside every run. */
    static int pairwiseOracle(int[] k) {
        int best = 0;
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
                if (ok) best = Math.max(best, j - i + 1);
            }
        }
        return best;
    }

    /**
     * next[i] = the next position holding k[i] (n if none). A run from start i can reach up to
     * reach[i] - 1, where reach[i] = min(next[i], reach[i + 1]).
     */
    static int nextOccurrenceOracle(int[] k) {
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
        int reach = n, best = 0;
        for (int i = n - 1; i >= 0; i--) {
            reach = Math.min(reach, next[i]);
            best = Math.max(best, reach - i);
        }
        return best;
    }

    static int[] values(int count, int range, Random random) {
        int[] v = new int[count];
        for (int i = 0; i < count; i++) v[i] = 1 + random.nextInt(range);
        return v;
    }

    /** count different ids in 1..10^9, in random order. */
    static int[] distinctValues(int count, Random random) {
        int[] v = new int[count];
        int step = 1_000_000_000 / count;
        for (int i = 0; i < count; i++) v[i] = 1 + i * step + random.nextInt(step);
        shuffle(v, random);
        return v;
    }

    /**
     * Different ids in 1..10^9 whose HashMap bucket index, (h ^ (h >>> 16)) & (2^19 - 1), is one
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
