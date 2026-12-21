import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Sliding Window Distinct Values page
 * (run by `npm run problems:verify`).
 *
 * Expected outputs come from reference(), which recounts every window with a HashSet: written
 * here independently of the page. The page's recount alternative is O(n * k); it is recognised by
 * its method `distinctByRecount`, and for it the n = 2 * 10^5 cases with a large window are
 * replaced by n = 5,000 (k = 2,500), so every block finishes in a few seconds.
 */
class Tests {
    static final boolean SLOW = declares("distinctByRecount");

    public static void main(String[] args) throws Exception {
        // The guard rejects inputs that break the statement.
        expectInvalid("3 4\n1 2 3\n");                     // k > n
        expectInvalid("3 0\n1 2 3\n");                     // k = 0
        expectInvalid("3 2\n1 2\n");                       // a value missing
        expectInvalid("3 2\n1 0 3\n");                     // x_i >= 1
        expectInvalid("3 2\n1 1000000001 3\n");            // x_i <= 10^9

        // The CSES example (also the dry run of every approach).
        check("8 3\n1 2 3 2 5 2 2 2\n", "3 2 3 2 2 1");
        // The official CSES test stored with the site (public/tests/cses/<id>.json).
        check("100 10\n10 9 6 10 10 3 6 7 6 5 7 4 6 2 7 7 2 9 6 7 7 5 1 6 10 2 8 4 3 6 10 8 10 5 4 9 2 9 10 10 1 2 7 10 1 1 4 4 2 5 4 8 10 6 1 10 6 7 10 4 9 1 9 5 4 10 3 9 9 9 3 1 8 10 8 1 9 8 9 6 9 10 5 5 2 3 1 3 6 2 4 8 9 5 1 9 3 7 6 10\n",
              "6 6 6 6 7 6 5 5 6 6 5 5 5 6 6 7 7 8 8 9 9 8 7 6 7 7 7 8 8 7 6 7 6 7 6 5 5 6 5 5 6 6 7 6 7 7 7 7 8 7 6 7 6 6 7 7 7 7 6 6 6 6 6 7 6 5 5 5 5 5 6 5 5 6 6 7 7 8 7 7 7 7 7 8 8 8 8 8 9 9 9");

        // Edge cases from section 3 of the page.
        check("1 1\n7\n", "1");                            // n = 1
        check("5 1\n4 4 9 4 1\n", "1 1 1 1 1");            // k = 1: every window has one value
        check("5 5\n4 4 9 4 1\n", "3");                    // k = n: one window
        check("6 3\n8 8 8 8 8 8\n", "1 1 1 1");            // all equal
        check("6 3\n1 2 3 4 5 6\n", "3 3 3 3");            // all different
        check("4 2\n1000000000 1 1000000000 1000000000\n", "2 2 1");   // the largest values
        check("4 2\n5 7 5 7\n", "2 2 2");                  // a value leaves while another copy enters
        check("6 4\n2 2 3 2 2 3\n", "2 2 2");              // a value whose last copy never leaves
        check("3 2\n1 2 1\n", "2 2");                      // a value comes back after leaving
        check("4 2\n1 1 2 2\n", "1 2 1");                  // section 11: the bugs print 1 2 2 and 1 1 0

        // Random small inputs against the reference.
        Random rnd = new Random(20261222L);
        for (int t = 0; t < 2000; t++) {
            int n = 1 + rnd.nextInt(40);
            int k = 1 + rnd.nextInt(n);
            int hi = t % 3 == 0 ? 3 : t % 3 == 1 ? n : 1_000_000_000;
            check(k, random(n, 1, hi, rnd));
        }

        // Largest n = 2 * 10^5.
        int n = 200_000;
        check(50, random(n, 1, 1_000_000_000, rnd));      // small window: the reference is fast
        check(1, random(n, 1, 1_000_000_000, rnd));
        if (SLOW) {
            check(2_500, random(5_000, 1, 1_000_000_000, rnd));
            check(2_500, random(5_000, 1, 50, rnd));
            check(5_000, random(5_000, 1, 1_000_000_000, rnd));
        } else {
            int[] same = new int[n];
            Arrays.fill(same, 1_000_000_000);
            check(input(n / 2, same), repeat("1", n - n / 2 + 1));
            int[] diff = new int[n];
            for (int i = 0; i < n; i++) diff[i] = i + 1;
            check(input(n / 2, diff), repeat(String.valueOf(n / 2), n - n / 2 + 1));
            check(input(n, diff), String.valueOf(n));
            int[] period = new int[n];                    // period 1000: every window of 10^5 holds 1000 values
            for (int i = 0; i < n; i++) period[i] = 1 + i % 1000;
            check(input(n / 2, period), repeat("1000", n - n / 2 + 1));
            // A large random window, checked against a second, independent counting pass.
            int[] a = random(n, 1, 100_000, rnd);
            check(input(n / 2, a), join(slidingReference(a, n / 2)));
        }
        System.out.println("PASS " + cases + " cases");
    }

