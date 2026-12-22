import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Josephus Problem I page (run by `npm run problems:verify`).
 * The expected order comes from an array that is rebuilt after every removal (n up to 200) and, for larger n,
 * from a formula that halves the circle; the two are compared with each other first.
 * Slow rung: the ArrayList version moves about n * n / 3 elements. It takes between one and two seconds at
 * n = 200,000, so the largest n is tested exactly once and the other large sizes stay near 20,000.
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

    static int[] numbers(String text) {
        StringTokenizer st = new StringTokenizer(text);
        int[] list = new int[st.countTokens()];
        for (int i = 0; i < list.length; i++) list[i] = Integer.parseInt(st.nextToken());
        return list;
    }

    /** The rules, word for word: the first child goes to the end, the next one leaves. */
    static int[] byRebuilding(int n) {
        int[] circle = new int[n], order = new int[n];
        for (int i = 0; i < n; i++) circle[i] = i + 1;
        for (int i = 0; i < n; i++) {
            int size = n - i;
            order[i] = circle[1 % size];
            int[] rest = new int[size - 1];
            for (int j = 0; j < size - 1; j++) rest[j] = circle[(j + 2) % size];
            circle = rest;
        }
        return order;
    }

    static int kth(int n, int k) {
        if (n == 1) return 1;
        if (k <= n / 2) return 2 * k;
        int x = kth(n - n / 2, k - n / 2);
        return n % 2 == 0 ? 2 * x - 1 : x == 1 ? n : 2 * x - 3;
    }

    static int[] byFormula(int n) {
        int[] order = new int[n];
        for (int k = 1; k <= n; k++) order[k - 1] = kth(n, k);
        return order;
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad test case: n = " + n);
        int[] want = n <= 200 ? byRebuilding(n) : byFormula(n);
        int[] got = numbers(run(n + "\n"));
        if (!Arrays.equals(want, got)) {
            throw new AssertionError("n = " + n + (n <= 200 ? ": expected " + Arrays.toString(want) + ", got " + Arrays.toString(got) : ""));
        }
        cases++;
    }

    static void expect(int n, String order) throws Exception {
        if (!Arrays.equals(numbers(order), byRebuilding(n))) throw new IllegalStateException("wrong order in the test for n = " + n);
        check(n);
    }

    public static void main(String[] args) throws Exception {
        for (int n = 1; n <= 200; n++) {
            if (!Arrays.equals(byRebuilding(n), byFormula(n))) throw new IllegalStateException("the references differ at n = " + n);
        }
        for (int bad : new int[] {0, -1, 200_001}) {
            boolean refused = false;
            try {
                check(bad);
            } catch (IllegalStateException e) {
                refused = true;
            }
            if (!refused) throw new AssertionError("n = " + bad + " was not refused");
        }

        // The orders shown on the page
        expect(7, "2 4 6 1 5 3 7");
        expect(1, "1");
        expect(2, "2 1");
        expect(5, "2 4 1 5 3");
        expect(6, "2 4 6 3 1 5");
        expect(8, "2 4 6 8 3 7 5 1");
        // Every small size, powers of two and their neighbours, and the largest input
        for (int n = 1; n <= 200; n++) check(n);
        for (int n : new int[] {255, 256, 257, 1023, 1024, 1025, 16_383, 16_384, 16_385, 19_999, 20_000}) check(n);
        check(200_000);
        System.out.println("PASS " + cases + " cases");
    }
}
