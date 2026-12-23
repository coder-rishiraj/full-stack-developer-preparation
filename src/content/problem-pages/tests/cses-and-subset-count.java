import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the And Subset Count page (run by `npm run problems:verify`).
 * References: up to 14 elements, every subset is built. With few different values, a map from "AND so far"
 * to a count, one group of equal values at a time. In every other case, for some k: all elements around k are
 * scanned, and inclusion-exclusion over the missing bits is used where k misses at most 6 of them.
 * In every case the answers must add up to 2^n - 1.
 * Slow rungs: Approach 1 (method "choose") only gets n up to 16. Approach 2 (method "withOneMore") only gets
 * n up to 1,100. Approach 3 (method "subtractLarger") only gets n up to 20,000, because its steps grow with 3^bits.
 */
class Tests {
    static final long MOD = 1_000_000_007L;
    static int cases = 0;
    static int limit = 200_000;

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

    /** The program's output as numbers, whatever the spaces and line ends are. */
    static int[] answer(int n, int[] values) throws Exception {
        StringBuilder sb = new StringBuilder().append(n).append('\n');
        for (int i = 0; i < values.length; i++) sb.append(i > 0 ? " " : "").append(values[i]);
        StringTokenizer st = new StringTokenizer(run(sb.append('\n').toString()));
        int[] got = new int[st.countTokens()];
        for (int i = 0; i < got.length; i++) got[i] = Integer.parseInt(st.nextToken());
        return got;
    }

    static long power(long c) {
        long result = 1, base = 2;
        for (long e = c; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * base % MOD;
            base = base * base % MOD;
        }
        return result;
    }

    static long[] everySubset(int[] a) {
        long[] want = new long[a.length + 1];
        for (int chosen = 1; chosen < 1 << a.length; chosen++) {
            int and = -1;
            for (int i = 0; i < a.length; i++) if ((chosen >> i & 1) == 1) and &= a[i];
            want[and]++;
        }
        return want;
    }

    static long[] byGroups(int[] a) {
        Map<Integer, Integer> groups = new HashMap<>();
        for (int v : a) groups.merge(v, 1, Integer::sum);
        Map<Integer, Long> ways = new HashMap<>();
        for (Map.Entry<Integer, Integer> g : groups.entrySet()) {
            long some = power(g.getValue()) - 1;            // non-empty choices among the equal values
            Map<Integer, Long> after = new HashMap<>(ways);
            after.merge(g.getKey(), some, (p, q) -> (p + q) % MOD);
            for (Map.Entry<Integer, Long> w : ways.entrySet()) {
                after.merge(w.getKey() & g.getKey(), w.getValue() * some % MOD, (p, q) -> (p + q) % MOD);
            }
            ways = after;
        }
        long[] want = new long[a.length + 1];
        for (Map.Entry<Integer, Long> w : ways.entrySet()) want[w.getKey()] = (w.getValue() % MOD + MOD) % MOD;
        return want;
    }

    /** Subsets whose AND is k, by inclusion-exclusion over the bits that k does not have. */
    static long byScan(int[] a, int k, int full) {
        long sum = 0;
        for (int m = k; m <= full; m++) {
            if ((m & k) != k) continue;
            int around = 0;
            for (int v : a) if ((v & m) == m) around++;
            long subsets = power(around) - 1;
            sum += Integer.bitCount(m ^ k) % 2 == 0 ? subsets : -subsets;
        }
        return (sum % MOD + MOD) % MOD;
    }

    static void check(int... a) throws Exception {
        int n = a.length;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad n: " + n);
        for (int v : a) if (v < 0 || v > n) throw new IllegalStateException("bad value: " + v);
        if (n > limit) return;
        int[] got = answer(n, a);
        if (got.length != n + 1) throw new AssertionError("expected " + (n + 1) + " numbers, got " + got.length);
        long[] want = null;
        if (n <= 14) want = everySubset(a);
        else if (Arrays.stream(a).distinct().count() <= 40 || n <= 300) want = byGroups(a);
        long total = 0;
        for (int k = 0; k <= n; k++) {
            if (got[k] < 0 || got[k] >= MOD) throw new AssertionError("not a remainder: " + got[k]);
            if (want != null && want[k] != got[k]) {
                throw new AssertionError("n = " + n + ", k = " + k + ": expected " + want[k] + " but got " + got[k]);
            }
            total += got[k];
        }
        if (total % MOD != (power(n) - 1 + MOD) % MOD) throw new AssertionError("wrong total for n = " + n);
        if (want == null) {
            int full = Integer.highestOneBit(n) * 2 - 1, tried = 0;
            for (int k = n; k >= 0 && tried < 12; k--) {
                if (Integer.bitCount(full ^ k) > 6) continue;
                if (n > 20_000 && k % 97 != 0) continue;    // spread the scans over more values of k
                tried++;
                long exact = byScan(a, k, full);
                if (exact != got[k]) {
                    throw new AssertionError("n = " + n + ", k = " + k + ": expected " + exact + " but got " + got[k]);
                }
            }
            if (tried < 5) throw new IllegalStateException("too few values of k were checked");
        }
        cases++;
    }

