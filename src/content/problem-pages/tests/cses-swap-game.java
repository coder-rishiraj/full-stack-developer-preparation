import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Swap Game page (run by `npm run problems:verify`).
 * The expected values come from one search over all 9! grids that starts at the sorted grid and stores
 * a grid as a nine-digit number. Slow rung: trying every sequence of swaps (method "solvable") makes up
 * to 12^k attempts for an answer of k, so it only gets grids whose answer is at most 5.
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

    interface Attempt {
        void run() throws Exception;
    }

    static void refuse(String what, Attempt attempt) throws Exception {
        try {
            attempt.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + what);
    }

    static final int[] TENS = {100_000_000, 10_000_000, 1_000_000, 100_000, 10_000, 1_000, 100, 10, 1};
    static final Map<Integer, Integer> DIST = new HashMap<>();

    static void searchAll() {
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        DIST.put(123_456_789, 0);
        queue.add(123_456_789);
        while (!queue.isEmpty()) {
            int g = queue.poll(), d = DIST.get(g);
            for (int i = 0; i < 9; i++) {
                for (int j : new int[] {i + 1, i + 3}) {
                    if (j > 8 || (j == i + 1 && j % 3 == 0)) continue;
                    int a = g / TENS[i] % 10, b = g / TENS[j] % 10;
                    int next = g + (b - a) * TENS[i] + (a - b) * TENS[j];
                    if (DIST.putIfAbsent(next, d + 1) == null) queue.add(next);
                }
            }
        }
    }

    static void check(int grid, int expected) throws Exception {
        Integer real = DIST.get(grid);
        if (real == null) throw new IllegalStateException("not a grid with the numbers 1 to 9: " + grid);
        if (real != expected) throw new IllegalStateException("wrong expected value for " + grid);
        check(grid);
    }

    static void check(int grid) throws Exception {
        int expected = DIST.get(grid);
        if (slow && expected > 5) return;
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < 9; i++) in.append(grid / TENS[i] % 10).append(i % 3 == 2 ? '\n' : ' ');
        int[] out = numbers(run(in.toString()));
        if (out.length != 1 || out[0] != expected) throw new AssertionError(grid + ": expected " + expected + " but got " + Arrays.toString(out));
        cases++;
    }

    static boolean slow;

    public static void main(String[] args) throws Exception {
        slow = has("solvable");
        searchAll();
        if (DIST.size() != 362_880) throw new IllegalStateException("not every grid was reached");
        refuse("a repeated number", () -> check(113_456_789, 1));
        refuse("a wrong expected value", () -> check(213_456_789, 2));

        // Example, dry runs and edge cases on the page
        check(213_759_846, 4);
        check(123_456_789, 0);
        check(213_456_789, 1);
        check(231_456_789, 2);
        check(321_456_789, 3);
        check(423_156_789, 1);
        check(987_654_321, 16);
        // Random grids: any, and near the goal
        Random random = new Random(1670);
        Integer[] grids = DIST.keySet().toArray(new Integer[0]);
        Arrays.sort(grids);
        for (int t = 0; t < 12; t++) check(grids[random.nextInt(grids.length)]);
        int near = 0;
        while (near < 25) {
            int grid = grids[random.nextInt(grids.length)];
            if (DIST.get(grid) <= 5) {
                check(grid);
                near++;
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