    static String repeat(String s, int times) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < times; i++) sb.append(s).append(' ');
        return sb.toString();
    }

    /** Recounts every window with a HashSet: O(n * k). */
    static int[] reference(int[] a, int k) {
        int[] r = new int[a.length - k + 1];
        for (int s = 0; s + k <= a.length; s++) {
            Set<Integer> set = new HashSet<>();
            for (int i = s; i < s + k; i++) set.add(a[i]);
            r[s] = set.size();
        }
        return r;
    }

    /** For values up to 10^5 only: a count array indexed by value, slid across. */
    static int[] slidingReference(int[] a, int k) {
        int[] cnt = new int[100_001];
        int[] r = new int[a.length - k + 1];
        int d = 0;
        for (int i = 0; i < a.length; i++) {
            if (cnt[a[i]]++ == 0) d++;
            if (i >= k && --cnt[a[i - k]] == 0) d--;
            if (i >= k - 1) r[i - k + 1] = d;
        }
        return r;
    }

    /** The guard: rejects a test case that breaks the statement's limits. */
    static void validate(String in) {
        String[] t = in.trim().split("\\s+");
        if (t.length < 2) throw new IllegalArgumentException("missing n and k");
        long n = Long.parseLong(t[0]), k = Long.parseLong(t[1]);
        if (k < 1 || k > n || n > 200_000) throw new IllegalArgumentException("need 1 <= k <= n <= 2 * 10^5");
        if (t.length != n + 2) throw new IllegalArgumentException("expected " + n + " values");
        for (int i = 2; i < t.length; i++) {
            long x = Long.parseLong(t[i]);
            if (x < 1 || x > 1_000_000_000) throw new IllegalArgumentException("value out of range: " + x);
        }
    }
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

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    static String input(int k, int[] a) {
        StringBuilder sb = new StringBuilder();
        sb.append(a.length).append(' ').append(k).append('\n');
        for (int i = 0; i < a.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(a[i]);
        }
        return sb.append('\n').toString();
    }

    static String join(int[] r) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < r.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(r[i]);
        }
        return sb.toString();
    }

    /** Runs the program and compares its output with the expected one, token by token. */
    static void check(String in, String expected) throws Exception {
        validate(in);
        String got = run(in).trim();
        String[] g = got.isEmpty() ? new String[0] : got.split("\\s+");
        String[] e = expected.trim().split("\\s+");
        if (!Arrays.equals(g, e)) {
            String shown = in.length() > 200 ? in.substring(0, 200) + "..." : in;
            String gs = got.length() > 200 ? got.substring(0, 200) + "..." : got;
            String es = expected.length() > 200 ? expected.substring(0, 200) + "..." : expected;
            throw new AssertionError("input:\n" + shown + "\nexpected: " + es + "\ngot:      " + gs);
        }
        cases++;
    }

    /** Checks the program against the brute-force reference. */
    static void check(int k, int[] a) throws Exception {
        check(input(k, a), join(reference(a, k)));
    }

    static void expectInvalid(String in) {
        try {
            validate(in);
        } catch (IllegalArgumentException expected) {
            cases++;
            return;
        }
        throw new AssertionError("an invalid test case was accepted:\n" + in);
    }

    static int[] random(int n, int lo, int hi, Random rnd) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = lo + (int) (rnd.nextDouble() * ((double) hi - lo + 1));
        return a;
    }
}
