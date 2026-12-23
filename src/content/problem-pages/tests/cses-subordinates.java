import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Subordinates page (run by `npm run problems:verify`).
 * A case is the list of bosses of the employees 2 to n. Small cases are compared with a table "who is
 * above whom" that is closed step by step, all cases with entry and exit numbers of a walk with its own stack.
 * Slow rungs: the walk upwards (method "walkUp") skips cases with more than 30 million steps. The
 * recursion (method "team") skips companies with more than 3,000 levels, because of the call stack.
 */
class Tests {
    static int cases = 0;
    static long stepLimit = Long.MAX_VALUE;
    static int levelLimit = Integer.MAX_VALUE;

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

    /** The levels above each employee. Rejects a list of bosses that is not a company with director 1. */
    static int[] levels(int[] bosses) {
        int n = bosses.length + 1;
        if (n > 200_000) throw new IllegalStateException("too many employees: " + n);
        for (int b : bosses) if (b < 1 || b > n) throw new IllegalStateException("bad boss: " + b);
        int[] level = new int[n + 1], path = new int[n];
        Arrays.fill(level, -1);
        level[1] = 0;
        for (int v = 2; v <= n; v++) {
            int length = 0, at = v;
            while (level[at] == -1) {
                level[at] = -2;
                path[length++] = at;
                at = bosses[at - 2];
            }
            if (level[at] == -2) throw new IllegalStateException("the bosses form a circle at " + at);
            while (length > 0) {
                int next = path[--length];
                level[next] = level[at] + 1;
                at = next;
            }
        }
        return level;
    }

    /** Entry and exit numbers: everybody who was entered between them is a subordinate. */
    static int[] byWalk(int[] bosses) {
        int n = bosses.length + 1;
        int[] start = new int[n + 2], member = new int[n], position = new int[n + 1];
        for (int b : bosses) start[b + 1]++;
        for (int v = 1; v <= n + 1; v++) start[v] += start[v - 1];
        for (int v = 1; v <= n; v++) position[v] = start[v];
        for (int v = 2; v <= n; v++) member[position[bosses[v - 2]]++] = v;
        int[] entered = new int[n + 1], answer = new int[n + 1], stack = new int[n];
        for (int v = 1; v <= n; v++) position[v] = start[v];
        int clock = 1, size = 1;
        stack[0] = 1;
        entered[1] = 1;
        while (size > 0) {
            int v = stack[size - 1];
            if (position[v] < start[v + 1]) {
                int c = member[position[v]++];
                entered[c] = ++clock;
                stack[size++] = c;
            } else {
                answer[v] = clock - entered[v];
                size--;
            }
        }
        return answer;
    }

    /** above[a][b] = a is a direct or indirect boss of b, closed over all middle persons. */
    static int[] byClosure(int[] bosses) {
        int n = bosses.length + 1;
        boolean[][] above = new boolean[n + 1][n + 1];
        for (int v = 2; v <= n; v++) above[bosses[v - 2]][v] = true;
        for (int k = 1; k <= n; k++) {
            for (int a = 1; a <= n; a++) {
                for (int b = 1; b <= n; b++) above[a][b] |= above[a][k] && above[k][b];
            }
        }
        int[] answer = new int[n + 1];
        for (int a = 1; a <= n; a++) for (int b = 1; b <= n; b++) if (above[a][b]) answer[a]++;
        return answer;
    }

    static String words(int[] answer) {
        StringBuilder text = new StringBuilder();
        for (int v = 1; v < answer.length; v++) text.append(v > 1 ? " " : "").append(answer[v]);
        return text.toString();
    }

