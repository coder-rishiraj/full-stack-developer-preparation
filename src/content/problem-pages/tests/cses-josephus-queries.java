import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Josephus Queries page (run by `npm run problems:verify`).
 * Small n: the whole removal order from an array that is rebuilt after every removal.
 * Large n: two independent checks, the step-by-step renumbering (cost k, so k up to 100,000) and, for the last
 * child, the known closed form 2 * (n - p) + 1 with p the largest power of two up to n.
 * Slow rungs: "kthBySimulation" builds the circle, so it only gets n up to 3,000. "kthByRemovals" loops k times,
 * so it only gets files whose k add up to at most 200,000,000.
 */
class Tests {
    static final int MAX = 1_000_000_000;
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

    static int[] order(int n) {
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

    static int stepByStep(int n, int k) {
        long place = n - k + 1 == 1 ? 0 : 1;
        for (long size = n - k + 2; size <= n; size++) place = (place + 2) % size;
        return (int) place + 1;
    }

    static void check(List<int[]> queries, List<Integer> want) throws Exception {
        if (queries.isEmpty() || queries.size() > 100_000) throw new IllegalStateException("bad number of queries: " + queries.size());
        StringBuilder input = new StringBuilder().append(queries.size()).append('\n');
        long largest = 0, work = 0;
        for (int[] q : queries) {
            if (q[0] < 1 || q[0] > MAX || q[1] < 1 || q[1] > q[0]) throw new IllegalStateException("bad query: " + Arrays.toString(q));
            input.append(q[0]).append(' ').append(q[1]).append('\n');
            largest = Math.max(largest, q[0]);
            work += q[1];
        }
        if (has("kthBySimulation") && largest > 3000) return;
        if (has("kthByRemovals") && work > 200_000_000) return;
        int[] got = numbers(run(input.toString()));
        if (got.length != want.size()) throw new AssertionError("expected " + want.size() + " answers, got " + got.length);
        for (int i = 0; i < got.length; i++) {
            if (got[i] != want.get(i)) {
                throw new AssertionError(Arrays.toString(queries.get(i)) + ": expected " + want.get(i) + ", got " + got[i]);
            }
        }
        cases += got.length;
    }

    static void expect(int[]... queriesAndAnswers) throws Exception {
        List<int[]> queries = new ArrayList<>();
        List<Integer> want = new ArrayList<>();
        for (int[] q : queriesAndAnswers) {
            queries.add(new int[] {q[0], q[1]});
            want.add(q[2]);
        }
        check(queries, want);
    }

    static void rejects(int n, int k) throws Exception {
        boolean refused = false;
        try {
            expect(new int[] {n, k, 1});
        } catch (IllegalStateException e) {
            refused = true;
        }
        if (!refused) throw new AssertionError(n + " " + k + " was not refused");
    }

    public static void main(String[] args) throws Exception {
        rejects(0, 0);
        rejects(5, 0);
        rejects(5, 6);
        rejects(MAX + 1, 1);

        // The example and the traces on the page
        expect(new int[][] {{7, 1, 2}, {7, 3, 6}, {2, 2, 1}, {1337, 1313, 1107}});
        expect(new int[][] {{7, 6, 3}, {1, 1, 1}, {7, 4, 1}, {7, 7, 7}, {8, 4, 8}, {8, 5, 3}, {8, 8, 1}});
        // Every query up to n = 300
        List<int[]> queries = new ArrayList<>();
        List<Integer> want = new ArrayList<>();
        for (int n = 1; n <= 300; n++) {
            int[] order = order(n);
            for (int k = 1; k <= n; k++) {
                if (stepByStep(n, k) != order[k - 1]) throw new IllegalStateException("the references differ at " + n + " " + k);
                queries.add(new int[] {n, k});
                want.add(order[k - 1]);
            }
        }
        check(queries, want);
        // One larger circle completely
        queries.clear();
        want.clear();
        int[] order = order(2999);
        for (int k = 1; k <= 2999; k += 7) {
            queries.add(new int[] {2999, k});
            want.add(order[k - 1]);
        }
        check(queries, want);
        // Large n, small k: the renumbering is affordable
        Random random = new Random(2164);
        queries.clear();
        want.clear();
        for (int i = 0; i < 1000; i++) {
            int n = MAX - random.nextInt(900_000_000), k = 1 + random.nextInt(100_000);
            queries.add(new int[] {n, k});
            want.add(stepByStep(n, k));
        }
        check(queries, want);
        // The largest input, and the last child of 100,000 large circles
        expect(new int[][] {{MAX, 1, 2}, {MAX, MAX / 2, MAX}, {MAX, MAX / 2 + 1, 3}, {MAX, MAX - 1, 389387265}, {MAX, MAX, 926258177},
            {999_999_999, 999_999_998, 389387263}, {MAX, 777_777_777, 222222213}, {999_999_937, 500_000_001, 129}});
        queries.clear();
        want.clear();
        for (int i = 0; i < 100_000; i++) {
            int n = i < 60 ? Math.max(1, Math.min(MAX, (1 << i / 2) + i % 2)) : MAX - random.nextInt(MAX);
            queries.add(new int[] {n, n});
            want.add(2 * (n - Integer.highestOneBit(n)) + 1);
        }
        check(queries, want);
        System.out.println("PASS " + cases + " cases");
    }
}
