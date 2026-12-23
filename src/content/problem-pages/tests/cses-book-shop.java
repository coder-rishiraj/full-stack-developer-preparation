import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Book Shop page (run by `npm run problems:verify`).
 * Small inputs are compared with a check of all 2^n selections, larger ones with a table that is indexed
 * by pages instead of money ("the lowest price for p pages"), which shares no loop with the page.
 * Slow rungs: the plain recursion (method "choose") only gets n up to 20. The recursion with a table
 * (method "remember") only gets tables with up to 5 million entries, because of their memory.
 */
class Tests {
    static int cases = 0;
    static int maxBooks = 1000;
    static long maxCells = Long.MAX_VALUE;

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

    static int allSelections(int x, int[] price, int[] pages) {
        int best = 0;
        for (int mask = 0; mask < 1 << price.length; mask++) {
            int cost = 0, sum = 0;
            for (int i = 0; i < price.length; i++) {
                if ((mask >> i & 1) == 1) {
                    cost += price[i];
                    sum += pages[i];
                }
            }
            if (cost <= x) best = Math.max(best, sum);
        }
        return best;
    }

    /** cheapest[p] = the lowest price for exactly p pages. */
    static int byPages(int x, int[] price, int[] pages) {
        int total = Arrays.stream(pages).sum();
        int[] cheapest = new int[total + 1];
        Arrays.fill(cheapest, 1_000_000_000);
        cheapest[0] = 0;
        int seen = 0;
        for (int i = 0; i < price.length; i++) {
            seen += pages[i];
            for (int p = seen; p >= pages[i]; p--) {
                cheapest[p] = Math.min(cheapest[p], cheapest[p - pages[i]] + price[i]);
            }
        }
        int p = total;
        while (cheapest[p] > x) p--;
        return p;
    }

    static void check(int x, int[] price, int[] pages) throws Exception {
        int n = price.length;
        boolean ok = n >= 1 && n <= 1000 && pages.length == n && x >= 1 && x <= 100_000;
        for (int h : price) ok &= h >= 1 && h <= 1000;
        for (int s : pages) ok &= s >= 1 && s <= 1000;
        if (!ok) throw new IllegalStateException("invalid case");
        if (n > maxBooks || (n + 1L) * (x + 1L) > maxCells) return;

        int want = n <= 12 ? allSelections(x, price, pages) : byPages(x, price, pages);
        StringBuilder in = new StringBuilder().append(n).append(' ').append(x).append('\n');
        for (int[] row : new int[][] {price, pages}) {
            for (int v : row) in.append(v).append(' ');
            in.setCharAt(in.length() - 1, '\n');
        }
        String got = run(in.toString()).trim();
        if (!got.equals("" + want)) {
            String shown = n > 20 ? "n = " + n : Arrays.toString(price) + " " + Arrays.toString(pages);
            throw new AssertionError(shown + ", x = " + x + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(int want, int x, int[] price, int[] pages) throws Exception {
        if (allSelections(x, price, pages) != want) throw new IllegalStateException("bad expected value " + want);
        check(x, price, pages);
    }

    static void refuse(int x, int[] price, int[] pages) throws Exception {
        try {
            check(x, price, pages);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] row(Random random, int n, int max) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = 1 + random.nextInt(max);
        return a;
    }

    static int[] same(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("choose")) maxBooks = 20;
            if (m.getName().equals("remember")) maxCells = 5_000_000;
        }
        refuse(0, new int[] {1}, new int[] {1});
        refuse(100_001, new int[] {1}, new int[] {1});
        refuse(5, new int[] {0}, new int[] {1});
        refuse(5, new int[] {1}, new int[] {1001});
        refuse(5, new int[] {1, 2}, new int[] {1});
        refuse(5, new int[0], new int[0]);

        int[] price = {4, 8, 5, 3}, pages = {5, 12, 8, 1};
        expect(13, 10, price, pages);                       // Example 1 and all dry runs
        expect(14, 10, new int[] {6, 5, 5}, new int[] {9, 7, 7});
        expect(26, 20, price, pages);                       // money for all books
        expect(26, 100_000, price, pages);
        expect(0, 4, new int[] {5}, new int[] {9});         // nothing can be paid
        expect(9, 5, new int[] {5}, new int[] {9});         // exactly the price
        expect(12, 6, new int[] {3, 3, 3}, new int[] {7, 2, 5});
        expect(5, 10, new int[] {4}, new int[] {5});        // the one book of the direction tables
        expect(0, 1, new int[] {388}, new int[] {464});     // official tests with one book
        expect(0, 1, new int[] {451}, new int[] {10});
        expect(21, 10, new int[] {1, 2, 10, 6, 5, 1, 7, 4, 10, 4}, new int[] {6, 3, 8, 1, 7, 3, 8, 6, 5, 6});
        for (int x = 1; x <= 21; x++) check(x, price, pages);

        Random random = new Random(35);
        for (int t = 0; t < 400; t++) {
            int n = 1 + random.nextInt(10), max = 1 + random.nextInt(12);
            check(1 + random.nextInt(max * n), row(random, n, max), row(random, n, 1 + random.nextInt(20)));
        }
        for (int t = 0; t < 15; t++) {
            int n = 13 + random.nextInt(8);
            check(1 + random.nextInt(8000), row(random, n, 1000), row(random, n, 1000));
        }
        for (int t = 0; t < 15; t++) {
            int n = 21 + random.nextInt(180);
            check(1 + random.nextInt(20_000), row(random, n, 1000), row(random, n, 100));
        }
        check(1000, row(random, 1000, 2), row(random, 1000, 10));
        check(100_000, row(random, 1000, 1000), row(random, 1000, 100));
        check(100_000, same(1000, 1), same(1000, 1000));    // the largest possible answer: 10^6
        System.out.println("PASS " + cases + " cases");
    }
}
