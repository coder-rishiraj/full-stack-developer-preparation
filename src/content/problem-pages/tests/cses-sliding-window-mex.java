import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tests for every "public class Main" on the Sliding Window Mex page
 * (run by `npm run problems:verify`).
 *
 * Expected outputs come from reference(), which puts every window in a HashSet and counts up from
 * 0: written here independently of the page. The page's recount alternative is O(n * k); it is
 * recognised by its method `mexByRecount`, and for it the n = 2 * 10^5 cases with a large window
 * are replaced by n = 5,000 (k = 2,500). The walking-pointer alternative (method `climb`) is
 * O(n * k) only on inputs built against it (about n * k / 16 steps on the pattern in
 * adversarial()); for it that pattern runs with k = 1,000 at n = 2 * 10^5, and the
 * n = 2 * 10^5, k = 10^5 version is skipped (it is timed on the page instead).
 */
class Tests {
    static final boolean SLOW = declares("mexByRecount");
    static final boolean POINTER = declares("climb");

    public static void main(String[] args) throws Exception {
        // The guard rejects inputs that break the statement.
        expectInvalid("3 4\n0 1 2\n");                     // k > n
        expectInvalid("3 0\n0 1 2\n");                     // k = 0
        expectInvalid("3 2\n0 1\n");                       // a value missing
        expectInvalid("3 2\n0 -1 3\n");                    // x_i >= 0
        expectInvalid("3 2\n0 1000000001 3\n");            // x_i <= 10^9

        // The CSES example (also the dry run of every approach).
        check("8 3\n1 2 1 0 5 1 1 0\n", "0 3 2 2 0 2");
        // The official CSES test stored with the site (public/tests/cses/<id>.json).
        check("100 5\n4 4 5 2 4 4 5 1 2 3 5 2 2 3 5 1 5 2 0 3 5 3 0 4 5 5 2 3 3 5 2 5 0 2 4 0 3 1 1 2 5 5 4 3 4 2 1 4 0 5 4 4 4 0 0 3 5 4 0 5 0 5 1 1 0 2 1 3 5 4 2 0 4 2 3 4 1 4 0 4 5 5 2 1 4 1 4 4 4 1 5 0 5 3 5 5 4 3 0 4\n",
              "0 0 0 0 0 0 0 0 0 0 0 0 0 0 3 4 1 1 1 1 1 1 1 0 0 0 0 0 1 1 1 1 1 5 2 4 0 0 0 0 0 0 0 0 3 3 2 1 1 1 1 1 1 1 1 1 1 1 2 2 2 3 3 4 4 0 0 1 1 1 1 1 0 0 2 2 2 1 1 0 0 0 0 0 0 0 0 2 2 2 1 1 0 0 1 1");

        // Edge cases from section 3 of the page.
        check("1 1\n0\n", "1");                            // n = 1, the value 0
        check("1 1\n5\n", "0");                            // n = 1, no 0
        check("4 1\n0 3 0 1\n", "1 0 1 0");                // k = 1: 1 if the value is 0, else 0
        check("3 3\n0 1 2\n", "3");                        // k = n and the mex is k: 0..k-1 all present
        check("3 3\n2 0 1\n", "3");                        // the same, in another order
        check("5 2\n7 9 1000000000 8 9\n", "0 0 0 0");     // no 0 anywhere
        check("6 3\n0 0 0 0 0 0\n", "1 1 1 1");            // all equal to 0
        check("5 3\n1000000000 0 1 1000000000 2\n", "2 2 0"); // values above k are ignored
        check("5 3\n0 1 2 0 1\n", "3 3 3");                // a value leaves as another copy enters
        check("4 2\n0 1 0 5\n", "2 2 1");                  // the mex falls when 1 leaves
        check("16 4\n0 9 1 9 9 0 9 1 0 9 1 9 9 0 9 1\n", "2 0 2 1 2 2 2 2 2 0 2 1 2");  // adversarial, small

        // Random small inputs against the reference.
        Random rnd = new Random(20261222L);
        for (int t = 0; t < 2000; t++) {
            int n = 1 + rnd.nextInt(40);
            int k = 1 + rnd.nextInt(n);
            int hi = t % 3 == 0 ? 2 : t % 3 == 1 ? k : 1_000_000_000;
            check(k, random(n, 0, hi, rnd));
        }

        // Largest n = 2 * 10^5.
        int n = 200_000;
        check(50, random(n, 0, 50, rnd));
        check(1, random(n, 0, 1, rnd));
        check(1_000, adversarial(n, 1_000));
        if (SLOW) {
            check(2_500, random(5_000, 0, 2_500, rnd));
            check(2_500, adversarial(5_000, 2_500));
            int[] perm = new int[5_000];
            for (int i = 0; i < perm.length; i++) perm[i] = i;
            check(5_000, perm);
        } else {
            int[] cyc = new int[n];                       // period k + 1: each window misses one value
            int k = n / 2;
            for (int i = 0; i < n; i++) cyc[i] = i % (k + 1);
            check(input(k, cyc), join(slidingReference(cyc, k)));
            int[] perm = new int[n];
            for (int i = 0; i < n; i++) perm[i] = n - 1 - i;
            check(input(n, perm), String.valueOf(n));     // k = n = 2 * 10^5, mex = k
            int[] huge = random(n, 999_999_000, 1_000_000_000, rnd);
            check(input(k, huge), join(slidingReference(huge, k)));
            int[] a = random(n, 0, k, rnd);
            check(input(k, a), join(slidingReference(a, k)));
            if (!POINTER) {                               // about 1.25 * 10^9 climbing steps for it
                int[] adv = adversarial(n, k);
                check(input(k, adv), join(slidingReference(adv, k)));
            }
        }
        System.out.println("PASS " + cases + " cases");
    }

    /** Blocks [0, J, 1, J, ...] and [J, 0, J, 1, ...] in turn: makes a walking mex pointer climb far. */
    static int[] adversarial(int n, int k) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            int block = i / k, j = i % k;
            boolean shifted = block % 2 == 1;
            boolean small = (j % 2 == 0) != shifted;
            a[i] = small && j / 2 < k / 2 ? j / 2 : 1_000_000_000;
        }
        return a;
    }

    /** Puts every window in a HashSet and counts up from 0: O(n * k). */
    static int[] reference(int[] a, int k) {
        int[] r = new int[a.length - k + 1];
        for (int s = 0; s + k <= a.length; s++) {
            Set<Integer> set = new HashSet<>();
            for (int i = s; i < s + k; i++) set.add(a[i]);
            int m = 0;
            while (set.contains(m)) m++;
            r[s] = m;
        }
        return r;
    }

    /** Counts per value in a HashMap and a TreeSet of the absent values in 0..k. */
    static int[] slidingReference(int[] a, int k) {
        Map<Integer, Integer> cnt = new HashMap<>();
        TreeSet<Integer> absent = new TreeSet<>();
        for (int v = 0; v <= k; v++) absent.add(v);
        int[] r = new int[a.length - k + 1];
        for (int i = 0; i < a.length; i++) {
            if (cnt.merge(a[i], 1, Integer::sum) == 1) absent.remove(a[i]);
            if (i >= k) {
                int left = cnt.merge(a[i - k], -1, Integer::sum);
                if (left == 0 && a[i - k] <= k) absent.add(a[i - k]);
            }
            if (i >= k - 1) r[i - k + 1] = absent.first();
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
            if (x < 0 || x > 1_000_000_000) throw new IllegalArgumentException("value out of range: " + x);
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
