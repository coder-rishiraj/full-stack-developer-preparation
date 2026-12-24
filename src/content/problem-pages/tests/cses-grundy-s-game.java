import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Grundy's Game page (run by `npm run problems:verify`).
 * Heaps up to 36 are compared with a search over whole positions (sorted lists of heaps) that knows nothing
 * about Grundy numbers. Larger heaps are compared with the list of the 41 losing sizes. The test works out this
 * list up to 5,000 with its own code; that no other losing size exists up to 1,000,000 was checked once
 * outside of this test, because it takes about nine seconds.
 * Slow rungs: the plain search (method "wins") only gets heaps up to 18. The full table (method "grundyNumbers"
 * without a field "LIMIT") and the table with rare sizes (method "sparseGrundyNumbers") get heaps up to 20,000.
 */
class Tests {
    static final int[] LOSING = {1, 2, 4, 7, 10, 20, 23, 26, 50, 53, 270, 273, 276, 282, 285, 288, 316, 334, 337, 340, 346,
        359, 362, 365, 386, 389, 392, 566, 630, 633, 636, 639, 673, 676, 682, 685, 923, 926, 929, 932, 1222};
    static int cases = 0;
    static int largest = 1_000_000;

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

    static void guard(int[] sizes) {
        if (sizes.length < 1 || sizes.length > 100_000) throw new IllegalStateException("bad number of tests: " + sizes.length);
        for (int n : sizes) if (n < 1 || n > 1_000_000) throw new IllegalStateException("bad heap: " + n);
    }

    static void expectBad(int... sizes) {
        try {
            guard(sizes);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted a wrong input");
    }

    static boolean firstWins(int n) {
        return Arrays.binarySearch(LOSING, n) < 0;
    }

    /** Runs the program on all sizes that it can handle. */
    static void check(int... sizes) throws Exception {
        guard(sizes);
        int[] fit = Arrays.stream(sizes).filter(n -> n <= largest).toArray();
        if (fit.length == 0) return;
        StringBuilder in = new StringBuilder().append(fit.length).append('\n');
        for (int n : fit) in.append(n).append('\n');
        String[] out = run(in.toString()).trim().split("\\s+");
        if (out.length != fit.length) throw new AssertionError(fit.length + " answers expected, but " + out.length);
        for (int i = 0; i < fit.length; i++) {
            String want = firstWins(fit[i]) ? "first" : "second";
            if (!out[i].equals(want)) throw new AssertionError("n = " + fit[i] + ": " + out[i] + " instead of " + want);
        }
        cases++;
    }

    static final Map<String, Boolean> known = new HashMap<>();

    /** Search over whole positions. Heaps of 1 and 2 coins are left out, because nobody can divide them. */
    static boolean search(int[] heaps) {
        String key = Arrays.toString(heaps);
        Boolean old = known.get(key);
        if (old != null) return old;
        boolean win = false;
        for (int i = 0; i < heaps.length && !win; i++) {
            for (int a = 1; a <= heaps[i] && !win; a++) {
                int b = heaps[i] - a;
                if (b <= a) break;
                int[] next = Arrays.copyOf(heaps, heaps.length + 1);
                next[i] = a;
                next[heaps.length] = b;
                win = !search(Arrays.stream(next).filter(h -> h > 2).sorted().toArray());
            }
        }
        known.put(key, win);
        return win;
    }

    /** Losing sizes by the rule "no split into two parts with equal numbers", with the numbers from a boolean table. */
    static void checkList(int limit) {
        int[] g = new int[limit + 1];
        for (int n = 1; n <= limit; n++) {
            boolean[] reach = new boolean[1024];
            for (int b = n - 1; 2 * b > n; b--) reach[g[b] ^ g[n - b]] = true;
            while (reach[g[n]]) g[n]++;
            if ((g[n] != 0) != firstWins(n)) throw new IllegalStateException("the list of losing sizes is wrong at " + n);
        }
    }

    public static void main(String[] args) throws Exception {
        boolean table = false, limit = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("wins")) largest = 18;
            if (m.getName().equals("sparseGrundyNumbers")) largest = 20_000;
            if (m.getName().equals("grundyNumbers")) table = true;
        }
        for (Field f : Main.class.getDeclaredFields()) if (f.getName().equals("LIMIT")) limit = true;
        if (table && !limit) largest = 20_000;

        expectBad();
        expectBad(0);
        expectBad(5, 1_000_001);
        expectBad(new int[100_001]);

        for (int n = 1; n <= 36; n++) {
            if (search(new int[]{n}) != firstWins(n)) throw new IllegalStateException("the list disagrees with the search at " + n);
        }
        checkList(5000);

        check(6, 7, 8);                                     // the official example
        check(3, 4, 5, 13);                                 // example 2
        check(6, 7, 8, 1222, 1223, 1_000_000);              // the dry run
        check(13, 20, 3, 13);
        for (int n = 1; n <= 60; n++) check(n);
        check(1);
        check(2);
        check(3);
        check(4, 4, 4);
        check(1222, 1223);
        check(1221, 1222, 1223, 1225, 1999, 2000, 2001, 2002);
        check(1_000_000);
        check(20_000, 1);
        check(1, 20_000);
        check(LOSING);
        int[] all = new int[5000];
        for (int i = 0; i < all.length; i++) all[i] = i + 1;
        check(all);

        Random random = new Random(57);
        for (int round = 0; round < 40; round++) {
            int max = new int[]{18, 60, 1500, 1_000_000}[round % 4];
            int[] sizes = new int[1 + random.nextInt(50)];
            for (int i = 0; i < sizes.length; i++) sizes[i] = 1 + random.nextInt(max);
            check(sizes);
        }
        if (largest > 18) {
            int[] many = new int[100_000];
            for (int i = 0; i < many.length; i++) many[i] = i % 3 == 0 ? 1222 : 1 + random.nextInt(largest);
            check(many);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
