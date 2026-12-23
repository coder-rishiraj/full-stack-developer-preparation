import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.TreeSet;

/**
 * Tests for every "public class Main" on the Increasing Subsequence page (run by `npm run problems:verify`).
 * Expected answers: every subset of positions for up to 12 numbers. For more numbers, a TreeSet of the smallest
 * last numbers, and for special large arrays the construction.
 * Slow rungs: the plain recursion (method "endingAt") gets at most 18 numbers. The table with all pairs (method
 * "longestBefore") gets at most 5,000. The loop over all lengths (method "tryAllLengths") gets an array only if
 * n times the answer is at most 3 * 10^8.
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
        return String.join(" ", buf.toString("US-ASCII").trim().split("\\s+"));
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static String cut(String s) {
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    static String text(String first, int[] x) {
        StringBuilder sb = new StringBuilder(first).append('\n');
        for (int v : x) sb.append(v).append(' ');
        return sb.append('\n').toString();
    }

    static void compare(String input, long want) throws Exception {
        String got = run(input);
        if (!got.equals(Long.toString(want))) {
            throw new AssertionError(cut(input) + "got " + cut(got) + ", expected " + want);
        }
        cases++;
    }

    interface ThrowingCheck {
        void run() throws Exception;
    }

    static void refuse(ThrowingCheck c) throws Exception {
        try {
            c.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void validate(int... x) {
        if (x.length < 1 || x.length > 200_000) throw new IllegalStateException("bad n: " + x.length);
        for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
    }

    static int brute(int[] x) {
        int best = 0;
        for (int set = 1; set < 1 << x.length; set++) {
            int last = 0, size = 0;
            for (int i = 0; i < x.length && size >= 0; i++) {
                if ((set >> i & 1) == 0) continue;
                size = x[i] > last ? size + 1 : -1;
                last = x[i];
            }
            best = Math.max(best, size);
        }
        return best;
    }

    static int withTreeSet(int[] x) {
        TreeSet<Integer> ends = new TreeSet<>();
        for (int v : x) {
            Integer replaced = ends.ceiling(v);
            if (replaced != null) ends.remove(replaced);
            ends.add(v);
        }
        return ends.size();
    }

    static void check(int want, int... x) throws Exception {
        validate(x);
        if (withTreeSet(x) != want) throw new IllegalStateException("bad expected value " + want);
        if (x.length <= 12 && brute(x) != want) throw new IllegalStateException("the references differ");
        if (has("endingAt") && x.length > 18) return;
        if (has("longestBefore") && x.length > 5_000) return;
        if (has("tryAllLengths") && (long) x.length * want > 300_000_000L) return;
        compare(text("" + x.length, x), want);
    }

    public static void main(String[] args) throws Exception {
        refuse(() -> check(0));
        refuse(() -> check(1, 0));
        refuse(() -> check(1, 1_000_000_001));
        refuse(() -> check(1, new int[200_001]));
        refuse(() -> check(3, 1, 2));

        // Examples, dry runs, edge cases and traces on the page
        check(4, 7, 3, 5, 3, 6, 2, 9, 8);
        check(3, 4, 5, 6, 1, 2);
        check(3, 3, 4, 5, 1);
        check(1, 5);
        check(1, 4, 4, 4);
        check(5, 1, 2, 3, 4, 5);
        check(1, 5, 4, 3, 2, 1);
        check(3, 5, 1, 2, 3);
        check(3, 2, 1, 2, 3, 2);
        check(2, 1, 1_000_000_000);
        check(1, 1_000_000_000, 1);
        check(1, 1_000_000_000, 1_000_000_000);

        Random random = new Random(1145);
        for (int t = 0; t < 1500; t++) {
            int[] x = new int[1 + random.nextInt(12)];
            int max = t % 3 == 0 ? 3 : t % 3 == 1 ? 12 : 1_000_000_000;
            for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(max);
            check(brute(x), x);
        }
        for (int t = 0; t < 30; t++) {
            int[] x = new int[1000 + random.nextInt(1000)];
            for (int i = 0; i < x.length; i++) x[i] = 1 + random.nextInt(t % 2 == 0 ? 50 : 1_000_000_000);
            check(withTreeSet(x), x);
        }
        int n = 200_000;
        int[] up = new int[n], down = new int[n], same = new int[n], blocks = new int[n], wild = new int[n];
        for (int i = 0; i < n; i++) {
            up[i] = i + 1;
            down[i] = 1_000_000_000 - i;
            same[i] = 1_000_000_000;
            blocks[i] = (n / 500 - i / 500) * 1000 + i % 500;       // rising runs of 500, each below the one before
            wild[i] = 1 + random.nextInt(1_000_000_000);
        }
        check(n, up);
        check(1, down);
        check(1, same);
        check(500, blocks);
        check(withTreeSet(wild), wild);
        check(5000, Arrays.copyOf(up, 5000));
        System.out.println("PASS " + cases + " cases");
    }
}
