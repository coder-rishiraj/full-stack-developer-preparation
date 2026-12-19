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
 * Expected answers come from a brute force that compares every pair inside every window (small
 * inputs), from closed forms (all distinct, all equal, alternating, two copies of a list), and on
 * large random inputs from a reference that finds each song's previous copy by sorting
 * (value, index) pairs, with no hashing and no window code shared with the page.
 *
 * One program on the page is too slow for n = 2 * 10^5 and is recognised by its method name:
 * `longestByExtendingEachStart` (every start, extended until a repeat, O(n * answer)): the large
 * inputs are replaced by n = 2,000.
 */
class Tests {
    static int cases = 0;
    static final boolean QUADRATIC = declares("longestByExtendingEachStart");
    static final int MAX_N = 200_000;
    static final int MAX_ID = 1_000_000_000;

    public static void main(String[] args) throws Exception {
        // The official CSES tests stored with the site (public/tests/cses/cses-playlist.json).
        check("10\n1 1 1 1 1 1 1 1 1 1\n", 1);
        check("10\n2 2 1 1 2 1 2 1 2 1\n", 2);
        check("10\n3 3 3 3 5 1 5 1 1 4\n", 3);
        check("10\n45 9 37 81 69 99 49 71 90 30\n", 10);
        check("10\n372869721 745347772 7844865 407111219 83020106 177963453 122424219 493937023 469468920 316110714\n", 10);
        check("5\n1 1 3 4 5\n", 4);
        check("10\n2 3 4 5 2 10 9 8 6 1\n", 9);
        check("1\n1000000000\n", 1);
        check("9\n1 2 2 3 4 3 4 2 1\n", 4);

        // Section 1 examples; the first is the dry-run input of every approach.
        check("9\n4 1 4 2 5 1 3 2 4\n", 5);
        check("8\n4 1 4 2 5 1 3 2\n", 5);
        check("4\n7 7 7 7\n", 1);
        check("5\n10 20 30 40 50\n", 5);

        // Edge cases from sections 3, 7 and 11.
        check("1\n1\n", 1);
        check("1\n1000000000\n", 1);
        check("2\n5 5\n", 1);
        check("2\n5 6\n", 2);
        check("4\n1 2 2 1\n", 2);                    // stale last index: left must not move back
        check("5\n9 1 2 3 9\n", 4);                  // the same song at both ends
        check("6\n1 2 1 2 1 2\n", 2);
        check("4\n1 1000000000 1 1000000000\n", 2);  // smallest and largest ids
        check("8\n1 2 3 1 4 5 2 6\n", 6);
        check("3\n5 6\n7\n", 3);                     // numbers split over lines differently

        // Random small inputs against the brute force.
        Random random = new Random(20261219L);
        for (int t = 0; t < 2000; t++) {
            int n = 1 + random.nextInt(12);
            int range = new int[] {1, 2, 3, 5, 10, MAX_ID}[random.nextInt(6)];
            int[] songs = new int[n];
            for (int i = 0; i < n; i++) songs[i] = 1 + random.nextInt(range);
            check(input(songs), bruteForce(songs));
        }
        // Medium random inputs: long runs and many repeats.
        for (int t = 0; t < 200; t++) {
            int n = 50 + random.nextInt(300);
            int[] songs = new int[n];
            int range = 1 + random.nextInt(80);
            for (int i = 0; i < n; i++) songs[i] = 1 + random.nextInt(range);
            check(input(songs), bruteForce(songs));
        }

        // The largest inputs (n = 2,000 for the quadratic program).
        int n = QUADRATIC ? 2_000 : MAX_N;
        int[] distinct = new int[n];
        for (int i = 0; i < n; i++) distinct[i] = MAX_ID - i;
        check(input(distinct), n);                                    // all different: the whole list
        check(input(collidingIds(n)), n);                            // ids that crowd a few HashMap buckets
        int[] same = new int[n];
        Arrays.fill(same, MAX_ID);
        check(input(same), 1);                                        // one song on repeat
        int[] alternating = new int[n];
        for (int i = 0; i < n; i++) alternating[i] = 1 + i % 2;
        check(input(alternating), 2);
        int[] twice = new int[n];
        for (int i = 0; i < n; i++) twice[i] = 1 + i % (n / 2);
        check(input(twice), n / 2);                                   // a list played twice
        for (int range : new int[] {1_000, 100_000, MAX_ID}) {
            int[] songs = new int[n];
            for (int i = 0; i < n; i++) songs[i] = 1 + random.nextInt(range);
            check(input(songs), bySortedPrevious(songs));
        }
        // The two references agree on random inputs, so the sorted one can be trusted at size.
        for (int t = 0; t < 300; t++) {
            int[] songs = new int[1 + random.nextInt(40)];
            for (int i = 0; i < songs.length; i++) songs[i] = 1 + random.nextInt(1 + t % 20);
            if (bruteForce(songs) != bySortedPrevious(songs)) throw new AssertionError("references disagree");
        }

        // The input guard rejects invalid tests.
        expectInvalid(new int[0]);
        expectInvalid(new int[] {0});
        expectInvalid(new int[] {MAX_ID + 1});
        expectInvalid(new int[MAX_N + 1]);

        System.out.println("PASS " + cases + " cases");
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    /** Longest window found by testing every window, comparing every pair of songs in it. */
    static int bruteForce(int[] songs) {
        int best = 0;
        for (int l = 0; l < songs.length; l++) {
            for (int r = l; r < songs.length; r++) {
                boolean repeat = false;
                for (int i = l; i <= r && !repeat; i++) {
                    for (int j = i + 1; j <= r; j++) {
                        if (songs[i] == songs[j]) {
                            repeat = true;
                            break;
                        }
                    }
                }
                if (!repeat) best = Math.max(best, r - l + 1);
            }
        }
        return best;
    }

    /** Previous copy of each song found by sorting (id, index) pairs; the run ending at r starts
     *  after the latest previous copy among songs[0..r]. */
    static int bySortedPrevious(int[] songs) {
        int n = songs.length;
        long[] pairs = new long[n];
        for (int i = 0; i < n; i++) pairs[i] = (long) songs[i] * MAX_N * 2 + i;
        Arrays.sort(pairs);
        int[] previous = new int[n];
        Arrays.fill(previous, -1);
        for (int k = 1; k < n; k++) {
            if (pairs[k] / (MAX_N * 2L) == pairs[k - 1] / (MAX_N * 2L)) {
                previous[(int) (pairs[k] % (MAX_N * 2L))] = (int) (pairs[k - 1] % (MAX_N * 2L));
            }
        }
        int start = 0;
        int best = 0;
        for (int r = 0; r < n; r++) {
            start = Math.max(start, previous[r] + 1);
            best = Math.max(best, r - start + 1);
        }
        return best;
    }

    /** Distinct ids that a HashMap with 2^19 buckets (its size for 2 * 10^5 keys) puts in about
     *  a hundred buckets: for each bucket, the low 19 bits are solved so that h ^ (h >>> 16) lands there. */
    static int[] collidingIds(int count) {
        int[] ids = new int[count];
        int k = 0;
        for (int bucket = 0; k < count; bucket++) {
            int top = bucket >>> 16;
            int low = bucket & 0xFFFF;
            for (int high = 0; high < 2048 && k < count; high++) {
                int value = (high << 19) | (top << 16) | ((low ^ (high << 3) ^ top) & 0xFFFF);
                if (value >= 1 && value <= MAX_ID) ids[k++] = value;
            }
        }
        return ids;
    }

    /** Null when the input is valid, otherwise the reason it is not. */
    static String invalid(int[] songs) {
        if (songs.length < 1 || songs.length > MAX_N) return "n must be in 1..2*10^5";
        for (int v : songs) if (v < 1 || v > MAX_ID) return "id " + v + " outside 1..10^9";
        return null;
    }

    static void expectInvalid(int[] songs) {
        if (invalid(songs) == null) throw new AssertionError("the input guard accepted an invalid input");
    }

    static String input(int[] songs) {
        String problem = invalid(songs);
        if (problem != null) throw new IllegalArgumentException("invalid test: " + problem);
        StringBuilder sb = new StringBuilder();
        sb.append(songs.length).append('\n');
        for (int i = 0; i < songs.length; i++) sb.append(i > 0 ? " " : "").append(songs[i]);
        return sb.append('\n').toString();
    }

    static void check(String input, int expected) throws Exception {
        String output = run(input);
        String got = output.trim();
        if (!got.equals(String.valueOf(expected))) {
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
