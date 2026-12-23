import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Distinct Routes II page (run by `npm run problems:verify`).
 * Any valid routes are accepted: each one is walked on the input, and the number of teleporters must be the smallest one.
 * For small inputs, that number comes from a table over all sets of teleporters. For larger ones, it comes from a second
 * min-cost flow in this file, which is itself checked against that table.
 * Slow rung: the search over all routes (a method "tryAll") gets only inputs with at most 15 teleporters.
 */
class Tests {
    static int cases = 0;
    static int limit = Integer.MAX_VALUE;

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

    /** Refuses input that the statement does not allow. ends = a1, b1, a2, b2, ... */
    static void valid(int n, int k, int[] ends) {
        if (n < 2 || n > 500) throw new IllegalStateException("bad n: " + n);
        if (k < 1 || k > n - 1) throw new IllegalStateException("bad k: " + k);
        if (ends.length % 2 != 0 || ends.length < 2 || ends.length > 2000) throw new IllegalStateException("bad m");
        Set<Integer> pairs = new HashSet<>();
        for (int i = 0; i < ends.length; i += 2) {
            int a = ends[i], b = ends[i + 1];
            if (a < 1 || a > n || b < 1 || b > n) throw new IllegalStateException("bad room");
            if (!pairs.add(a * 1000 + b)) throw new IllegalStateException("a teleporter appears twice");
        }
    }

    /** Tries every set of teleporters: k more must leave room 1 than arrive, k more arrive in n, all others balanced. */
    static int brute(int n, int k, int[] ends) {
        int m = ends.length / 2, best = -1;
        for (int set = 0; set < 1 << m; set++) {
            int size = Integer.bitCount(set);
            if (best != -1 && size >= best) continue;
            int[] extra = new int[n + 1];
            for (int t = 0; t < m; t++) {
                if ((set >> t & 1) == 0) continue;
                extra[ends[2 * t]]++;
                extra[ends[2 * t + 1]]--;
            }
            boolean ok = extra[1] == k && extra[n] == -k;
            for (int v = 2; v < n; v++) ok &= extra[v] == 0;
            if (ok) best = size;
        }
        return best;
    }

    /** A second solution with a matrix: step[a][b] = 1 if the teleporter is free, and back[a][b] if b -> a can be undone. */
    static int reference(int n, int k, int[] ends) {
        boolean[][] free = new boolean[n + 1][n + 1], back = new boolean[n + 1][n + 1];
        for (int i = 0; i < ends.length; i += 2) free[ends[i]][ends[i + 1]] = true;
        int total = 0;
        for (int day = 0; day < k; day++) {
            int[] dist = new int[n + 1], from = new int[n + 1];
            boolean[] waiting = new boolean[n + 1];
            Arrays.fill(dist, 1_000_000);
            dist[1] = 0;
            ArrayDeque<Integer> queue = new ArrayDeque<>();
            queue.add(1);
            while (!queue.isEmpty()) {
                int a = queue.poll();
                waiting[a] = false;
                for (int b = 1; b <= n; b++) {
                    int d = back[a][b] ? dist[a] - 1 : free[a][b] ? dist[a] + 1 : 1_000_000;
                    if (d >= dist[b]) continue;
                    dist[b] = d;
                    from[b] = a;
                    if (!waiting[b]) queue.add(b);
                    waiting[b] = true;
                }
            }
            if (dist[n] == 1_000_000) return -1;
            total += dist[n];
            for (int b = n; b != 1; b = from[b]) {
                int a = from[b];
                if (back[a][b]) {
                    back[a][b] = false;
                    free[b][a] = true;
                } else {
                    free[a][b] = false;
                    back[b][a] = true;
                }
            }
        }
        return total;
    }

    /** What is wrong with the output, or null. */
    static String wrong(int best, int n, int k, int[] ends, String output) {
        String[] words = output.trim().split("\\s+");
        int[] t = new int[words.length];
        for (int i = 0; i < t.length; i++) t[i] = Integer.parseInt(words[i]);
        if (t[0] != best) return "the first number is " + t[0] + " instead of " + best;
        if (best == -1) return t.length == 1 ? null : "output after -1";
        Set<Integer> free = new HashSet<>();
        for (int i = 0; i < ends.length; i += 2) free.add(ends[i] * 1000 + ends[i + 1]);
        int at = 1, coins = 0;
        for (int day = 1; day <= k; day++) {
            if (at >= t.length || t[at] < 2 || at + t[at] >= t.length) return "route " + day + " is not complete";
            int first = at + 1, last = at + t[at];
            if (t[first] != 1 || t[last] != n) return "route " + day + " does not lead from 1 to n";
            for (int i = first; i < last; i++) {
                if (!free.remove(t[i] * 1000 + t[i + 1])) return "no unused teleporter from " + t[i] + " to " + t[i + 1];
                coins++;
            }
            at = last + 1;
        }
        if (at != t.length) return "output after the last route";
        return coins == best ? null : "the routes cost " + coins;
    }

    static void expect(int best, int n, int k, int... ends) throws Exception {
        valid(n, k, ends);
        int m = ends.length / 2;
        if (m <= 11 && brute(n, k, ends) != best) throw new IllegalStateException("bad expected value");
        if (m > limit) return;
        StringBuilder text = new StringBuilder().append(n).append(' ').append(m).append(' ').append(k).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String got = run(text.toString()), problem = wrong(best, n, k, ends, got);
        if (problem != null) {
            String shown = m <= 30 ? Arrays.toString(ends) + " " + got : "m = " + m;
            throw new AssertionError("n = " + n + ", k = " + k + ", " + shown + ": " + problem);
        }
        cases++;
    }

