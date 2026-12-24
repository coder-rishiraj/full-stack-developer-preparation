import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Water Containers Moves page (run by `npm run problems:verify`).
 * Any list of moves is accepted if it is allowed and moves the smallest possible amount of water: the test
 * plays the printed moves, adds up the water, and compares with its own smallest total. This total comes from
 * a list of states per cost value, taken in rising order. For volumes up to 10, it is also compared with a
 * table that is improved by all moves until nothing changes. All a, b, x up to 13 are tested.
 * Slow rung: the program that tries all lists (method "tryAll") gets all of this too, but in the random part
 * at the end only volumes up to 50, because it needs up to 120 million calls for the largest volumes.
 */
class Tests {
    static int cases = 0;
    static int largest = Integer.MAX_VALUE;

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

    /** {new A, new B, amount} for one move, or null if the text is not a move. */
    static int[] play(int a, int b, int p, int q, String move) {
        switch (move) {
            case "FILL A": return new int[] {a, q, a - p};
            case "FILL B": return new int[] {p, b, b - q};
            case "EMPTY A": return new int[] {0, q, p};
            case "EMPTY B": return new int[] {p, 0, q};
            case "MOVE A B": {
                int r = Math.min(p + q, b);
                return new int[] {p + q - r, r, r - q};
            }
            case "MOVE B A": {
                int r = Math.min(p + q, a);
                return new int[] {r, p + q - r, r - p};
            }
            default: return null;
        }
    }

    static final String[] ALL = {"FILL A", "FILL B", "EMPTY A", "EMPTY B", "MOVE A B", "MOVE B A"};

    /** least[p] = smallest total to have p units in A, or -1. States wait in one linked list per total. */
    static int[] least(int a, int b) {
        int size = (a + 1) * (b + 1), open = 1;
        int[] total = new int[size];
        Arrays.fill(total, -1);
        int[] first = new int[1 << 12];
        Arrays.fill(first, -1);
        int[] state = new int[6 * (4 * (a + b) + 8)], next = new int[state.length];
        int entries = 1;
        next[0] = -1;
        first[0] = 0;
        int[] result = new int[a + 1];
        Arrays.fill(result, -1);
        for (int cost = 0; open > 0; cost++) {
            for (int e = first[cost & 4095]; e >= 0; e = first[cost & 4095]) {     // amounts are at most 1000
                first[cost & 4095] = next[e];
                open--;
                if (total[state[e]] >= 0) continue;
                total[state[e]] = cost;
                int p = state[e] / (b + 1), q = state[e] % (b + 1);
                if (result[p] < 0) result[p] = cost;
                for (String move : ALL) {
                    int[] s = play(a, b, p, q, move);
                    int to = s[0] * (b + 1) + s[1];
                    if (total[to] >= 0) continue;
                    state[entries] = to;
                    next[entries] = first[cost + s[2] & 4095];
                    first[cost + s[2] & 4095] = entries++;
                    open++;
                }
            }
        }
        if (Math.max(a, b) <= 10 && !Arrays.equals(result, slow(a, b))) throw new IllegalStateException("the reference is wrong");
        return result;
    }

    static int[] slow(int a, int b) {
        int far = 1 << 28;
        int[][] total = new int[a + 1][b + 1];
        for (int[] row : total) Arrays.fill(row, far);
        total[0][0] = 0;
        for (boolean changed = true; changed; ) {
            changed = false;
            for (int p = 0; p <= a; p++) {
                for (int q = 0; q <= b; q++) {
                    for (String move : ALL) {
                        int[] s = play(a, b, p, q, move);
                        if (total[p][q] + s[2] < total[s[0]][s[1]]) {
                            total[s[0]][s[1]] = total[p][q] + s[2];
                            changed = true;
                        }
                    }
                }
            }
        }
        int[] result = new int[a + 1];
        for (int p = 0; p <= a; p++) {
            int min = far;
            for (int v : total[p]) min = Math.min(min, v);
            result[p] = min == far ? -1 : min;
        }
        return result;
    }

