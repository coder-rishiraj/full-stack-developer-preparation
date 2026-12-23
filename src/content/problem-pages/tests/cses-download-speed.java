import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Download Speed page (run by `npm run problems:verify`).
 * The expected speed of a small network is the cheapest of all splits into a server side and a Kotivalo side.
 * For large networks it comes from a push-relabel program below, a method that the page does not use.
 * Slow rung: the program that tries every amount (a method "collect") gets only networks with at most 8
 * connections and speeds up to 5. Wrong rung: the program that never takes anything back (a method "fillRoutes")
 * may print too little, but never too much, and 0 only if the answer is 0.
 */
class Tests {
    static int cases = 0;
    static boolean tiny = false, mayBeTooSmall = false;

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

    /** Refuses input that the statement does not allow. net holds a, b, c for each connection. */
    static void valid(int n, int[] net) {
        if (n < 1 || n > 500) throw new IllegalStateException("bad n: " + n);
        if (net.length % 3 != 0 || net.length < 3 || net.length > 3_000) throw new IllegalStateException("bad m");
        for (int i = 0; i < net.length; i++) {
            int high = i % 3 == 2 ? 1_000_000_000 : n;
            if (net[i] < 1 || net[i] > high) throw new IllegalStateException("bad number: " + net[i]);
        }
    }

    /** The cheapest split of the computers with 1 on one side and n on the other. */
    static long cheapestSplit(int n, int[] net) {
        long best = Long.MAX_VALUE;
        for (int side = 1; side < 1 << (n - 1); side += 2) {        // bit v - 1 = v is on the side of the server
            long sum = 0;
            for (int i = 0; i < net.length; i += 3) {
                if ((side >> (net[i] - 1) & 1) == 1 && (side >> (net[i + 1] - 1) & 1) == 0) sum += net[i + 2];
            }
            best = Math.min(best, sum);
        }
        return best;
    }

    /** Push-relabel on a table of speeds. */
    static long reference(int n, int[] net) {
        long[][] room = new long[n + 1][n + 1];
        for (int i = 0; i < net.length; i += 3) if (net[i] != net[i + 1]) room[net[i]][net[i + 1]] += net[i + 2];
        int[] height = new int[n + 1];
        long[] extra = new long[n + 1];
        height[1] = n;
        for (int v = 2; v <= n; v++) {
            extra[v] = room[1][v];
            room[v][1] += room[1][v];
            room[1][v] = 0;
        }
        for (boolean busy = true; busy; ) {
            busy = false;
            for (int v = 2; v < n; v++) {
                while (extra[v] > 0) {
                    busy = true;
                    int lowest = Integer.MAX_VALUE;
                    for (int w = 1; w <= n && extra[v] > 0; w++) {
                        if (room[v][w] == 0) continue;
                        if (height[v] != height[w] + 1) {
                            lowest = Math.min(lowest, height[w]);
                            continue;
                        }
                        long amount = Math.min(extra[v], room[v][w]);
                        room[v][w] -= amount;
                        room[w][v] += amount;
                        extra[v] -= amount;
                        extra[w] += amount;
                    }
                    if (extra[v] > 0 && lowest != Integer.MAX_VALUE) height[v] = Math.max(height[v], lowest + 1);
                }
            }
        }
        return extra[n];
    }

