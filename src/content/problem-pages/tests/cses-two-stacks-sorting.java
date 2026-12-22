import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Two Stacks Sorting page (run by
 * `npm run problems:verify`). Any valid assignment is accepted: it is checked by playing the moves.
 * IMPOSSIBLE is checked against all assignments for small n, and against an all-pairs conflict
 * colouring for n up to 200. The exponential program (method "works" without "waitUntil") only
 * gets small inputs; the O(n^2) one (method "conflict") at most n = 5,000.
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
        return buf.toString("US-ASCII").trim();
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    /** Plays the moves; every number leaves as soon as it can. */
    static boolean valid(int[] p, int[] stackOf) {
        ArrayDeque<Integer> one = new ArrayDeque<>();
        ArrayDeque<Integer> two = new ArrayDeque<>();
        int next = 1;
        for (int i = 0; i < p.length; i++) {
            if (stackOf[i] == 1) one.push(p[i]);
            else if (stackOf[i] == 2) two.push(p[i]);
            else return false;
            while (true) {
                if (!one.isEmpty() && one.peek() == next) one.pop();
                else if (!two.isEmpty() && two.peek() == next) two.pop();
                else break;
                next++;
            }
        }
        return next == p.length + 1;
    }

    static boolean possibleByTrying(int[] p) {
        int[] s = new int[p.length];
        for (int mask = 0; mask < 1 << p.length; mask++) {
            for (int i = 0; i < p.length; i++) s[i] = 1 + (mask >> i & 1);
            if (valid(p, s)) return true;
        }
        return false;
    }

    /** Colours the pairs "i before j, p[i] < p[j], and some later number is below p[i]". */
    static boolean possibleByColouring(int[] p) {
        int n = p.length;
        int[] laterMin = new int[n + 1];
        laterMin[n] = n + 1;
        for (int i = n - 1; i >= 0; i--) laterMin[i] = Math.min(p[i], laterMin[i + 1]);
        int[] colour = new int[n];
        for (int s = 0; s < n; s++) {
            if (colour[s] != 0) continue;
            colour[s] = 1;
            ArrayDeque<Integer> todo = new ArrayDeque<>();
            todo.push(s);
            while (!todo.isEmpty()) {
                int a = todo.pop();
                for (int b = 0; b < n; b++) {
                    int i = Math.min(a, b);
                    int j = Math.max(a, b);
                    if (i == j || p[i] > p[j] || laterMin[j + 1] > p[i]) continue;
                    if (colour[b] == colour[a]) return false;
                    if (colour[b] == 0) {
                        colour[b] = 3 - colour[a];
                        todo.push(b);
                    }
                }
            }
        }
        return true;
    }

    static void check(int[] p, boolean possible) throws Exception {
        boolean[] seen = new boolean[p.length + 1];
        for (int v : p) {
            if (v < 1 || v > p.length || seen[v]) throw new IllegalArgumentException("not a permutation");
            seen[v] = true;
        }
        StringBuilder sb = new StringBuilder(p.length + "\n");
        for (int v : p) sb.append(v).append(' ');
        String got = run(sb.append('\n').toString());
        String name = p.length <= 20 ? Arrays.toString(p) : "n = " + p.length;
        if (got.equals("IMPOSSIBLE")) {
            if (possible) throw new AssertionError(name + ": a solution exists");
        } else {
            String[] parts = got.split(" ");
            if (parts.length != p.length) throw new AssertionError(name + ": " + parts.length + " numbers printed");
            int[] s = new int[p.length];
            for (int i = 0; i < s.length; i++) s[i] = Integer.parseInt(parts[i]);
            if (!possible) throw new AssertionError(name + ": should be IMPOSSIBLE, got " + (p.length <= 20 ? got : "an assignment"));
            if (!valid(p, s)) throw new AssertionError(name + ": invalid assignment");
        }
        cases++;
    }

    static boolean nextPermutation(int[] p) {
        int i = p.length - 2;
        while (i >= 0 && p[i] > p[i + 1]) i--;
        if (i < 0) return false;
        int j = p.length - 1;
        while (p[j] < p[i]) j--;
        int t = p[i];
        p[i] = p[j];
        p[j] = t;
        for (int l = i + 1, r = p.length - 1; l < r; l++, r--) {
            t = p[l];
            p[l] = p[r];
            p[r] = t;
        }
        return true;
    }

    /** A solvable input: plays random moves and numbers the elements in the order they leave. */
    static int[] solvable(int n, Random random, double leave) {
        int[] p = new int[n];
        ArrayDeque<Integer> one = new ArrayDeque<>();
        ArrayDeque<Integer> two = new ArrayDeque<>();
        int next = 1;
        for (int i = 0; i < n; i++) {
            (random.nextBoolean() ? one : two).push(i);
            while (random.nextDouble() < leave && !(one.isEmpty() && two.isEmpty())) {
                p[(two.isEmpty() || !one.isEmpty() && random.nextBoolean() ? one : two).pop()] = next++;
            }
        }
        while (!one.isEmpty() || !two.isEmpty()) {
            p[(two.isEmpty() || !one.isEmpty() && random.nextBoolean() ? one : two).pop()] = next++;
        }
        return p;
    }

    public static void main(String[] args) throws Exception {
        boolean rejected = false;
        try {
            check(new int[] {1, 1}, true);
        } catch (IllegalArgumentException e) {
            rejected = true;
        }
        if (!rejected) throw new AssertionError("a repeated number was accepted");

        // Page examples and the official CSES tests stored on the site
        check(new int[] {2, 3, 1, 5, 4}, true);
        check(new int[] {2, 3, 4, 1}, false);
        check(new int[] {5, 2, 4, 1, 6, 3}, true);
        check(new int[] {2, 5, 1, 4, 6, 3}, true);
        check(new int[] {1, 2, 3, 4, 5}, true);
        check(new int[] {2, 3, 4, 5, 1}, false);
        check(new int[] {5, 2, 8, 6, 3, 1, 7, 4}, false);
        check(new int[] {5, 2, 7, 4, 1, 6, 3}, false);
        check(new int[] {4, 3, 2, 1}, true);

        // Every permutation up to n = 7
        for (int n = 1; n <= 7; n++) {
            int[] p = new int[n];
            for (int i = 0; i < n; i++) p[i] = i + 1;
            do {
                boolean possible = possibleByTrying(p);
                if (possible != possibleByColouring(p)) throw new IllegalStateException("the two references disagree");
                check(p, possible);
            } while (nextPermutation(p));
        }

        Random random = new Random(2402);
        boolean exponential = has("works") && !has("waitUntil");
        for (int round = 0; round < 1500; round++) {
            int n = exponential ? 8 + random.nextInt(5) : 8 + random.nextInt(round % 5 == 0 ? 193 : 20);
            int[] p = solvable(n, random, 0.2 + 0.1 * (round % 6));
            check(p, true);
            // Exchange two positions near each other: often impossible, sometimes not.
            int i = random.nextInt(n - 1);
            int j = Math.min(n - 1, i + 1 + random.nextInt(3));
            int t = p[i];
            p[i] = p[j];
            p[j] = t;
            check(p, possibleByColouring(p));
        }
        if (!exponential) {
            int n = has("conflict") ? 5_000 : 200_000;
            check(solvable(n, random, 0.5), true);
            check(solvable(n, random, 0.1), true);
            int[] sorted = new int[n];
            int[] reverse = new int[n];
            int[] shifted = new int[n];          // 2 3 4 ... n 1
            for (int i = 0; i < n; i++) {
                sorted[i] = i + 1;
                reverse[i] = n - i;
                shifted[i] = i + 1 < n ? i + 2 : 1;
            }
            check(sorted, true);
            check(reverse, true);
            check(shifted, false);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
