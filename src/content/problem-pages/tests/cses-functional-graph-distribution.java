import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Tests for every "public class Main" on the Functional Graph Distribution page (run by `npm run problems:verify`).
 * n <= 6: all graphs are listed, and a union-find structure counts the components. All n: the answers are computed as
 * the coefficients of a polynomial that is evaluated from the inside. The guard checks this polynomial at three
 * places with a known value: at 1 it is n^n, at -1 it is -n^(n-1), at -2 it is -2n^(n-2). The last line must be 1.
 * Slow rungs: the program that tries all graphs (method "components") gets n <= 7. The one with a table over
 * components and nodes (method "parts") gets n <= 400. The third one gets everything, also n = 5000.
 */
class Tests {
    static final long P = 1_000_000_007;
    static int cases = 0;
    static int largest = 5000;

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

    static long power(long a, long b) {
        long result = 1;
        for (a %= P; b > 0; b /= 2, a = a * a % P) if (b % 2 == 1) result = result * a % P;
        return result;
    }

    /** answers[0] * x + answers[1] * x^2 + ... */
    static long value(long[] answers, long x) {
        long v = 0;
        for (int i = answers.length - 1; i >= 0; i--) v = (v + answers[i]) % P * ((x + P) % P) % P;
        return v;
    }

    static void check(int n, long[] want) throws Exception {
        if (n < 1 || n > 5000) throw new IllegalStateException("bad n: " + n);
        if (want.length != n) throw new IllegalStateException("there must be n lines");
        boolean right = want[n - 1] == 1 && value(want, 1) == power(n, n) && value(want, -1) == P - power(n, n - 1);
        if (n > 1) right &= value(want, -2) == P - 2 * power(n, n - 2) % P;
        if (!right) throw new IllegalStateException("wrong expected values for n = " + n);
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

    static int find(int[] parent, int v) {
        while (parent[v] != v) v = parent[v];
        return v;
    }

    static long[] list(int n) {
        long[] answer = new long[n];
        int graphs = 1;
        for (int i = 0; i < n; i++) graphs *= n;
        for (int g = 0; g < graphs; g++) {
            int[] parent = new int[n];
            for (int v = 0; v < n; v++) parent[v] = v;
            int parts = n;
            for (int v = 0, rest = g; v < n; v++, rest /= n) {
                int a = find(parent, v), b = find(parent, rest % n);
                if (a != b) {
                    parent[a] = b;
                    parts--;
                }
            }
            answer[parts - 1]++;
        }
        return answer;
    }

    /** Sum over c of weight(c) * x(x+1)...(x+c-1), from the inside to the outside. */
    static long[] polynomial(int n) {
        long[] q = new long[n];
        q[0] = 1;                                       // c = n
        long choose = 1;                                // (n choose c)
        for (int c = n - 1; c >= 1; c--) {
            choose = choose * (c + 1) % P * power(n - c, P - 2) % P;
            long weight = choose * c % P * power(n, n - c - 1) % P;
            for (int i = n - c; i >= 1; i--) q[i] = (q[i - 1] + q[i] * c) % P;
            q[0] = (q[0] * c + weight) % P;
        }
        return q;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("components")) largest = 7;
            if (m.getName().equals("parts")) largest = 400;
        }
        refuse(0);
        refuse(5001, new long[5001]);
        refuse(3, 17, 9);
        refuse(3, 18, 8, 1);
        refuse(3, 17, 10, 0);

        check(1, new long[] {1});
        check(2, new long[] {3, 1});
        check(3, new long[] {17, 9, 1});
        check(4, new long[] {142, 95, 18, 1});
        check(5, new long[] {1569, 1220, 305, 30, 1});
        for (int n = 1; n <= 7; n++) {
            long[] want = list(n);
            if (!Arrays.equals(want, polynomial(n))) throw new IllegalStateException("the references differ for n = " + n);
            check(n, want);
        }
        for (int n = 8; n <= 60; n++) check(n, polynomial(n));
        for (int n : new int[] {99, 100, 101, 256, 400, 666, 1000, 2047, 4999, 5000}) check(n, polynomial(n));
        System.out.println("PASS " + cases + " cases");
    }
}
