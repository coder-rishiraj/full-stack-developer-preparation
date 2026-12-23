import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Sliding Window Inversions page (run by `npm run problems:verify`).
 * Windows with up to 100 values are compared with a plain count of all pairs. Larger inputs are compared with a
 * count that keeps the values in blocks of ranks, which shares no code with the page, or with a known formula.
 * Slow programs are recognised by the name of a helper method and only get inputs they can finish:
 * "allPairs" up to 20 million compared pairs, "largerBefore" up to 100 million compared values, and "atMost"
 * (the sorted window) n * k up to 2 billion. The others also get n = 200,000 with every kind of window.
 */
class Tests {
    static int cases = 0;
    static double mostPairs = Double.MAX_VALUE, mostScans = Double.MAX_VALUE, mostMoves = Double.MAX_VALUE;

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

    static long[] plain(int[] x, int k) {
        long[] res = new long[x.length - k + 1];
        for (int l = 0; l < res.length; l++) {
            for (int j = l; j < l + k; j++) for (int i = l; i < j; i++) if (x[i] > x[j]) res[l]++;
        }
        return res;
    }

    /** Counts per value and per block of 512 values. */
    static long[] blocks(int[] x, int k) {
        int n = x.length;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> Integer.compare(x[a], x[b]));
        int[] id = new int[n];
        for (int i = 1; i < n; i++) id[order[i]] = id[order[i - 1]] + (x[order[i]] == x[order[i - 1]] ? 0 : 1);
        int[] one = new int[n], block = new int[n / 512 + 1];
        long[] res = new long[n - k + 1];
        long now = 0;
        for (int j = 0; j < n; j++) {
            now += larger(one, block, id[j]);
            one[id[j]]++;
            block[id[j] / 512]++;
            if (j < k - 1) continue;
            res[j - k + 1] = now;
            int gone = id[j - k + 1];
            one[gone]--;
            block[gone / 512]--;
            now -= k - 1 - larger(one, block, gone) - one[gone];
        }
        return res;
    }

    static int larger(int[] one, int[] block, int v) {
        int sum = 0;
        for (int b = v / 512 + 1; b < block.length; b++) sum += block[b];
        for (int u = v + 1; u < one.length && u / 512 == v / 512; u++) sum += one[u];
        return sum;
    }

    static void check(int[] x, int k, long[] want) throws Exception {
        int n = x.length;
        if (n < 1 || n > 200_000 || k < 1 || k > n) throw new IllegalStateException("bad size: " + n + " " + k);
        for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        if (want.length != n - k + 1) throw new IllegalStateException("bad number of expected values");
        double pairs = (n - k + 1.0) * k * (k - 1.0) / 2;
        if (pairs > mostPairs || 2.0 * n * k > mostScans || 1.0 * n * k > mostMoves) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(k).append('\n');
        for (int v : x) in.append(v).append(' ');
        String[] got = run(in.append('\n').toString()).trim().split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int l = 0; l < want.length; l++) {
            if (!got[l].equals("" + want[l])) {
                throw new AssertionError("n = " + n + ", k = " + k + ", window " + (l + 1) + ": expected " + want[l] + " but got " + got[l]
                        + (n <= 20 ? " for " + Arrays.toString(x) : ""));
            }
        }
        cases++;
    }

    static void check(int[] x, int k) throws Exception {
        long[] want = blocks(x, k);
        if (k <= 100 && x.length <= 2000 && !Arrays.equals(want, plain(x, k))) throw new IllegalStateException("the reference is wrong");
        check(x, k, want);
    }

    static void example(int[] x, int k, long... expected) throws Exception {
        if (!Arrays.equals(plain(x, k), expected)) throw new IllegalStateException("bad expected values");
        check(x, k, expected);
    }

    static void refuse(int[] x, int k) throws Exception {
        try {
            check(x, k, new long[Math.max(0, x.length - k + 1)]);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("allPairs")) mostPairs = 20e6;
            if (m.getName().equals("largerBefore")) mostScans = 100e6;
            if (m.getName().equals("atMost")) mostMoves = 2e9;
        }
        refuse(new int[] {1, 2}, 3);
        refuse(new int[] {1, 2}, 0);
        refuse(new int[] {0, 2}, 1);
        refuse(new int[] {1_000_000_001}, 1);
        refuse(new int[0], 1);

        // Examples, dry runs and edge cases of the page
        example(new int[] {1, 2, 3, 2, 5, 2, 4, 4}, 3, 0, 1, 1, 1, 2, 0);
        example(new int[] {4, 4, 2, 3, 1}, 4, 4, 5);
        example(new int[] {7}, 1, 0);
        example(new int[] {3, 1, 2, 5, 4}, 1, 0, 0, 0, 0, 0);
        example(new int[] {4, 3, 2, 1}, 4, 6);
        example(new int[] {5, 5, 5, 5}, 2, 0, 0, 0);
        example(new int[] {1, 2, 3, 4, 5}, 3, 0, 0, 0);
        example(new int[] {1_000_000_000, 1, 1_000_000_000}, 2, 1, 0);
        example(new int[] {9, 8}, 2, 1);

        // Every array of up to 5 values from 1..4, with every window size
        for (int n = 1; n <= 5; n++) {
            for (int code = 0; code < 1 << (2 * n); code++) {
                int[] x = new int[n];
                for (int i = 0; i < n; i++) x[i] = 1 + (code >> (2 * i) & 3);
                for (int k = 1; k <= n; k++) check(x, k);
            }
        }
        Random random = new Random(3223);
        for (int round = 0; round < 1500; round++) {
            int n = 1 + random.nextInt(60), most = round % 3 == 0 ? 3 : round % 3 == 1 ? 30 : 1_000_000_000;
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
            check(x, 1 + random.nextInt(n));
        }
        for (int k : new int[] {1, 2, 99, 1000, 1999, 2000}) {
            int[] x = new int[2000];
            for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(k % 2 == 0 ? 500 : 1_000_000_000);
            check(x, k);
        }

        // The largest size: falling, rising, all equal (known answers), then random
        int n = 200_000;
        int[] falling = new int[n], rising = new int[n], equal = new int[n], any = new int[n], few = new int[n];
        for (int i = 0; i < n; i++) {
            falling[i] = 1_000_000_000 - i;
            rising[i] = i + 1;
            equal[i] = 1_000_000_000;
            any[i] = 1 + random.nextInt(1_000_000_000);
            few[i] = 1 + random.nextInt(10);
        }
        for (int k : new int[] {1, 5000, 100_000, 200_000}) {
            long[] all = new long[n - k + 1];
            Arrays.fill(all, k * (k - 1L) / 2);             // k = 200,000: 19,999,900,000
            check(falling, k, all);
            check(rising, k, new long[n - k + 1]);
            check(equal, k, new long[n - k + 1]);
        }
        check(any, 5000);
        check(any, 133_333);
        check(few, 100_000);
        System.out.println("PASS " + cases + " cases");
    }
}