    static void expect(int[] a, int... want) throws Exception {
        long[] reference = byGroups(a);
        if (want.length != a.length + 1) throw new IllegalStateException("bad expected values");
        for (int k = 0; k < want.length; k++) {
            if (reference[k] != want[k]) throw new IllegalStateException("bad expected value for k = " + k);
        }
        check(a);
    }

    static void refuse(int... a) throws Exception {
        try {
            check(a);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] random(Random random, int n, int low, int high) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = low + random.nextInt(high - low + 1);
        return a;
    }

    static int[] same(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("choose")) limit = 16;
            if (m.getName().equals("withOneMore")) limit = 1_100;
            if (m.getName().equals("subtractLarger")) limit = 20_000;
        }
        refuse();
        refuse(2);
        refuse(1, -1);
        refuse(1, 2, 4);
        refuse(new int[200_001]);

        expect(new int[] {3, 1, 3, 4}, 7, 4, 0, 3, 1);                             // the CSES example
        expect(new int[] {3, 1, 3}, 0, 4, 0, 3);                                   // Example 2
        // Edge cases
        expect(new int[] {0}, 1, 0);
        expect(new int[] {1}, 0, 1);
        expect(new int[] {0, 0}, 3, 0, 0);
        expect(new int[] {2, 2}, 0, 0, 3);
        expect(new int[] {1, 2}, 1, 1, 1);
        expect(new int[] {3, 3, 3}, 0, 0, 0, 7);
        expect(new int[] {4, 4, 4, 4}, 0, 0, 0, 0, 15);
        // The official CSES tests, with their expected outputs
        expect(new int[] {7, 2, 10, 3, 0, 9, 9, 0, 7, 3}, 909, 45, 47, 12, 0, 0, 0, 3, 3, 3, 1);
        expect(new int[] {
            20, 83, 45, 47, 100, 22, 44, 3, 68, 65, 12, 70, 89, 50, 67, 7, 18, 14, 40, 5,
            66, 50, 17, 34, 17, 22, 44, 1, 40, 52, 54, 27, 34, 93, 13, 14, 75, 18, 38, 27,
            79, 93, 47, 7, 24, 94, 55, 20, 83, 58, 31, 46, 20, 83, 96, 10, 77, 12, 33, 53,
            21, 73, 95, 4, 44, 8, 39, 26, 28, 6, 0, 86, 76, 13, 94, 52, 42, 15, 20, 29,
            9, 50, 60, 71, 79, 40, 66, 13, 33, 36, 89, 34, 28, 58, 2, 19, 19, 59, 5, 97
        },
            313876588, 708993901, 736956429, 8380095, 187844854, 16740162, 16768346, 3945, 939491991, 8352024,
            2090022, 1881, 536832547, 32558, 3934, 115, 142405835, 1045104, 33550558, 1997,
            8386787, 218, 482, 3, 521213, 940, 974, 27, 961, 22,
            6, 2, 179569941, 937, 130568, 11, 130594, 42, 106, 11,
            32381, 4, 110, 3, 243, 4, 4, 3, 3771, 2,
            244, 1, 57, 2, 2, 1, 7, 0, 6, 1,
            1, 0, 0, 0, 134030117, 129285, 31894, 474, 15567, 56,
            208, 8, 6624, 928, 24, 8, 406, 50, 18, 6,
            1566, 210, 98, 14, 24, 0, 8, 0, 72, 24,
            0, 0, 18, 6, 6, 1, 5, 1, 0, 0,
            1);

        Random random = new Random(3141);
        for (int t = 0; t < 400; t++) {
            int n = 1 + random.nextInt(11);
            check(random(random, n, random.nextInt(n + 1), n));
        }
        for (int t = 0; t < 60; t++) {
            int n = 1 + random.nextInt(300);
            check(random(random, n, random.nextInt(n + 1), n));
        }
        // Around 2^30 and the modulus, and around powers of two for the array size
        for (int n : new int[] {29, 30, 31, 32, 63, 64, 1000, 1023, 1024}) {
            check(same(n, n));
            check(same(n, 0));
            check(random(random, n, 0, n));
            check(random(random, n, n - n / 8, n));
        }
        check(random(random, 20_000, 15_000, 20_000));
        // The largest arrays
        check(random(random, 200_000, 0, 200_000));
        check(random(random, 200_000, 190_000, 200_000));
        check(random(random, 131_071, 100_000, 131_071));
        check(random(random, 131_072, 100_000, 131_072));
        check(same(200_000, 0));
        check(same(200_000, 131_071));
        check(same(200_000, 200_000));
        int[] all = new int[200_000];
        for (int i = 0; i < all.length; i++) all[i] = i + 1;
        check(all);
        System.out.println("PASS " + cases + " cases");
    }
}
