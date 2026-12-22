import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;
import java.util.TreeSet;

/**
 * Tests for every "class Solution" on the Single Threaded CPU page (run by `npm run problems:verify`).
 * Small inputs are compared with a clock that moves one time unit at a time, large ones with
 * two sorted sets. The two quadratic rungs (methods "shortestAvailable" and "removeBest") get at most
 * 2000 tasks; the others get the full 100,000.
 */
class Tests {
    static final int G = 1_000_000_000;
    static int cases = 0;
    static boolean slow = false;

    static void requireValid(int[][] tasks) {
        boolean ok = tasks.length >= 1 && tasks.length <= 100_000;
        for (int[] t : tasks) ok &= t.length == 2 && t[0] >= 1 && t[0] <= G && t[1] >= 1 && t[1] <= G;
        if (!ok) throw new IllegalStateException("bad test case: " + tasks.length + " tasks");
    }

    /** One time unit per step. */
    static int[] byClock(int[][] tasks) {
        int n = tasks.length, done = 0, running = -1;
        int[] left = new int[n], order = new int[n];
        for (int i = 0; i < n; i++) left[i] = tasks[i][1];
        for (int time = 1; done < n || running != -1; time++) {
            if (running == -1) {
                for (int i = n - 1; i >= 0; i--) {
                    if (left[i] > 0 && tasks[i][0] <= time && (running == -1 || tasks[i][1] <= tasks[running][1])) running = i;
                }
                if (running != -1) order[done++] = running;
            }
            if (running != -1 && --left[running] == 0) running = -1;
        }
        return order;
    }

    /** Sets of long[] {arrival, index} and {processing time, index}. */
    static int[] bySets(int[][] tasks) {
        TreeSet<long[]> later = new TreeSet<>(Arrays::compare), here = new TreeSet<>(Arrays::compare);
        for (int i = 0; i < tasks.length; i++) later.add(new long[] {tasks[i][0], i});
        int[] order = new int[tasks.length];
        long time = 1;
        for (int k = 0; k < order.length; ) {
            while (!later.isEmpty() && later.first()[0] <= time) {
                int i = (int) later.pollFirst()[1];
                here.add(new long[] {tasks[i][1], i});
            }
            if (here.isEmpty()) {
                time = later.first()[0];
                continue;
            }
            long[] best = here.pollFirst();
            order[k++] = (int) best[1];
            time += best[0];
        }
        return order;
    }

    static void check(int[][] tasks, int[] want) {
        requireValid(tasks);
        if (slow && tasks.length > 2000) return;
        String name = tasks.length > 12 ? tasks.length + " tasks" : Arrays.deepToString(tasks);
        int[][] given = new int[tasks.length][];
        for (int i = 0; i < given.length; i++) given[i] = tasks[i].clone();
        int[] got = new Solution().getOrder(given);
        if (!Arrays.equals(got, want)) {
            throw new AssertionError(name + (tasks.length > 12 ? ": wrong order" : ": expected " + Arrays.toString(want) + " but got " + Arrays.toString(got)));
        }
        if (!Arrays.deepEquals(given, tasks)) throw new AssertionError(name + ": the input was changed");
        cases++;
    }

    static void refuse(int[][] tasks) {
        try {
            requireValid(tasks);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(tasks));
    }

    static int[] list(int... values) {
        return values;
    }

    static int[][] random(Random random, int n, int arrival, int length) {
        int[][] tasks = new int[n][];
        for (int i = 0; i < n; i++) tasks[i] = new int[] {1 + random.nextInt(arrival), 1 + random.nextInt(length)};
        return tasks;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("shortestAvailable") || m.getName().equals("removeBest")) slow = true;
        }
        refuse(new int[][] {});
        refuse(new int[][] {{0, 1}});
        refuse(new int[][] {{1, 0}});
        refuse(new int[][] {{1, G + 1}});

        // Examples, dry run, edge cases and traces on the page
        check(new int[][] {{1, 2}, {2, 4}, {3, 2}, {4, 1}}, list(0, 2, 3, 1));
        check(new int[][] {{7, 10}, {7, 12}, {7, 5}, {7, 4}, {7, 2}}, list(4, 3, 2, 0, 1));
        check(new int[][] {{5, 3}, {1, 4}, {6, 2}, {20, 1}, {2, 2}, {7, 2}}, list(1, 4, 2, 5, 0, 3));
        check(new int[][] {{3, 9}}, list(0));
        check(new int[][] {{100, 1}, {1, 1}, {50, 1}}, list(1, 2, 0));
        check(new int[][] {{4, 2}, {4, 2}, {4, 2}}, list(0, 1, 2));
        check(new int[][] {{4, 2}, {4, 2}, {4, 2}, {4, 2}}, list(0, 1, 2, 3));
        check(new int[][] {{1, 10}, {5, 3}, {6, 1}}, list(0, 2, 1));
        check(new int[][] {{1, 3}, {4, 1}, {4, 2}}, list(0, 1, 2));
        check(new int[][] {{1, G}, {1, G}, {1, G}, {5, G}, {4, G}}, list(0, 1, 2, 3, 4));
        check(new int[][] {{G, G}, {G, 1}, {1, 1}}, list(2, 1, 0));

        Random random = new Random(213);
        for (int t = 0; t < 4000; t++) {
            int[][] tasks = random(random, 1 + random.nextInt(9), 1 + random.nextInt(30), 1 + random.nextInt(8));
            int[] want = byClock(tasks);
            if (!Arrays.equals(want, bySets(tasks))) throw new IllegalStateException("the two references differ");
            check(tasks, want);
        }
        for (int t = 0; t < 300; t++) {              // long tasks: the clock passes the int range
            int[][] tasks = random(random, 1 + random.nextInt(12), t % 2 == 0 ? 10 : G, G);
            check(tasks, bySets(tasks));
        }
        for (int n : new int[] {2000, 100_000}) {
            int[][] together = new int[n][], growing = new int[n][];
            for (int i = 0; i < n; i++) {
                together[i] = new int[] {1, G - i};
                growing[i] = new int[] {n - i, G};
            }
            check(together, bySets(together));
            check(growing, bySets(growing));
            check(random(random, n, G, G), n);
            check(random(random, n, G, 10_000), n);
            check(random(random, n, 5, 3), n);
        }
        System.out.println("PASS " + cases + " cases");
    }

    static void check(int[][] tasks, int size) {
        if (tasks.length != size) throw new IllegalStateException("wrong size");
        check(tasks, bySets(tasks));
    }
}