    static void check(int a, int b, int x, int[] least) throws Exception {
        if (Math.min(a, Math.min(b, x)) < 1 || Math.max(a, Math.max(b, x)) > 1000) throw new IllegalStateException("bad input");
        if (Math.max(a, b) > largest) return;
        int want = x <= a ? least[x] : -1;
        String name = a + " " + b + " " + x + ": ";
        String[] lines = run(a + " " + b + " " + x + "\n").trim().split("\n");
        if (want < 0) {
            if (lines.length != 1 || !lines[0].equals("-1")) throw new AssertionError(name + "expected -1, got " + lines[0]);
        } else {
            String[] head = lines[0].trim().split(" ");
            if (head.length != 2) throw new AssertionError(name + "bad first line " + lines[0]);
            if (Integer.parseInt(head[0]) != lines.length - 1) throw new AssertionError(name + "wrong number of moves");
            int p = 0, q = 0, sum = 0;
            for (int i = 1; i < lines.length; i++) {
                int[] s = play(a, b, p, q, lines[i].trim());
                if (s == null) throw new AssertionError(name + "unknown move " + lines[i]);
                if (s[2] == 0) throw new AssertionError(name + "move " + i + " moves no water");
                p = s[0];
                q = s[1];
                sum += s[2];
            }
            if (p != x) throw new AssertionError(name + "A holds " + p);
            if (sum != Integer.parseInt(head[1])) throw new AssertionError(name + "the moves use " + sum + ", not " + head[1]);
            if (sum != want) throw new AssertionError(name + "the moves use " + sum + ", but " + want + " is possible");
        }
        cases++;
    }

    static void check(int a, int b, int x, int expected) throws Exception {
        int[] least = least(a, b);
        if ((x <= a ? least[x] : -1) != expected) throw new IllegalStateException("bad expected value: " + a + " " + b + " " + x);
        check(a, b, x, least);
    }

    static void refuse(int a, int b, int x) throws Exception {
        try {
            check(a, b, x, new int[1]);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        refuse(0, 1, 1);
        refuse(1, 1001, 1);
        refuse(1, 1, 0);

        // Examples, dry runs, edge cases of the page, and the stored official tests
        check(5, 3, 4, 19);
        check(1, 1, 1, 1);
        check(1, 1, 2, -1);
        check(2, 2, 1, -1);
        check(123, 456, 42, 10530);
        check(1000, 999, 123, 367755);
        check(1000, 998, 123, -1);
        check(10, 7, 7, 14);
        check(5, 1, 3, 6);
        check(2, 3, 1, 7);
        check(3, 5, 3, 3);
        check(3, 5, 4, -1);
        check(6, 4, 6, 6);
        check(1000, 998, 1, -1);
        check(999, 1000, 500, 1496500);
        for (int a = 1; a <= 13; a++) {
            for (int b = 1; b <= 13; b++) {
                int[] least = least(a, b);
                for (int x = 1; x <= 14; x++) check(a, b, x, least);
            }
        }
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("tryAll")) largest = 50;
        Random random = new Random(3213);
        for (int most : new int[] {40, 200, 1000}) {
            for (int round = 0; round < 40; round++) {
                int a = 1 + random.nextInt(most), b = 1 + random.nextInt(most);
                int[] least = least(a, b);
                for (int i = 0; i < 8; i++) check(a, b, 1 + random.nextInt(a), least);
            }
        }
        for (int[] v : new int[][] {{1000, 999}, {999, 1000}, {1000, 1}, {1, 1000}, {997, 610}, {1000, 1000}, {1000, 500}}) {
            int[] least = least(v[0], v[1]);
            for (int x : new int[] {1, 2, 499, 500, 501, 998, 999, 1000}) check(v[0], v[1], x, least);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
