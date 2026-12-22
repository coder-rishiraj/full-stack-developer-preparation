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
 * Tests for every "public class Main" on the Traffic Lights page (run by `npm run problems:verify`).
 * The largest inputs have x = 10^9 and n = 2 * 10^5. Two rungs cannot do that: walking along the
 * whole street (method "walkStreet") gets n * x up to 10^7 and x up to 10^6, and the sorted array
 * (method "scanGaps") gets n up to 10,000. Cases above a rung's size are skipped for it.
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

    static boolean walks, scans;                     // which slow rung this program is, if any

    /** Independent reference: sort the lights that stand after each addition. For small inputs. */
    static int[] brute(int x, int[] lights) {
        int[] answer = new int[lights.length];
        for (int i = 0; i < lights.length; i++) {
            int[] standing = Arrays.copyOf(lights, i + 1);
            Arrays.sort(standing);
            int longest = x - standing[i];
            for (int j = 0; j <= i; j++) longest = Math.max(longest, standing[j] - (j == 0 ? 0 : standing[j - 1]));
            answer[i] = longest;
        }
        return answer;
    }

    /** For streets up to 10^6: one bit per position, and a counter per length that only moves down. */
    static int[] withBits(int x, int[] lights) {
        BitSet stops = new BitSet(x + 1);
        stops.set(0);
        stops.set(x);
        int[] count = new int[x + 1];
        count[x] = 1;
        int longest = x;
        int[] answer = new int[lights.length];
        for (int i = 0; i < lights.length; i++) {
            int l = stops.previousSetBit(lights[i]), r = stops.nextSetBit(lights[i]);
            stops.set(lights[i]);
            count[r - l]--;
            count[lights[i] - l]++;
            count[r - lights[i]]++;
            while (count[longest] == 0) longest--;
            answer[i] = longest;
        }
        return answer;
    }

    static void check(int x, int[] lights, int[] want) throws Exception {
        inRange("x", x, 1, 1_000_000_000);
        inRange("n", lights.length, 1, 200_000);
        int[] sorted = lights.clone();
        Arrays.sort(sorted);
        for (int i = 0; i < sorted.length; i++) {
            inRange("p", sorted[i], 1, x - 1);
            if (i > 0 && sorted[i] == sorted[i - 1]) throw new IllegalStateException("bad test case: a light twice");
        }
        if (walks && (x > 1_000_000 || (long) x * lights.length > 10_000_000)) return;
        if (scans && lights.length > 10_000) return;
        if (want == null) want = lights.length <= 300 ? brute(x, lights) : withBits(x, lights);
        if (lights.length <= 300 && x <= 1_000_000 && !Arrays.equals(want, withBits(x, lights))) {
            throw new IllegalStateException("the two references disagree");
        }
        int[] got = numbers(run(x + " " + lights.length + "\n" + line(lights)));
        if (!Arrays.equals(want, got)) {
            throw new AssertionError(lights.length > 50 ? "wrong for x = " + x + ", n = " + lights.length
                    : "x = " + x + ", lights " + line(lights) + "want " + line(want) + "got " + line(got));
        }
        cases++;
    }

    static void expect(int x, String lights, String output) throws Exception {
        if (!Arrays.equals(numbers(output), brute(x, numbers(lights)))) {
            throw new IllegalStateException("the expected output in the test is wrong: " + output);
        }
        check(x, numbers(lights), numbers(output));
    }

    /** n different positions strictly between 0 and x, in random order. */
    static int[] random(Random rnd, int x, int n) {
        BitSet used = new BitSet();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            do {
                a[i] = 1 + rnd.nextInt(x - 1);
            } while (used.get(a[i]));
            used.set(a[i]);
        }
        return a;
    }

    public static void main(String[] args) throws Exception {
        walks = has("walkStreet");
        scans = has("scanGaps");
        refused(() -> check(1, new int[] {1}, null));
        refused(() -> check(8, new int[] {0}, null));
        refused(() -> check(8, new int[] {8}, null));
        refused(() -> check(8, new int[] {3, 3}, null));
        refused(() -> check(8, new int[0], null));
        refused(() -> check(1_000_000_001, new int[] {3}, null));

        // Examples and dry runs
        expect(8, "3 6 2", "5 3 3");
        expect(10, "5 2 7", "5 5 3");
        // Edge cases of section 3 and inputs of section 11
        expect(2, "1", "1");
        expect(4, "2 1 3", "2 2 1");
        expect(6, "1 5", "5 4");
        expect(1_000_000_000, "999999999", "999999999");
        expect(1_000_000_000, "1 500000000", "999999999 500000000");
        expect(20_000, "10000 5000", "10000 10000");
        // Official small tests
        expect(10, "1 2 3 4 5", "9 8 7 6 5");
        expect(10, "5 4 3 2 1", "5 5 5 5 5");
        expect(10, "2 3 6 4 1", "8 7 4 4 4");
        expect(10, "3 6 5 4 9", "7 4 4 4 3");
        expect(10, "9 3 6 1 4", "9 6 3 3 3");

        Random rnd = new Random(1);
        for (int i = 0; i < 1500; i++) {
            int x = 2 + rnd.nextInt(20);
            check(x, random(rnd, x, 1 + rnd.nextInt(x - 1)), null);
        }
        for (int i = 0; i < 60; i++) {
            check(1000, random(rnd, 1000, 1 + rnd.nextInt(300)), null);
            check(1_000_000_000, random(rnd, 1_000_000, 1 + rnd.nextInt(300)), null);
        }
        check(3000, random(rnd, 3000, 2999), null);                             // every position gets a light
        for (int n : new int[] {10_000, 200_000}) {
            check(n + 1, range(1, n), null);
            check(n + 1, range(n, 1), null);
            check(n + 1, random(rnd, n + 1, n), null);
            check(1_000_000, random(rnd, 1_000_000, n), null);
            int[] want = new int[n];                                           // x = 10^9: 1, 2, 3, ...
            for (int i = 0; i < n; i++) want[i] = 1_000_000_000 - (i + 1);
            check(1_000_000_000, range(1, n), want);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
