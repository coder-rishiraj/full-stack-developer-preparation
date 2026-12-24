import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Tests for every "public class Main" on the Tournament Graph Distribution page (run by `npm run problems:verify`).
 * n <= 6: all tournaments are built, and a depth-first search finds the components. All n: a second formula that
 * never uses strongly connected tournaments. It counts tournaments with some chosen cuts of the line and removes
 * the surplus with alternating signs. In addition, the sum of all lines must be 2^(n(n-1)/2), the last line n!, and
 * the line before it 0.
 * Slow rungs: the program that tries all graphs (method "components") gets n <= 6, the one that lists all sizes
 * (method "split") gets n <= 18. The third one gets everything, also n = 500.
 */
class Tests {
    static final long P = 1_000_000_007;
    static int cases = 0;
    static int largest = 500;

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

    static void check(int n, long[] want) throws Exception {
        if (n < 1 || n > 500) throw new IllegalStateException("bad n: " + n);
        if (want.length != n) throw new IllegalStateException("there must be n lines");
        long sum = 0, all = 1, factorial = 1;
        for (long w : want) sum = (sum + w) % P;
        for (int i = 0; i < n * (n - 1) / 2; i++) all = all * 2 % P;
        for (int i = 2; i <= n; i++) factorial = factorial * i % P;
        if (sum != all || want[n - 1] != factorial) throw new IllegalStateException("wrong expected values");
        if (n > 1 && want[n - 2] != 0) throw new IllegalStateException("no component can have two nodes");
        if (n > largest) return;
        String[] got = run(n + "\n").trim().split("\\s+");
        if (got.length != n) throw new AssertionError("n = " + n + ": expected n numbers, got " + got.length);
        for (int k = 1; k <= n; k++) {
            if (!got[k - 1].equals("" + want[k - 1])) {
                throw new AssertionError("n = " + n + ", k = " + k + ": expected " + want[k - 1] + " but got " + got[k - 1]);
            }
        }
        cases++;
    }

    static void refuse(int n, long... want) throws Exception {
        try {
            check(n, want);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n);
    }

    /** Nodes that can be reached from "from"; to[v] is the set of nodes that lose against v. */
    static int reach(int[] to, int from) {
        int seen = 1 << from, open = seen;
        while (open != 0) {
            int v = Integer.numberOfTrailingZeros(open);
            open &= open - 1;
            open |= to[v] & ~seen;
            seen |= to[v];
        }
        return seen;
    }

    static long[] list(int n) {
        long[] answer = new long[n];
        int pairs = n * (n - 1) / 2;
        for (int bits = 0; bits < 1 << pairs; bits++) {
            int[] to = new int[n];
            int p = 0;
            for (int a = 1; a < n; a++) {
                for (int b = 0; b < a; b++, p++) {
                    if ((bits >> p & 1) == 1) to[a] |= 1 << b;
                    else to[b] |= 1 << a;
                }
            }
            // in a tournament, two nodes are in one component exactly if they reach equally many nodes
            int sizes = 0;
            for (int v = 0; v < n; v++) sizes |= 1 << Integer.bitCount(reach(to, v));
            answer[Integer.bitCount(sizes) - 1]++;
        }
        return answer;
    }

    /** marked[j] = ways to split the nodes into an ordered row of j groups, with any tournament inside each. */
    static long[] cuts(int n) {
        long[][] choose = new long[n + 1][n + 1];
        for (int a = 0; a <= n; a++) {
            choose[a][0] = 1;
            for (int b = 1; b <= a; b++) choose[a][b] = (choose[a - 1][b - 1] + choose[a - 1][b]) % P;
        }
        long[] all = new long[n + 1];
        long two = 1;
        all[0] = 1;
        for (int m = 1; m <= n; m++, two = two * 2 % P) all[m] = all[m - 1] * two % P;
        long[] row = new long[n + 1], marked = new long[n + 1];
        row[0] = 1;
        for (int j = 1; j <= n; j++) {
            long[] next = new long[n + 1];
            for (int m = j; m <= n; m++) {
                long sum = 0;
                for (int last = 1; last <= m - j + 1; last++) {
                    sum = (sum + choose[m][last] * all[last] % P * row[m - last]) % P;
                }
                next[m] = sum;
            }
            row = next;
            marked[j] = row[n];
        }
        long[] answer = new long[n];
        for (int k = 1; k <= n; k++) {
            for (int j = k; j <= n; j++) {
                long term = choose[j - 1][k - 1] * marked[j] % P;
                answer[k - 1] = (answer[k - 1] + ((j - k) % 2 == 0 ? term : P - term)) % P;
            }
        }
        return answer;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("components")) largest = 6;
            if (m.getName().equals("split")) largest = 18;
        }
        refuse(0);
        refuse(501, new long[501]);
        refuse(3, 2, 0);
        refuse(3, 2, 1, 6);
        refuse(3, 0, 2, 6);

        check(1, new long[] {1});
        check(2, new long[] {0, 2});
        check(3, new long[] {2, 0, 6});
        check(4, new long[] {24, 16, 0, 24});
        check(5, new long[] {544, 240, 120, 0, 120});
        check(6, new long[] {22320, 6608, 2160, 960, 0, 720});
        check(7, new long[] {1677488, 315840, 70224, 20160, 8400, 0, 5040});
        for (int n = 1; n <= 6; n++) {
            long[] want = list(n);
            if (!Arrays.equals(want, cuts(n))) throw new IllegalStateException("the references differ for n = " + n);
            check(n, want);
        }
        for (int n = 7; n <= 40; n++) check(n, cuts(n));
        for (int n : new int[] {63, 64, 65, 100, 199, 256, 499, 500}) check(n, cuts(n));
        System.out.println("PASS " + cases + " cases");
    }
}
