import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Reading Books page (run by `npm run problems:verify`).
 * Expected times come from the page, from the official tests and from a brute force that decides
 * for each unit of time what the two readers do (n up to 4, small times). The formula is compared
 * with that brute force first, then used for large inputs.
 * The slow rung gets smaller inputs: the search over all orders of the readings (method
 * "tryNextReading") can place (2n)! sequences and stops at n = 5. The others run up to n = 200,000.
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

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static String line(int[] a) {
        StringBuilder in = new StringBuilder().append(a.length).append('\n');
        for (int v : a) in.append(v).append(' ');
        return in.append('\n').toString();
    }

    static void compare(String input, long expected) throws Exception {
        String got = run(input).trim();
        if (!got.equals(Long.toString(expected))) {
            String shown = input.length() <= 200 ? input.replace('\n', '|') : input.substring(0, 200) + "...";
            throw new AssertionError(shown + ": expected " + expected + ", got " + got);
        }
        cases++;
    }

    static int[] equal(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    static int[] random(Random random, int n, int max) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = 1 + random.nextInt(max);
        return a;
    }

    static void check(int[] a, long expected) throws Exception {
        if (a.length < 1 || a.length > 200_000) throw new IllegalStateException("bad test case: n = " + a.length);
        for (int v : a) {
            if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad test case: value " + v);
        }
        if (has("tryNextReading") && a.length > 5) return;
        compare(line(a), expected);
    }

    /**
     * Independent brute force: walks through the states second by second. A state is (books started by each
     * reader, current book and seconds left for each reader). -1 stands for "not reading".
     */
    static int secondBySecond(int[] t) {
        java.util.Set<String> now = new java.util.HashSet<>();
        now.add("0,0,-1,0,-1,0");
        int full = (1 << t.length) - 1;
        for (int time = 0; ; time++) {
            java.util.Set<String> next = new java.util.HashSet<>();
            for (String state : now) {
                int[] s = Arrays.stream(state.split(",")).mapToInt(Integer::parseInt).toArray();
                if (s[0] == full && s[1] == full && s[2] < 0 && s[4] < 0) return time;
                for (int k = -1; k < t.length; k++) {
                    if (s[2] >= 0 ? k != s[2] : k >= 0 && (s[0] >> k & 1) == 1) continue;
                    for (int j = -1; j < t.length; j++) {
                        if (s[4] >= 0 ? j != s[4] : j >= 0 && (s[1] >> j & 1) == 1) continue;
                        if (k >= 0 && k == j) continue;      // one book, two readers
                        int kLeft = k < 0 ? 0 : (s[2] >= 0 ? s[3] : t[k]) - 1;
                        int jLeft = j < 0 ? 0 : (s[4] >= 0 ? s[5] : t[j]) - 1;
                        next.add((k < 0 ? s[0] : s[0] | 1 << k) + "," + (j < 0 ? s[1] : s[1] | 1 << j) + ","
                                + (kLeft == 0 ? -1 : k) + "," + kLeft + "," + (jLeft == 0 ? -1 : j) + "," + jLeft);
                    }
                }
            }
            now = next;
        }
    }

    static long formula(int[] t) {
        long sum = 0, longest = 0;
        for (int v : t) {
            sum += v;
            longest = Math.max(longest, v);
        }
        return sum > 2 * longest ? sum : 2 * longest;
    }

    static void rejects(int... a) throws Exception {
        try {
            check(a, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    public static void main(String[] args) throws Exception {
        rejects();
        rejects(3, 0);
        rejects(1_000_000_001);
        rejects(new int[200_001]);
        rejects(equal(200_001, 1));

        // The examples and the inputs traced on the page
        check(new int[] {2, 8, 3}, 16);
        check(new int[] {3, 5, 4, 2}, 14);
        check(new int[] {2, 3}, 6);
        check(new int[] {5}, 10);
        check(new int[] {4, 4}, 8);
        check(new int[] {2, 2, 2}, 6);
        check(new int[] {2, 5, 3}, 10);
        check(new int[] {1_000_000_000}, 2_000_000_000L);
        check(new int[] {1_000_000_000, 1_000_000_000, 1_000_000_000}, 3_000_000_000L);
        // Official tests stored with the site
        check(equal(10, 1), 10);
        check(new int[] {1, 1, 1, 1_000_000_000, 1, 1, 1, 1, 1, 1}, 2_000_000_000L);
        check(new int[] {1604, 1666, 1399, 697, 922, 1328, 1601, 808, 1189, 11215}, 22_430);
        check(new int[] {525444, 634998, 619746, 197023, 43881, 618674, 652923, 675599, 407471, 577298}, 4_953_057);
        check(new int[] {453230507}, 906_461_014);
        check(equal(5, 1000), 5_000);
        check(new int[] {1, 2, 3, 4, 5, 6, 9, 8, 7, 16}, 61);
        check(new int[] {7, 6, 4}, 17);
        check(new int[] {1, 1, 10_000}, 20_000);

        Random random = new Random(7);
        for (int t = 0; t < 150; t++) {
            int[] a = random(random, 1 + random.nextInt(t < 20 ? 4 : 3), 1 + random.nextInt(5));
            long brute = secondBySecond(a);
            if (brute != formula(a)) throw new IllegalStateException("the formula is wrong for " + Arrays.toString(a));
            check(a, brute);
        }
        for (int t = 0; t < 300; t++) {
            int[] a = random(random, 1 + random.nextInt(t < 60 ? 4 : 300), t % 2 == 0 ? 20 : 1_000_000_000);
            if (t % 3 == 0) a[random.nextInt(a.length)] = 1_000_000_000;
            check(a, formula(a));
        }

        // Large: the longest book first, last and in the middle; all equal at the upper limit
        check(equal(200_000, 1_000_000_000), 200_000_000_000_000L);
        for (int at : new int[] {0, 77_777, 199_999}) {
            int[] a = equal(200_000, 1);
            a[at] = 1_000_000_000;
            check(a, 2_000_000_000L);
            a[at] = 199_999;                                 // sum and twice the longest meet
            check(a, 399_998);
            a[at] = 200_000;
            check(a, 400_000);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
