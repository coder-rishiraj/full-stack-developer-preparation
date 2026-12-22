import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/**
 * Tests for every "public class Main" on the Tower of Hanoi page (run by `npm run problems:verify`).
 * The printed moves are played on three stacks, which rejects an illegal move. The minimum number of
 * moves comes from an independent breadth-first search for n up to 7, and from 2^n - 1 above that.
 * The program that searches all positions (method "stackOf") only gets n up to 12.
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

    /** Null if the output solves the puzzle in exactly "minimum" moves, otherwise what is wrong. */
    static String problem(int n, int minimum, String output) {
        String[] lines = output.split("\n");
        if (!lines[0].equals("" + minimum)) return "first line " + lines[0] + " instead of " + minimum;
        if (lines.length != minimum + 1) return "announced " + lines[0] + " moves, printed " + (lines.length - 1);
        List<Deque<Integer>> stacks = new ArrayList<>();
        for (int s = 0; s < 3; s++) stacks.add(new ArrayDeque<>());
        for (int disk = n; disk >= 1; disk--) stacks.get(0).push(disk);
        for (int i = 1; i < lines.length; i++) {
            if (!lines[i].matches("[123] [123]")) return "not a move: " + lines[i];
            int a = lines[i].charAt(0) - '1', b = lines[i].charAt(2) - '1';
            if (stacks.get(a).isEmpty()) return "move " + i + " takes from an empty stack";
            int disk = stacks.get(a).pop();
            if (!stacks.get(b).isEmpty() && stacks.get(b).peek() < disk) return "move " + i + " puts disk " + disk + " on a smaller one";
            stacks.get(b).push(disk);
        }
        return stacks.get(2).size() == n ? null : "not every disk is on the right";
    }

    /** The fewest moves, found by searching all positions; a position is one digit 0-2 per disk. */
    static int fewest(int n) {
        int size = (int) Math.pow(3, n);
        int[] distance = new int[size];
        Arrays.fill(distance, -1);
        Deque<Integer> queue = new ArrayDeque<>();
        distance[0] = 0;
        queue.add(0);
        while (!queue.isEmpty()) {
            int position = queue.poll();
            for (int a = 0; a < 3; a++) {
                for (int b = 0; b < 3; b++) {
                    int topA = n, topB = n, weight = 0;
                    for (int d = n - 1, p = size / 3; d >= 0; d--, p /= 3) {
                        int s = position / p % 3;
                        if (s == a) {
                            topA = d;
                            weight = p;
                        }
                        if (s == b) topB = d;
                    }
                    if (a == b || topA >= topB) continue;
                    int next = position + (b - a) * weight;
                    if (distance[next] == -1) {
                        distance[next] = distance[position] + 1;
                        queue.add(next);
                    }
                }
            }
        }
        return distance[size - 1];
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > 16) throw new IllegalStateException("bad test case: n = " + n);
        int minimum = (1 << n) - 1;
        if (n <= 7 && fewest(n) != minimum) throw new IllegalStateException("2^n - 1 is not the minimum for n = " + n);
        String wrong = problem(n, minimum, run(n + "\n"));
        if (wrong != null) throw new AssertionError("n = " + n + ": " + wrong);
        cases++;
    }

    static void expect(int n, String output) throws Exception {
        String got = run(n + "\n");
        if (!got.equals(output)) throw new AssertionError("n = " + n + ": the page shows\n" + output + "but the program prints\n" + got);
        check(n);
    }

    static void rejects(int n, int minimum, String output) {
        if (problem(n, minimum, output) == null) throw new IllegalStateException("the checker accepted a wrong solution:\n" + output);
    }

    public static void main(String[] args) throws Exception {
        // The checker itself: an illegal move, the wrong goal, a wrong count, a detour
        rejects(2, 3, "3\n1 3\n1 3\n2 3\n");
        rejects(2, 3, "3\n1 3\n1 2\n3 2\n");
        rejects(2, 3, "2\n1 2\n1 3\n2 3\n");
        rejects(1, 1, "2\n1 2\n2 3\n");
        for (int bad : new int[] {0, 17}) {
            boolean refused = false;
            try {
                check(bad);
            } catch (IllegalStateException e) {
                refused = true;
            }
            if (!refused) throw new AssertionError("n = " + bad + " was not refused");
        }

        // The move lists shown on the page
        expect(1, "1\n1 3\n");
        expect(2, "3\n1 2\n1 3\n2 3\n");
        expect(3, "7\n1 3\n1 2\n3 2\n1 3\n2 1\n2 3\n1 3\n");
        // Every size the program can handle, odd and even
        int most = has("stackOf") ? 12 : 16;
        for (int n = 1; n <= most; n++) check(n);
        System.out.println("PASS " + cases + " cases");
    }
}
