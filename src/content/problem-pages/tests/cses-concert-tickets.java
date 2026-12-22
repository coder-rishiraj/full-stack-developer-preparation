import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Concert Tickets page (run by `npm run problems:verify`).
 * The largest inputs have n = m = 2 * 10^5. Two rungs are too slow for them in the worst case:
 * the full scan (method "scanTickets") gets n, m up to 3000, and the sorted array with removal
 * (method "closeGap") gets n, m up to 30,000. Cases above a rung's size are skipped for it.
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
        int[] a = new int[st.countTokens()];
        for (int i = 0; i < a.length; i++) a[i] = Integer.parseInt(st.nextToken());
        return a;
    }

    static String line(int[] a) {
        StringBuilder sb = new StringBuilder();
        for (int v : a) sb.append(v).append(' ');
        return sb.append('\n').toString();
    }

    static void inRange(String what, long v, long lo, long hi) {
        if (v < lo || v > hi) throw new IllegalStateException("bad test case: " + what + " = " + v);
    }

    interface Case {
        void run() throws Exception;
    }

    /** The guard must refuse this case before the program sees it. */
    static void refused(Case bad) throws Exception {
        int before = cases;
        try {
            bad.run();
        } catch (IllegalStateException e) {
            cases = before;
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    static int[] range(int from, int to) {
        int step = from <= to ? 1 : -1;
        int[] a = new int[Math.abs(to - from) + 1];
        for (int i = 0; i < a.length; i++) a[i] = from + step * i;
        return a;
    }

    static int[] filled(int n, int value) {
        int[] a = new int[n];
        Arrays.fill(a, value);
        return a;
    }

    static int most;                                 // the largest n and m this program gets

    /** Independent reference: sorted prices plus a set of bits for the unsold tickets. */
    static int[] reference(int[] tickets, int[] customers) {
        int[] price = tickets.clone();
        Arrays.sort(price);
        BitSet unsold = new BitSet();
        unsold.set(0, price.length);
        int[] paid = new int[customers.length];
        for (int j = 0; j < customers.length; j++) {
            int end = 0;                             // the first index whose price is above the limit
            for (int step = 1 << 18; step > 0; step >>= 1) {
                if (end + step <= price.length && price[end + step - 1] <= customers[j]) end += step;
            }
            int i = end == 0 ? -1 : unsold.previousSetBit(end - 1);
            paid[j] = i < 0 ? -1 : price[i];
            if (i >= 0) unsold.clear(i);
        }
        return paid;
    }

    /** The statement word by word, for small inputs. It also checks the reference. */
    static int[] brute(int[] tickets, int[] customers) {
        int[] left = tickets.clone();                // 0 marks a sold ticket
        int[] paid = new int[customers.length];
        for (int j = 0; j < customers.length; j++) {
            int nearest = 0;
            for (int p : left) if (p <= customers[j]) nearest = Math.max(nearest, p);
            paid[j] = nearest == 0 ? -1 : nearest;
            for (int i = 0; nearest > 0 && i < left.length; i++) {
                if (left[i] == nearest) {
                    left[i] = 0;
                    break;
                }
            }
        }
        return paid;
    }

    static void check(int[] tickets, int[] customers) throws Exception {
        inRange("n", tickets.length, 1, 200_000);
        inRange("m", customers.length, 1, 200_000);
        for (int h : tickets) inRange("h", h, 1, 1_000_000_000);
        for (int t : customers) inRange("t", t, 1, 1_000_000_000);
        if (Math.max(tickets.length, customers.length) > most) return;
        int[] want = reference(tickets, customers);
        if (tickets.length <= 200 && !Arrays.equals(want, brute(tickets, customers))) {
            throw new IllegalStateException("the two references disagree");
        }
        int[] got = numbers(run(tickets.length + " " + customers.length + "\n" + line(tickets) + line(customers)));
        if (!Arrays.equals(want, got)) {
            throw new AssertionError(tickets.length > 50 ? "wrong for n = " + tickets.length
                    : "tickets " + line(tickets) + "customers " + line(customers) + "want " + line(want) + "got " + line(got));
        }
        cases++;
    }

    static void expect(String tickets, String customers, String output) throws Exception {
        if (!Arrays.equals(numbers(output), reference(numbers(tickets), numbers(customers)))) {
            throw new IllegalStateException("the expected output in the test is wrong: " + output);
        }
        check(numbers(tickets), numbers(customers));
    }

    static int[] random(Random rnd, int n, int max) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = 1 + rnd.nextInt(max);
        return a;
    }

    public static void main(String[] args) throws Exception {
        most = has("scanTickets") ? 3000 : has("closeGap") ? 30_000 : 200_000;
        refused(() -> check(new int[0], new int[] {1}));
        refused(() -> check(new int[] {1}, new int[0]));
        refused(() -> check(new int[] {0}, new int[] {1}));
        refused(() -> check(new int[] {1}, new int[] {1_000_000_001}));
        refused(() -> check(new int[200_001], new int[] {1}));

        // Examples and dry runs
        expect("5 3 7 8 5", "4 8 3", "3 8 -1");
        expect("5 5 8 3", "6 6 6 9", "5 5 3 8");
        // Edge cases of section 3
        expect("5", "5", "5");
        expect("5", "4", "-1");
        expect("7", "10 10", "7 -1");
        expect("2 2 2", "4 4 4 4", "2 2 2 -1");
        expect("5", "8 5", "5 -1");
        expect("2 4 6", "1 9", "-1 6");
        expect("1000000000 1", "1000000000", "1000000000");
        // Official small tests
        expect("1 1 1 1 1 1 1 1 1 1", "1 1 1 1 1 1 1 1 1 1", "1 1 1 1 1 1 1 1 1 1");
        expect("9 3 9 6 6 8 6 2 6 3", "9 5 4 6 3 9 3 3 5 2", "9 3 3 6 2 9 -1 -1 -1 -1");

        Random rnd = new Random(1);
        for (int i = 0; i < 1500; i++) {
            int max = 1 + rnd.nextInt(12);
            check(random(rnd, 1 + rnd.nextInt(8), max), random(rnd, 1 + rnd.nextInt(8), max + 2));
        }
        for (int i = 0; i < 50; i++) {
            check(random(rnd, 1 + rnd.nextInt(200), 300), random(rnd, 1 + rnd.nextInt(200), 300));
        }
        for (int n : new int[] {3000, 30_000, 200_000}) {
            if (n > most) break;
            check(random(rnd, n, 1_000_000_000), random(rnd, n, 1_000_000_000));
            check(random(rnd, n, 10), random(rnd, n, 10));
            check(range(1, n), range(1, n));                                    // always the cheapest one
            check(range(n, 1), filled(n, 1_000_000_000));                       // always the dearest one
            check(filled(n, 1_000_000_000), filled(n, 1_000_000_000));
            check(filled(n, 1_000_000_000), filled(n, 999_999_999));            // nobody can pay
            check(new int[] {1}, filled(n, 1));
            check(random(rnd, n, 1_000_000_000), new int[] {1_000_000_000});
        }
        System.out.println("PASS " + cases + " cases");
    }
}