    static void expect(long answer, int n, int... net) throws Exception {
        valid(n, net);
        long truth = n == 1 ? 0 : n <= 10 ? cheapestSplit(n, net) : reference(n, net);
        if (truth != answer) throw new IllegalStateException("bad expected value " + answer + ", not " + truth);
        int m = net.length / 3, fastest = 0;
        for (int i = 2; i < net.length; i += 3) fastest = Math.max(fastest, net[i]);
        if (tiny && (m > 8 || fastest > 5)) return;
        StringBuilder text = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int i = 0; i < net.length; i++) text.append(net[i]).append(i % 3 == 2 ? '\n' : ' ');
        String got = run(text.toString()).trim();
        boolean ok = got.equals(Long.toString(answer));
        if (mayBeTooSmall && !ok) {
            long value = Long.parseLong(got);
            ok = value < answer && value > 0;
        }
        if (!ok) throw new AssertionError("n = " + n + (m <= 30 ? " " + Arrays.toString(net) : ", m = " + m) + ": " + got + ", not " + answer);
        cases++;
    }

    static void refuse(long answer, int n, int... net) throws Exception {
        try {
            expect(answer, n, net);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(net));
    }

    static int[] random(int n, int m, int fastest, Random r) {
        int[] net = new int[3 * m];
        for (int i = 0; i < net.length; i++) net[i] = 1 + r.nextInt(i % 3 == 2 ? fastest : n);
        return net;
    }

    /** Columns of `width` computers between 1 and n. Connections lead mostly to the next column. */
    static int[] columns(int n, int m, int width, int fastest, Random r) {
        int[] net = new int[3 * m];
        for (int i = 0; i < m; i++) {
            int a = i < width ? 1 : 2 + r.nextInt(n - 2);
            int b = i < width ? 2 + i : Math.min(n, Math.max(2, a + (r.nextInt(5) == 0 ? -1 : 1) * width - 1 + r.nextInt(3)));
            net[3 * i] = a;
            net[3 * i + 1] = b;
            net[3 * i + 2] = 1 + r.nextInt(fastest);
        }
        return net;
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("collect")) tiny = true;
            if (method.getName().equals("fillRoutes")) mayBeTooSmall = true;
        }
        refuse(0, 0, 1, 1, 1);
        refuse(0, 2);
        refuse(1, 2, 1, 3, 1);
        refuse(0, 2, 1, 2, 0);
        refuse(5, 2, 1, 2, 4);                              // wrong expected value

        // Examples, dry runs, edge cases
        int[] undo = {1, 3, 2, 1, 2, 3, 2, 4, 2, 2, 3, 2, 3, 4, 3};
        expect(6, 4, 1, 2, 3, 2, 4, 2, 1, 3, 4, 3, 4, 5, 4, 1, 3);
        expect(5, 4, undo);
        if (mayBeTooSmall && !run("4 5\n1 3 2\n1 2 3\n2 4 2\n2 3 2\n3 4 3\n").trim().equals("4")) throw new AssertionError("the page says 4");
        expect(0, 2, 2, 1, 5);
        expect(3, 2, 1, 2, 3);
        expect(5, 2, 1, 2, 3, 1, 2, 2);
        expect(1, 3, 1, 1, 5, 1, 2, 1, 2, 2, 4, 2, 3, 5, 3, 3, 2);
        expect(2, 3, 2, 1, 4, 1, 2, 3, 2, 3, 2, 3, 2, 5);
        expect(0, 1, 1, 1, 5);
        int big = 1_000_000_000;
        expect(3L * big, 2, 1, 2, big, 1, 2, big, 1, 2, big);
        expect(2, 3, 2, 1, 4, 1, 2, 3, 2, 3, 2, 3, 2, 5, 2, 2, 1);
        expect(2L * big, 4, 1, 2, big, 1, 3, big, 2, 3, 1, 2, 4, big, 3, 4, big);
        // 48 connections for which "always deeper first" needs 2,226 routes
        expect(25_165_824L, 16, SLOW);

        Random r = new Random(45);
        for (int t = 0; t < 4000; t++) {
            int n = 2 + r.nextInt(6), m = 1 + r.nextInt(8);
            int[] net = random(n, m, 1 + r.nextInt(4), r);
            expect(cheapestSplit(n, net), n, net);
        }
        for (int t = 0; t < 1500; t++) {
            int n = 2 + r.nextInt(9), m = 1 + r.nextInt(30);
            int[] net = random(n, m, t % 2 == 0 ? 10 : big, r);
            long answer = cheapestSplit(n, net);
            if (n > 1 && reference(n, net) != answer) throw new IllegalStateException("the two references differ");
            expect(answer, n, net);
        }
        // The largest inputs
        for (int width : new int[] {2, 5, 20, 60}) {
            int[] net = columns(500, 1000, width, big, r);
            expect(reference(500, net), 500, net);
        }
        for (int n : new int[] {20, 60, 150, 231}) {
            int[] net = n == 231 ? columns(n, 1000, 41, big, r) : random(n, 1000, big, r);
            expect(reference(n, net), n, net);
        }
        int[] all = new int[3000], line = new int[3 * 499];
        for (int i = 0; i < 1000; i++) {
            all[3 * i] = 1;
            all[3 * i + 1] = 500;
            all[3 * i + 2] = big;
        }
        expect(1_000_000_000_000L, 500, all);
        for (int i = 0; i < 499; i++) {
            line[3 * i] = i + 1;
            line[3 * i + 1] = i + 2;
            line[3 * i + 2] = big - i;
        }
        expect(big - 498, 500, line);
        System.out.println("PASS " + cases + " cases");
    }

    static final int[] SLOW = {
        7, 9, 8388608, 13, 6, 8192, 10, 16, 524288, 13, 7, 2048, 14, 16, 134217728, 3, 7, 67108864,
        1, 2, 536870912, 12, 9, 134217728, 11, 2, 134217728, 9, 14, 268435456, 9, 10, 262144, 1, 3, 4194304,
        5, 12, 4194304, 15, 14, 268435456, 12, 15, 8388608, 2, 16, 2097152, 4, 2, 4194304, 4, 8, 16384,
        10, 3, 67108864, 12, 2, 256, 8, 10, 16384, 5, 4, 32768, 1, 5, 2097152, 8, 2, 4194304,
        4, 10, 65536, 9, 5, 8192, 10, 11, 65536, 8, 13, 4096, 8, 9, 128, 6, 15, 4096,
        4, 6, 64, 6, 9, 8, 12, 7, 1024, 7, 11, 262144, 15, 11, 16384, 13, 11, 2048,
        12, 8, 16, 5, 6, 1, 12, 9, 8, 1, 9, 16777216, 8, 15, 32, 9, 15, 1,
        10, 12, 16, 3, 11, 524288, 15, 12, 2, 6, 12, 2, 4, 8, 256, 5, 10, 64,
    };
}
