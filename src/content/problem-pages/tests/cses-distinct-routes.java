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
 * Tests for every "public class Main" on the Distinct Routes page (run by `npm run problems:verify`).
 * Any valid set of routes is accepted: each route is walked from room 1 to room n, and no teleporter may be used
 * twice. The largest number of days comes from all splits of the rooms into two sides (at most 10 rooms) or from a
 * push-relabel program, a method that the page does not use.
 * Slow rung: the program that tries all sets of routes (a method "choose") gets at most 10 teleporters.
 * Wrong rung: the program that never takes a step back (a method "takeShortest") may find too few days, but its
 * routes must be valid, and it must find at least one if there is one.
 */
class Tests {
    static int cases = 0;
    static boolean tiny = false, mayBeTooFew = false;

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

    /** Refuses input that the statement does not allow. */
    static void valid(int n, int[] ends) {
        if (n < 2 || n > 500) throw new IllegalStateException("bad n: " + n);
        if (ends.length % 2 != 0 || ends.length < 2 || ends.length > 2_000) throw new IllegalStateException("bad m");
        Set<Integer> known = new HashSet<>();
        for (int v : ends) if (v < 1 || v > n) throw new IllegalStateException("bad room: " + v);
        for (int i = 0; i < ends.length; i += 2) {
            if (!known.add(ends[i] * 1_000 + ends[i + 1])) throw new IllegalStateException("a teleporter appears twice");
        }
    }

    static int smallestSplit(int n, int[] ends) {
        int best = Integer.MAX_VALUE;
        for (int side = 1; side < 1 << (n - 1); side += 2) {
            int leave = 0;
            for (int i = 0; i < ends.length; i += 2) {
                if ((side >> (ends[i] - 1) & 1) == 1 && (side >> (ends[i + 1] - 1) & 1) == 0) leave++;
            }
            best = Math.min(best, leave);
        }
        return best;
    }