    static void check(int[] bosses) throws Exception {
        int[] level = levels(bosses);
        int n = bosses.length + 1, deepest = 0;
        long steps = 0;
        for (int v = 1; v <= n; v++) {
            steps += level[v];
            deepest = Math.max(deepest, level[v]);
        }
        if (steps > stepLimit || deepest > levelLimit) return;
        String want = words(byWalk(bosses));
        if (n <= 30 && !want.equals(words(byClosure(bosses)))) throw new IllegalStateException("references differ");
        StringBuilder input = new StringBuilder().append(n).append('\n');
        for (int b : bosses) input.append(b).append(' ');
        String got = run(input.append('\n').toString()).trim().replaceAll("\\s+", " ");
        if (!got.equals(want)) {
            throw new AssertionError("n = " + n + (n <= 30 ? " " + Arrays.toString(bosses) + ": expected " + want + " but got " + got : ""));
        }
        cases++;
    }

    static void check(int[] bosses, String expected) throws Exception {
        if (!words(byWalk(bosses)).equals(expected)) throw new IllegalStateException("bad expected value " + expected);
        check(bosses);
    }

    static void refuse(int... bosses) throws Exception {
        try {
            check(bosses);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(bosses));
    }

    /** A random company: each new person gets a boss among the last `reach` ones. Then new numbers. */
    static int[] random(int n, int reach, boolean shuffle, Random r) {
        int[] name = new int[n];
        for (int i = 0; i < n; i++) name[i] = i + 1;
        for (int i = n - 1; shuffle && i > 1; i--) {        // the director keeps number 1
            int j = 1 + r.nextInt(i), t = name[i];
            name[i] = name[j];
            name[j] = t;
        }
        int[] bosses = new int[n - 1];
        for (int i = 1; i < n; i++) bosses[name[i] - 2] = name[i - 1 - r.nextInt(Math.min(i, reach))];
        return bosses;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("walkUp")) stepLimit = 30_000_000;
            if (m.getName().equals("team")) levelLimit = 3_000;
        }
        refuse(2);
        refuse(3, 2);
        refuse(4);
        refuse(0);
        refuse(1, 4, 3);
        refuse(new int[200_000]);

        // Examples, dry run, edge cases
        check(new int[] {1, 1, 2, 3}, "4 1 1 0 0");
        check(new int[] {1, 5, 2, 1, 5, 3}, "6 1 1 0 3 0 0");
        check(new int[] {}, "0");
        check(new int[] {1}, "1 0");
        check(new int[] {3, 1}, "2 0 1");
        check(new int[] {1, 2, 3, 4}, "4 3 2 1 0");
        check(new int[] {1, 1, 1, 1}, "4 0 0 0 0");
        // The official CSES tests stored with this site
        check(new int[] {1, 1, 1, 1, 1, 1, 1, 1, 1}, "9 0 0 0 0 0 0 0 0 0");
        check(new int[] {1, 2, 3, 4, 5, 6, 7, 8, 9}, "9 8 7 6 5 4 3 2 1 0");
        check(new int[] {1, 2, 2, 3, 1, 5, 3, 7, 9}, "9 7 5 0 3 0 2 0 1 0");
        check(new int[] {1}, "1 0");
        check(new int[] {3, 1}, "2 0 1");
        check(new int[] {3, 4, 5, 1}, "4 0 1 2 3");
        check(new int[] {4, 5, 3, 1}, "4 0 2 1 3");
        Random r = new Random(40);
        for (int t = 0; t < 400; t++) check(random(1 + r.nextInt(12), 1 + r.nextInt(12), true, r));
        for (int t = 0; t < 40; t++) check(random(1 + r.nextInt(2_000), 1 + r.nextInt(50), t % 2 == 0, r));
        check(random(3_000, 1, true, r));                   // 2,999 levels
        // The largest inputs: flat random, one direct chain, a shuffled chain, a star, narrow and deep
        int n = 200_000;
        check(random(n, n, true, r));
        check(random(n, n, false, r));
        check(random(n, 1, false, r));
        check(random(n, 1, true, r));
        check(random(n, 3, true, r));
        int[] star = new int[n - 1];
        Arrays.fill(star, 1);
        check(star);
        System.out.println("PASS " + cases + " cases");
    }
}
