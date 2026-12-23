import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Police Chase page (run by `npm run problems:verify`).
 * Any smallest set of streets is accepted. The printed streets must be in the input, all different, and without
 * them no route may be left. The smallest number comes from all splits of the crossings (at most 10 crossings) or
 * from a push-relabel program, a method that the page does not use.
 * Slow rungs: the program that tries all sets of streets (a method "close") gets at most 14 streets, and the one
 * that tries all splits (a method "onBorder") gets at most 14 crossings.
 */
class Tests {
    static int cases = 0;
    static int streetLimit = Integer.MAX_VALUE, crossingLimit = Integer.MAX_VALUE;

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

    static int key(int a, int b) {
        return Math.min(a, b) * 1_000 + Math.max(a, b);
    }

    /** Refuses input that the statement does not allow. */
    static void valid(int n, int[] ends) {
        if (n < 2 || n > 500) throw new IllegalStateException("bad n: " + n);
        if (ends.length % 2 != 0 || ends.length < 2 || ends.length > 2_000) throw new IllegalStateException("bad m");
        Set<Integer> streets = new HashSet<>();
        for (int v : ends) if (v < 1 || v > n) throw new IllegalStateException("bad crossing: " + v);
        for (int i = 0; i < ends.length; i += 2) {
            if (!streets.add(key(ends[i], ends[i + 1]))) throw new IllegalStateException("a street appears twice");
        }
    }

    static int smallestSplit(int n, int[] ends) {
        int best = Integer.MAX_VALUE;
        for (int side = 1; side < 1 << (n - 1); side += 2) {
            int border = 0;
            for (int i = 0; i < ends.length; i += 2) {
                if ((side >> (ends[i] - 1) & 1) != (side >> (ends[i + 1] - 1) & 1)) border++;
            }
            best = Math.min(best, border);
        }
        return best;
    }