    static void refuse(int best, int n, int k, int... ends) throws Exception {
        try {
            expect(best, n, k, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + k + " " + Arrays.toString(ends));
    }

    static void reject(String output) {
        int[] ends = {1, 2, 2, 3, 3, 9, 1, 4, 4, 3, 2, 5, 5, 9, 1, 6, 6, 7, 7, 8, 8, 9};
        if (wrong(6, 9, 2, ends, output) == null) throw new AssertionError("a wrong output was accepted: " + output);
    }

    static int[] random(int n, int m, Random r) {
        int[] ends = new int[2 * m];
        Set<Integer> pairs = new HashSet<>();
        for (int i = 0; i < m; ) {
            int a = 1 + r.nextInt(n), b = 1 + r.nextInt(n);
            if (!pairs.add(a * 1000 + b)) continue;
            ends[2 * i] = a;
            ends[2 * i + 1] = b;
            i++;
        }
        return ends;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("tryAll")) limit = 15;
        refuse(-1, 1, 1, 1, 1);
        refuse(0, 3, 0, 1, 3);
        refuse(-1, 2, 2, 1, 2);                             // k must be at most n - 1
        refuse(-1, 3, 1);
        refuse(1, 2, 1, 1, 3);
        refuse(2, 3, 2, 1, 3, 1, 3);
        refuse(2, 2, 1, 1, 2);                              // wrong expected value
        reject("7 4 1 2 5 9 4 1 4 3 9");
        reject("6 4 1 2 3 9 6 1 4 3 2 5 9");
        reject("6 4 1 2 5 9 4 1 2 5 9");
        reject("6 4 1 2 5 9");
        reject("6 5 1 6 7 8 9 4 1 2 3 9");
        reject("-1");

        // Examples, dry runs, edge cases
        expect(6, 8, 2, 1, 2, 1, 3, 2, 5, 2, 4, 3, 5, 3, 6, 4, 8, 5, 8, 6, 7, 7, 8);
        int[] ends = {1, 2, 2, 3, 3, 9, 1, 4, 4, 3, 2, 5, 5, 9, 1, 6, 6, 7, 7, 8, 8, 9};
        expect(3, 9, 1, ends);
        expect(6, 9, 2, ends);
        expect(10, 9, 3, ends);
        expect(-1, 9, 4, ends);
        expect(3, 3, 2, 1, 2, 2, 3, 1, 3);
        expect(1, 2, 1, 1, 2);
        expect(-1, 3, 1, 1, 2, 3, 2);
        expect(2, 3, 1, 1, 2, 2, 1, 2, 3, 3, 1);
        expect(4, 4, 2, 1, 2, 2, 3, 3, 2, 3, 4, 1, 4);
        expect(1, 2, 1, 1, 1, 1, 2);
        // The smallest official CSES test stored with this site
        expect(8, 13, 2, OFFICIAL);

        Random r = new Random(46);
        for (int t = 0; t < 3000; t++) {
            int n = 3 + r.nextInt(4), k = 1 + r.nextInt(Math.min(3, n - 1));
            int[] random = random(n, 2 + r.nextInt(8), r);
            int best = brute(n, k, random);
            if (best != reference(n, k, random)) throw new IllegalStateException("the two references differ");
            expect(best, n, k, random);
        }
        for (int t = 0; t < 200; t++) {
            int n = 8 + r.nextInt(20), k = 1 + r.nextInt(7);
            int[] random = random(n, n + r.nextInt(n * n / 2 - n), r);
            expect(reference(n, k, random), n, k, random);
        }
        // The largest inputs
        for (int n : new int[] {40, 100, 250, 500}) {
            int[] random = random(n, 1000, r);
            int k = 0;
            while (k < n - 1 && reference(n, k + 1, random) != -1) k++;
            if (k > 0) expect(reference(n, k, random), n, k, random);
            if (k < n - 1) expect(-1, n, k + 1, random);
        }
        int[] fan = new int[2 * 997];                       // 498 routes over one room each, and a direct one
        for (int v = 2; v < 500; v++) System.arraycopy(new int[] {1, v, v, 500}, 0, fan, 4 * (v - 2), 4);
        fan[2 * 996] = 1;
        fan[2 * 996 + 1] = 500;
        expect(997, 500, 499, fan);
        int[] line = new int[2 * 499];                      // one route through all rooms, listed from its end
        for (int i = 0; i < 499; i++) {
            line[2 * i] = 499 - i;
            line[2 * i + 1] = 500 - i;
        }
        expect(499, 500, 1, line);
        expect(-1, 500, 2, line);
        int[] slow = Arrays.copyOf(fan, 2 * 997);           // a dead end of 209 teleporters, and 290 short routes
        for (int i = 0; i < 209; i++) {
            slow[2 * i] = 209 - i;
            slow[2 * i + 1] = 210 - i;
        }
        System.arraycopy(fan, 4 * 209, slow, 2 * 209, 4 * 289 + 2);
        expect(579, 500, 290, Arrays.copyOf(slow, 2 * (209 + 579)));
        System.out.println("PASS " + cases + " cases");
    }

    static final int[] OFFICIAL = {1, 12, 1, 2, 12, 3, 2, 4, 2, 5, 4, 11, 5, 13, 3, 6, 3, 5, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 13};
}
