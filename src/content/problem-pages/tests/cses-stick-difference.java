import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Stick Difference page (run by `npm run problems:verify`).
 * There is one right answer per number of cuts. For small sticks, the test compares with its own brute force, which knows
 * nothing about "nearly equal parts": it adds the sticks one by one and splits each one in every possible way.
 * For large inputs it compares with a direct formula for a few k: for every longest length that matters, the best shortest
 * length is found by binary search on the number of possible parts.
 * Slow rungs: the program that tries all numbers of parts (method "choose") and the one that tries all pairs of limits
 * (method "tryLimits") get only sticks up to 40. The program that compares all stops (method "tryAll") gets up to
 * 3,000 cuts. The last one gets 100,000 sticks and 200,000 cuts.
 */
class Tests {
    static int cases = 0;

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

    static void guard(int m, int... a) {
        if (a.length < 1 || a.length > 100_000 || m < 1 || m > 200_000) throw new IllegalStateException("bad size");
        long places = 0;
        for (int v : a) {
            if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad length");
            places += v - 1;
        }
        if (places < m) throw new IllegalStateException("too many cuts");
    }

    static void expectBad(int m, int... a) {
        try {
            guard(m, a);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted " + Arrays.toString(a));
    }

    static int[] answer(int m, int... a) throws Exception {
        guard(m, a);
        StringBuilder input = new StringBuilder().append(a.length).append(' ').append(m).append('\n');
        for (int v : a) input.append(v).append(' ');
        String[] out = run(input.append('\n').toString()).trim().split("\\s+");
        cases++;
        if (out.length != m) throw new AssertionError(name(a) + ": expected " + m + " numbers, got " + out.length);
        return Arrays.stream(out).mapToInt(Integer::parseInt).toArray();
    }

    static String name(int[] a) {
        return a.length <= 12 ? Arrays.toString(a) : "n = " + a.length;
    }

    /** can[low][high][k]: all pieces have lengths from low to high, with k cuts. Splits every stick in all ways. */
    static int[] brute(int m, int... a) {
        int top = Arrays.stream(a).max().getAsInt();
        int[] best = new int[m];
        Arrays.fill(best, Integer.MAX_VALUE);
        for (int low = 1; low <= top; low++) {
            for (int high = low; high <= top; high++) {
                boolean[] can = new boolean[m + 1];
                can[0] = true;
                for (int v : a) {
                    boolean[][] piece = new boolean[v + 1][m + 2];      // piece[length][parts]
                    piece[0][0] = true;
                    for (int length = 1; length <= v; length++) {
                        for (int last = low; last <= Math.min(high, length); last++) {
                            for (int parts = 1; parts <= m + 1; parts++) piece[length][parts] |= piece[length - last][parts - 1];
                        }
                    }
                    boolean[] next = new boolean[m + 1];
                    for (int k = 0; k <= m; k++) {
                        for (int parts = 1; can[k] && k + parts - 1 <= m; parts++) next[k + parts - 1] |= piece[v][parts];
                    }
                    can = next;
                }
                for (int k = 1; k <= m; k++) if (can[k]) best[k - 1] = Math.min(best[k - 1], high - low);
            }
        }
        return best;
    }

    static void check(int[] want, int m, int... a) throws Exception {
        int[] got = answer(m, a);
        if (!Arrays.equals(got, want)) {
            throw new AssertionError(name(a) + ", m = " + m + ": expected " + Arrays.toString(want) + " but got " + Arrays.toString(got));
        }
    }

    static void small(int m, int... a) throws Exception {
        check(brute(m, a), m, a);
    }

    /** The largest low so that all sticks can be cut into at least total parts, each with atLeast[i] parts possible. */
    static int bestLow(int[] a, int high, long total) {
        int lo = 0, hi = high;                              // lo works (0 = no plan), hi + 1 doesn't
        while (lo < hi) {
            int mid = lo + (hi - lo + 1) / 2;
            long most = 0;
            boolean ok = true;
            for (int v : a) {
                int need = (v - 1) / high + 1, can = v / mid;
                if (can < need) ok = false;
                most += can;
            }
            if (ok && most >= total) lo = mid;
            else hi = mid - 1;
        }
        return lo;
    }

    /** The answer for one k: tries every longest length that one of the sticks can really have. */
    static int direct(int[] a, int k) {
        int best = Integer.MAX_VALUE;
        for (int v : a) {
            for (int parts = 1; parts <= Math.min(v, k + 1); parts++) {
                int high = (v - 1) / parts + 1;
                long fewest = 0;
                for (int w : a) fewest += (w - 1) / high + 1;
                if (fewest > a.length + k) break;           // smaller lengths need even more parts
                int low = bestLow(a, high, a.length + k);
                if (low > 0) best = Math.min(best, high - low);
            }
        }
        return best;
    }

    static void some(int m, int[] a, int... ks) throws Exception {
        int[] got = answer(m, a);
        for (int k : ks) {
            int want = direct(a, k);
            if (got[k - 1] != want) throw new AssertionError(name(a) + ", k = " + k + ": expected " + want + " but got " + got[k - 1]);
        }
    }

    public static void main(String[] args) throws Exception {
        boolean slow = false, square = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("choose") || m.getName().equals("tryLimits")) slow = true;
            if (m.getName().equals("tryAll")) square = true;
        }
        expectBad(1, 1);
        expectBad(4, 2, 3, 1);
        expectBad(0, 5);
        expectBad(1, 1_000_000_001);