    static int pushRelabel(int n, int[] ends) {
        int[][] room = new int[n + 1][n + 1];
        for (int i = 0; i < ends.length; i += 2) if (ends[i] != ends[i + 1]) room[ends[i]][ends[i + 1]]++;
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

    /** What is wrong with an output that should show `days` routes, or null. */
    static String wrong(int days, int n, int[] ends, String[] got) {
        if (!got[0].equals(Integer.toString(days))) return "first line " + got[0] + ", not " + days;
        Set<Integer> unused = new HashSet<>();
        for (int i = 0; i < ends.length; i += 2) unused.add(ends[i] * 1_000 + ends[i + 1]);
        int at = 1;
        for (int day = 1; day <= days; day++) {
            if (at >= got.length) return "route " + day + " is missing";
            int size = Integer.parseInt(got[at++]);
            if (size < 2 || at + size > got.length) return "bad length of route " + day;
            if (!got[at].equals("1") || !got[at + size - 1].equals(Integer.toString(n))) return "route " + day + " has wrong ends";
            for (int i = at + 1; i < at + size; i++) {
                if (!unused.remove(Integer.parseInt(got[i - 1]) * 1_000 + Integer.parseInt(got[i]))) {
                    return "no unused teleporter from " + got[i - 1] + " to " + got[i];
                }
            }
            at += size;
        }
        return at == got.length ? null : "too much output";
    }

    static void expect(int days, int n, int... ends) throws Exception {
        valid(n, ends);
        int truth = n <= 10 ? smallestSplit(n, ends) : pushRelabel(n, ends);
        if (truth != days) throw new IllegalStateException("bad expected value " + days + ", not " + truth);
        int m = ends.length / 2;
        if (tiny && m > 10) return;
        StringBuilder text = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String[] got = run(text.toString()).trim().split("\\s+");
        int wanted = days;
        if (mayBeTooFew) {
            int found = Integer.parseInt(got[0]);
            if (found < days && found > 0) wanted = found;
        }
        String problem = wrong(wanted, n, ends, got);
        if (problem != null) {
            String shown = m <= 30 ? Arrays.toString(ends) + " -> " + String.join(" ", got) : "m = " + m;
            throw new AssertionError("n = " + n + ", " + shown + ": " + problem);
        }
        cases++;
    }

    static void refuse(int days, int n, int... ends) throws Exception {
        try {
            expect(days, n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    static int[] random(int n, int m, Random r) {
        int[] ends = new int[2 * m];
        Set<Integer> known = new HashSet<>();
        for (int i = 0; i < m; ) {
            int a = 1 + r.nextInt(n), b = 1 + r.nextInt(n);
            if (!known.add(a * 1_000 + b)) continue;
            ends[2 * i] = a;
            ends[2 * i + 1] = b;
            i++;
        }
        return ends;
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("choose")) tiny = true;
            if (method.getName().equals("takeShortest")) mayBeTooFew = true;
        }
        refuse(0, 1, 1, 1);
        refuse(0, 2);
        refuse(1, 3, 1, 4);
        refuse(2, 2, 1, 2, 1, 2);
        refuse(2, 2, 1, 2);                                 // wrong expected value
        int[] two = {1, 2, 2, 3, 1, 3};
        if (wrong(2, 3, two, "2 3 1 2 3 3 1 2 3".split(" ")) == null) throw new AssertionError("a teleporter used twice");
        if (wrong(1, 3, two, "1 2 1 2".split(" ")) == null) throw new AssertionError("a route that ends too early");
        if (wrong(2, 3, two, "2 3 1 2 3 2 1 3".split(" ")) != null) throw new AssertionError("right routes refused");

        // Examples, dry runs, edge cases
        expect(2, 6, 1, 2, 1, 3, 2, 6, 3, 4, 3, 5, 4, 6, 5, 6);
        expect(2, 8, 1, 2, 2, 3, 3, 4, 4, 8, 1, 5, 5, 6, 6, 7, 7, 8, 2, 7);
        if (mayBeTooFew && !run("8 9\n1 2\n2 3\n3 4\n4 8\n1 5\n5 6\n6 7\n7 8\n2 7\n").startsWith("1\n")) throw new AssertionError("the page says 1 day");
        expect(2, 6, 5, 6, 2, 5, 3, 6, 1, 4, 2, 3, 4, 3, 3, 2, 1, 2);
        expect(1, 2, 1, 2);
        expect(0, 2, 2, 1);
        expect(0, 4, 1, 2, 3, 4);
        expect(1, 3, 3, 1, 2, 1, 1, 2, 2, 3, 3, 2);
        expect(1, 3, 2, 2, 1, 2, 2, 3);
        expect(2, 5, 1, 2, 1, 3, 2, 4, 3, 4, 4, 5, 1, 5);
        // The flow keeps a circle that is on no route: 31 -> 39 -> 31, renumbered
        expect(2, 7, 2, 3, 4, 5, 1, 6, 5, 7, 3, 2, 6, 3, 3, 7, 2, 4, 1, 2);

        Random r = new Random(45);
        for (int t = 0; t < 4000; t++) {
            int n = 2 + r.nextInt(6), m = 1 + r.nextInt(Math.min(n * n, 10));
            int[] ends = random(n, m, r);
            expect(smallestSplit(n, ends), n, ends);
        }
        for (int t = 0; t < 1500; t++) {
            int n = 6 + r.nextInt(5), m = n + r.nextInt(2 * n);
            int[] ends = random(n, m, r);
            int days = smallestSplit(n, ends);
            if (pushRelabel(n, ends) != days) throw new IllegalStateException("the two references differ");
            expect(days, n, ends);
        }
        for (int t = 0; t < 1500; t++) {                    // here some flows contain circles
            int n = 15 + r.nextInt(40);
            int[] ends = random(n, 2 * n, r);
            expect(pushRelabel(n, ends), n, ends);
        }
        // The largest inputs
        for (int n : new int[] {60, 250, 400}) {
            int[] ends = random(n, 1000, r);
            expect(pushRelabel(n, ends), n, ends);
        }
        int[] fan = new int[2 * 997], line = new int[2 * 499], grid = new int[2 * 955];
        for (int i = 0; i < 498; i++) {                     // 498 routes over one room each, and a direct teleporter
            fan[4 * i] = 1;
            fan[4 * i + 1] = fan[4 * i + 2] = i + 2;
            fan[4 * i + 3] = 500;
        }
        fan[2 * 996] = 1;
        fan[2 * 996 + 1] = 500;
        expect(499, 500, fan);
        for (int i = 0; i < 499; i++) {
            line[2 * i] = i + 1;
            line[2 * i + 1] = i + 2;
        }
        expect(1, 500, line);
        int at = 0;
        for (int v = 1; v <= 500; v++) {                    // 20 rows with 25 rooms
            for (int w : new int[] {v % 25 == 0 ? 501 : v + 1, v + 25}) {
                if (w > 500) continue;
                grid[at++] = v;
                grid[at++] = w;
            }
        }
        expect(2, 500, grid);
        System.out.println("PASS " + cases + " cases");
    }
}