    static int pushRelabel(int n, int[] ends) {
        int[][] room = new int[n + 1][n + 1];
        for (int i = 0; i < ends.length; i += 2) {
            if (ends[i] == ends[i + 1]) continue;
            room[ends[i]][ends[i + 1]]++;
            room[ends[i + 1]][ends[i]]++;
        }
        int[] height = new int[n + 1], extra = new int[n + 1];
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
                        int amount = Math.min(extra[v], room[v][w]);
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

    /** What is wrong with an output that should close `k` streets, or null. */
    static String wrong(int k, int n, int[] ends, String[] got) {
        if (!got[0].equals(Integer.toString(k))) return "first line " + got[0] + ", not " + k;
        if (got.length != 1 + 2 * k) return "not " + k + " streets";
        Set<Integer> open = new HashSet<>();
        for (int i = 0; i < ends.length; i += 2) open.add(key(ends[i], ends[i + 1]));
        for (int i = 1; i < got.length; i += 2) {
            if (!open.remove(key(Integer.parseInt(got[i]), Integer.parseInt(got[i + 1])))) return "no such street, or printed twice";
        }
        boolean[] reached = new boolean[n + 1];
        reached[1] = true;
        for (boolean changed = true; changed; ) {
            changed = false;
            for (int street : open) {
                int a = street / 1_000, b = street % 1_000;
                if (reached[a] == reached[b]) continue;
                reached[a] = reached[b] = true;
                changed = true;
            }
        }
        return reached[n] ? "there is still a route" : null;
    }

    static void expect(int k, int n, int... ends) throws Exception {
        valid(n, ends);
        int truth = n <= 10 ? smallestSplit(n, ends) : pushRelabel(n, ends);
        if (truth != k) throw new IllegalStateException("bad expected value " + k + ", not " + truth);
        int m = ends.length / 2;
        if (m > streetLimit || n > crossingLimit) return;
        StringBuilder text = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String[] got = run(text.toString()).trim().split("\\s+");
        String problem = wrong(k, n, ends, got);
        if (problem != null) {
            String shown = m <= 30 ? Arrays.toString(ends) + " -> " + String.join(" ", got) : "m = " + m;
            throw new AssertionError("n = " + n + ", " + shown + ": " + problem);
        }
        cases++;
    }

    static void refuse(int k, int n, int... ends) throws Exception {
        try {
            expect(k, n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    static int[] random(int n, int m, Random r) {
        int[] ends = new int[2 * m];
        Set<Integer> streets = new HashSet<>();
        for (int i = 0; i < m; ) {
            int a = 1 + r.nextInt(n), b = 1 + r.nextInt(n);
            if (a == b || !streets.add(key(a, b))) continue;
            ends[2 * i] = a;
            ends[2 * i + 1] = b;
            i++;
        }
        return ends;
    }

    static int[] grid(int rows, int columns) {
        int[] ends = new int[2 * (rows * (columns - 1) + columns * (rows - 1))];
        int at = 0;
        for (int v = 1; v <= rows * columns; v++) {
            if (v % columns != 0) {
                ends[at++] = v;
                ends[at++] = v + 1;
            }
            if (v + columns <= rows * columns) {
                ends[at++] = v + columns;
                ends[at++] = v;
            }
        }
        return ends;
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("close")) streetLimit = 14;
            if (method.getName().equals("onBorder")) crossingLimit = 14;
        }
        refuse(0, 1, 1, 1);
        refuse(0, 2);
        refuse(1, 3, 1, 4);
        refuse(1, 3, 1, 3, 3, 1);
        refuse(2, 2, 1, 2);                                 // wrong expected value
        if (wrong(1, 3, new int[] {1, 2, 2, 3}, "1 1 3".split(" ")) == null) throw new AssertionError("unknown street accepted");
        if (wrong(1, 3, new int[] {1, 2, 1, 3}, "1 1 2".split(" ")) == null) throw new AssertionError("open route accepted");

        // Examples, dry runs, edge cases
        expect(2, 4, 1, 2, 1, 3, 2, 3, 3, 4, 1, 4);
        expect(2, 6, 1, 2, 1, 3, 1, 4, 2, 3, 3, 6, 4, 5, 4, 6, 5, 6);
        expect(1, 2, 1, 2);
        expect(1, 3, 2, 1, 3, 2);
        expect(0, 5, 1, 2, 2, 3, 4, 5);
        expect(1, 6, 1, 2, 1, 3, 2, 3, 3, 4, 4, 5, 4, 6, 5, 6);
        expect(3, 5, 1, 2, 2, 5, 1, 3, 3, 5, 5, 1, 4, 3);
        expect(1, 4, 1, 2, 2, 3, 3, 4);
        expect(1, 3, 1, 2, 2, 2, 2, 3);

        Random r = new Random(45);
        for (int t = 0; t < 4000; t++) {
            int n = 2 + r.nextInt(6), m = 1 + r.nextInt(Math.min(n * (n - 1) / 2, 11));
            int[] ends = random(n, m, r);
            expect(smallestSplit(n, ends), n, ends);
        }
        for (int t = 0; t < 600; t++) {
            int n = 6 + r.nextInt(5), m = n + r.nextInt(n * (n - 1) / 2 - n + 1);
            int[] ends = random(n, m, r);
            int k = smallestSplit(n, ends);
            if (pushRelabel(n, ends) != k) throw new IllegalStateException("the two references differ");
            expect(k, n, ends);
        }
        // The largest inputs
        for (int n : new int[] {50, 150, 300, 500}) {
            int[] ends = random(n, 1000, r);
            expect(pushRelabel(n, ends), n, ends);
        }
        expect(2, 500, grid(20, 25));
        int[] fan = new int[2 * 997], line = new int[2 * 499], full = new int[45 * 44];
        for (int i = 0; i < 498; i++) {                     // 498 routes over one crossing each, and a direct street
            fan[4 * i] = 1;
            fan[4 * i + 1] = fan[4 * i + 2] = i + 2;
            fan[4 * i + 3] = 500;
        }
        fan[2 * 996] = 1;
        fan[2 * 996 + 1] = 500;
        expect(499, 500, fan);
        for (int i = 0; i < 499; i++) {
            line[2 * i] = i + 2;
            line[2 * i + 1] = i + 1;
        }
        expect(1, 500, line);
        int at = 0;
        for (int a = 1; a <= 45; a++) {
            for (int b = a + 1; b <= 45; b++) {
                full[at++] = a;
                full[at++] = b;
            }
        }
        expect(44, 45, full);
        System.out.println("PASS " + cases + " cases");
    }
}