        check(new int[]{2, 1, 2}, 3, 7, 3, 2);              // the official example
        small(5, 2, 3, 3);
        small(10, 8, 7, 9, 6, 10);
        small(5, 6);
        small(1, 2);
        small(4, 5);
        small(3, 1, 1, 4);
        small(12, 5, 5, 5);
        small(8, 10, 29);
        small(7, 4, 13);
        for (int x = 1; x <= 9; x++) {                      // all sets of up to 3 sticks with lengths up to 9
            if (x > 1) small(x - 1, x);
            for (int y = 1; y <= x; y++) {
                if (x + y > 2) small(x + y - 2, x, y);
                for (int z = 1; z <= y; z++) if (x + y + z > 3) small(x + y + z - 3, x, y, z);
            }
        }
        Random random = new Random(3401);
        for (int round = 0; round < 60; round++) {
            int n = 1 + random.nextInt(4), top = 2 + random.nextInt(24), sum = 0;
            int[] a = new int[n];
            for (int i = 0; i < n; i++) sum += a[i] = 2 + random.nextInt(top);
            small(Math.min(sum - n, 12), a);
        }
        if (!slow) {
            for (int round = 0; round < 60; round++) {
                int n = 1 + random.nextInt(8), max = round % 2 == 0 ? 1_000_000_000 : 50 + random.nextInt(1000);
                int[] a = new int[n];
                for (int i = 0; i < n; i++) a[i] = Math.max(max / (round % 3 == 0 ? 1 : 1 + random.nextInt(30)) - random.nextInt(20), 35);
                int m = 30;
                some(m, a, 1, 2, 3, 5, 8, 12, 15, 20, 25, 29, 30);
            }
            int n = square ? 2000 : 100_000, m = square ? 3000 : 200_000;
            int[] a = new int[n];
            Arrays.fill(a, 1_000_000_000);
            int[] got = answer(m, a);
            for (int k = 1; k <= m; k++) {
                // k < n: a whole stick and half a stick. After n more cuts, all are halves, then thirds appear.
                int want = k < n ? 500_000_000 : k == n ? 0 : k < 2 * n ? 500_000_000 - 333_333_333 : 1;
                if (k <= 2 * n && got[k - 1] != want) throw new AssertionError("equal sticks, k = " + k + ": " + got[k - 1]);
            }
            got = answer(m, 1_000_000_000);
            for (int k = 1; k <= m; k++) {
                if (got[k - 1] != (1_000_000_000 % (k + 1) == 0 ? 0 : 1)) throw new AssertionError("one stick, k = " + k);
            }
            for (int i = 0; i < n; i++) a[i] = 1 + random.nextInt(1_000_000_000);
            answer(m, a);
            for (int i = 0; i < n; i++) a[i] = 3;
            got = answer(m, a);
            if (got[n - 1] != 1 || square == (got[m - 1] == 0)) throw new AssertionError("sticks of length 3");
        }
        System.out.println("PASS " + cases + " cases");
    }
}
