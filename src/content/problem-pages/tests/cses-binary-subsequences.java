import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Binary Subsequences page (run by `npm run problems:verify`).
 * Many strings can be right, so the test counts the different subsequences of the printed string and checks its length.
 * It counts with another rule than the page: double the number and subtract what was there before the last equal bit.
 * This rule is compared with real sets of strings for all strings with up to 10 bits.
 * The smallest length comes from all strings with up to 16 bits; if none of them has n subsequences, more than 16 bits are
 * needed. For larger n it comes from the test's own search over all last pairs.
 * Slow rungs: the program with real sets (method "subsequences") gets n up to 40. The search over pairs (method "search")
 * gets all n up to 400 and n = 1500.
 */
class Tests {
    static int cases = 0;
    static final int BITS = 16;
    static int[] shortest = new int[1 << BITS];             // shortest[n]: smallest length up to 16, 0 = longer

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

    /** Number of different subsequences without the empty one. */
    static long count(String s) {
        long all = 1, before0 = 0, before1 = 0;             // all: with the empty one; before: value before the last 0 or 1
        for (char c : s.toCharArray()) {
            long old = all;
            all = 2 * all - (c == '0' ? before0 : before1);
            if (c == '0') before0 = old;
            else before1 = old;
        }
        return all - 1;
    }

    static int countBySet(String s) {
        Set<String> set = new HashSet<>();
        for (int mask = 1; mask < 1 << s.length(); mask++) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < s.length(); i++) if ((mask >> i & 1) == 1) b.append(s.charAt(i));
            set.add(b.toString());
        }
        return set.size();
    }

    static String write(int code, int length) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < length; i++) b.append(code >> i & 1);
        return b.toString();
    }

    static void guard(int n) {
        if (n < 1 || n > 1_000_000) throw new IllegalStateException("bad n");
    }

    static void expectBad(int n) {
        try {
            guard(n);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted " + n);
    }

    static int least(int n) {
        int best = n;
        for (int x = 1; x < n + 2; x++) {
            int a = x, b = n + 2 - x, steps = 0;
            while (a != b && steps < best) {
                if (a > b) a -= b;
                else b -= a;
                steps++;
            }
            if (a == 1 && b == 1) best = Math.min(best, steps);
        }
        return best;
    }

    static void check(int n) throws Exception {
        guard(n);
        String s = run(n + "\n").trim();
        cases++;
        if (!s.matches("[01]+")) throw new AssertionError("n = " + n + ": not a bit string");
        if (count(s) != n) throw new AssertionError("n = " + n + ": " + s + " has " + count(s) + " subsequences");
        boolean known = n < shortest.length && shortest[n] > 0;
        int want = known ? shortest[n] : least(n);
        if (!known && want <= BITS) throw new IllegalStateException("the test's two methods disagree for " + n);
        if (s.length() != want) throw new AssertionError("n = " + n + ": length " + s.length() + ", but " + want + " is enough");
    }

    public static void main(String[] args) throws Exception {
        boolean sets = false, search = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("subsequences")) sets = true;
            if (m.getName().equals("search")) search = true;
        }
        expectBad(0);
        expectBad(1_000_001);
        for (int length = 1; length <= BITS; length++) {
            for (int code = 0; code < 1 << length; code++) {
                String s = write(code, length);
                long c = count(s);
                if (length <= 10 && c != countBySet(s)) throw new IllegalStateException("the test's count is wrong for " + s);
                if (c < shortest.length && shortest[(int) c] == 0) shortest[(int) c] = length;
            }
        }
        check(6);                                           // the official example
        check(9);                                           // the dry run
        for (int n = 1; n <= (sets ? 40 : 400); n++) check(n);
        if (!sets) check(1500);
        if (!sets && !search) {
            for (int n = 401; n <= 1200; n++) check(n);
            for (int n : new int[]{4466, 178_555, 832_038, 864_856, 973_410, 999_997, 999_998, 999_999, 1_000_000}) check(n);
            Random random = new Random(2430);
            for (int i = 0; i < 8; i++) check(1 + random.nextInt(1_000_000));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
