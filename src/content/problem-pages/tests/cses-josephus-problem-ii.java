import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Josephus Problem II page (run by `npm run problems:verify`).
 * The expected order comes from walking around a row of flags one child at a time (small n * k) and, for the
 * rest, from a segment tree of counts; the two are compared with each other first.
 * Slow rungs: the queue (method "skipOneByOne") needs n * k moves, so it only gets inputs with at most
 * 3,000,000 of them. The ArrayList moves about n * n / 2 elements,
 * one second or more at n = 200,000, so it gets exactly one input of that size.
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

    static int[] numbers(String text) {
        StringTokenizer st = new StringTokenizer(text);
        int[] list = new int[st.countTokens()];
        for (int i = 0; i < list.length; i++) list[i] = Integer.parseInt(st.nextToken());
        return list;
    }

    /** The rules, word for word: pass k children who are still here, then remove the next one. */
    static int[] byWalking(int n, int k) {
        boolean[] gone = new boolean[n];
        int[] order = new int[n];
        int child = 0;
        for (int i = 0; i < n; i++) {
            for (int skipped = 0; ; child = (child + 1) % n) {
                if (gone[child]) continue;
                if (skipped == k) break;
                skipped++;
            }
            gone[child] = true;
            order[i] = child + 1;
        }
        return order;
    }

    static int[] byCounting(int n, int k) {
        int leaves = 1;
        while (leaves < n) leaves *= 2;
        int[] count = new int[2 * leaves];
        for (int i = 0; i < n; i++) count[leaves + i] = 1;
        for (int i = leaves - 1; i > 0; i--) count[i] = count[2 * i] + count[2 * i + 1];
        int[] order = new int[n];
        long at = 0;
        for (int i = 0; i < n; i++) {
            at = (at + k) % (n - i);
            long rest = at;
            int node = 1;
            while (node < leaves) {
                node *= 2;
                if (rest >= count[node]) rest -= count[node++];
            }
            order[i] = node - leaves + 1;
            for (; node > 0; node /= 2) count[node]--;
        }
        return order;
    }

    static void check(int n, int k) throws Exception {
        if (n < 1 || n > 200_000 || k < 0 || k > 1_000_000_000) throw new IllegalStateException("bad test case: " + n + " " + k);
        if (has("skipOneByOne") && (long) n * k > 3_000_000) return;
        int[] want = (long) n * k <= 100_000 && n <= 200 ? byWalking(n, k) : byCounting(n, k);
        int[] got = numbers(run(n + " " + k + "\n"));
        if (!Arrays.equals(want, got)) {
            throw new AssertionError(n + " " + k + (n <= 200 ? ": expected " + Arrays.toString(want) + ", got " + Arrays.toString(got) : ""));
        }
        cases++;
    }

    static void expect(int n, int k, String order) throws Exception {
        if (!Arrays.equals(numbers(order), byCounting(n, k))) throw new IllegalStateException("wrong order in the test for " + n + " " + k);
        check(n, k);
    }

    public static void main(String[] args) throws Exception {
        for (int n = 1; n <= 40; n++) {
            for (int k = 0; k <= 90; k++) {
                if (!Arrays.equals(byWalking(n, k), byCounting(n, k))) throw new IllegalStateException("the references differ at " + n + " " + k);
            }
        }
        for (int[] bad : new int[][] {{0, 1}, {200_001, 1}, {5, -1}, {5, 1_000_000_001}}) {
            boolean refused = false;
            try {
                check(bad[0], bad[1]);
            } catch (IllegalStateException e) {
                refused = true;
            }
            if (!refused) throw new AssertionError(Arrays.toString(bad) + " was not refused");
        }

        // The orders shown on the page
        expect(7, 2, "3 6 2 7 5 1 4");
        expect(7, 0, "1 2 3 4 5 6 7");
        expect(7, 1, "2 4 6 1 5 3 7");
        expect(5, 2, "3 1 5 2 4");
        expect(8, 5, "6 4 3 5 8 7 2 1");
        expect(1, 0, "1");
        expect(1, 1_000_000_000, "1");
        expect(2, 1, "2 1");
        expect(7, 1_000_000_000, "7 5 6 1 3 4 2");
        // Every small pair, then random ones
        for (int n = 1; n <= 25; n++) {
            for (int k = 0; k <= 30; k++) check(n, k);
        }
        Random random = new Random(2163);
        for (int i = 0; i < 300; i++) check(1 + random.nextInt(200), random.nextInt(500));
        for (int i = 0; i < 100; i++) check(1 + random.nextInt(1000), random.nextInt(1_000_000_001));
        for (int n : new int[] {255, 256, 257, 4095, 4096, 4097}) {
            for (int k : new int[] {0, 1, n - 1, n, n + 1, 1_000_000_000}) check(n, k);
        }
        // The largest input
        check(200_000, 1_000_000_000);
        if (has("find")) {
            for (int k : new int[] {0, 1, 199_999, 999_999_999}) check(200_000, k);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
