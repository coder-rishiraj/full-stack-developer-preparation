import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tests for every "class Solution" on the Meeting Rooms III page (run by `npm run problems:verify`).
 * Small inputs are compared with a simulation that moves one time unit per step, large ones with one that
 * keeps the rooms in two sorted sets. The rung with a clock that ticks (method "giveRooms") would need up to
 * 4.5 * 10^10 ticks, so it only gets inputs whose durations add up to at most 3,000,000.
 */
class Tests {
    static final int M = 100_000, T = 500_000;
    static int cases = 0;
    static boolean ticks = false;

    static void requireValid(int n, int[][] meetings) {
        boolean ok = n >= 1 && n <= 100 && meetings.length >= 1 && meetings.length <= M;
        Set<Integer> starts = new HashSet<>();
        for (int[] m : meetings) ok &= m.length == 2 && 0 <= m[0] && m[0] < m[1] && m[1] <= T && starts.add(m[0]);
        if (!ok) throw new IllegalStateException("bad test case: n = " + n + ", " + meetings.length + " meetings");
    }

    static void refuse(int n, int[][] meetings) {
        try {
            requireValid(n, meetings);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(meetings));
    }

    /** One time unit per step: left[r] units remain in room r. */
    static int[] byTicks(int n, int[][] meetings) {
        List<int[]> todo = new ArrayList<>(Arrays.asList(meetings));
        todo.sort((a, b) -> a[0] - b[0]);
        int[] left = new int[n], held = new int[n];
        for (int now = 0; !todo.isEmpty(); now++) {
            for (int r = 0; r < n; r++) {
                if (left[r] == 0 && !todo.isEmpty() && todo.get(0)[0] <= now) {
                    int[] m = todo.remove(0);
                    left[r] = m[1] - m[0];
                    held[r]++;
                }
            }
            for (int r = 0; r < n; r++) if (left[r] > 0) left[r]--;
        }
        return held;
    }

    /** Sorted sets; the entry of a busy room is end * 128 + room. */
    static int[] bySets(int n, int[][] meetings) {
        int[][] sorted = meetings.clone();
        Arrays.sort(sorted, (a, b) -> a[0] - b[0]);
        TreeSet<Integer> free = new TreeSet<>();
        TreeSet<Long> busy = new TreeSet<>();
        for (int r = 0; r < n; r++) free.add(r);
        int[] held = new int[n];
        long now = 0;
        for (int[] m : sorted) {
            now = Math.max(now, m[0]);
            if (free.isEmpty()) now = Math.max(now, busy.first() / 128);
            while (!busy.isEmpty() && busy.first() / 128 <= now) free.add((int) (busy.pollFirst() % 128));
            int r = free.pollFirst();
            held[r]++;
            busy.add((now + m[1] - m[0]) * 128 + r);
        }
        return held;
    }

    static int most(int[] held) {
        int max = 0;
        for (int h : held) max = Math.max(max, h);
        for (int r = 0; ; r++) if (held[r] == max) return r;
    }

    static void check(int n, int[][] meetings, int want) {
        requireValid(n, meetings);
        if (most(bySets(n, meetings)) != want) throw new IllegalStateException("the references differ");
        long total = 0;
        for (int[] m : meetings) total += m[1] - m[0];
        if (ticks && total > 3_000_000) return;
        int[][] given = new int[meetings.length][];
        for (int i = 0; i < given.length; i++) given[i] = meetings[i].clone();
        int got = new Solution().mostBooked(n, given);
        String name = "n = " + n + ", " + (meetings.length > 12 ? meetings.length + " meetings" : Arrays.deepToString(meetings));
        if (got != want) throw new AssertionError(name + ": expected " + want + " but got " + got);
        if (!Arrays.deepEquals(given, meetings)) throw new AssertionError(name + ": the input was changed");
        cases++;
    }

    static void check(int n, int[][] meetings) {
        check(n, meetings, most(bySets(n, meetings)));
    }

    static int[][] random(Random random, int m, int latest, int longest) {
        Set<Integer> starts = new HashSet<>();
        int[][] all = new int[m][];
        for (int i = 0; i < m; ) {
            int start = random.nextInt(latest);
            if (starts.add(start)) all[i++] = new int[] {start, Math.min(T, start + 1 + random.nextInt(longest))};
        }
        return all;
    }

    /** m meetings that start at 0, 1, 2, ... and all end at T. */
    static int[][] longOnes(int m) {
        int[][] all = new int[m][];
        for (int i = 0; i < m; i++) all[i] = new int[] {i, T};
        return all;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("giveRooms")) ticks = true;
        }
        refuse(0, new int[][] {{0, 1}});
        refuse(101, new int[][] {{0, 1}});
        refuse(1, new int[][] {});
        refuse(1, new int[][] {{3, 3}});
        refuse(1, new int[][] {{0, T + 1}});
        refuse(2, new int[][] {{1, 4}, {1, 5}});

        // Examples, dry run, edge cases, traces and mistakes on the page
        check(2, new int[][] {{0, 10}, {1, 5}, {2, 7}, {3, 4}}, 0);
        check(3, new int[][] {{1, 20}, {2, 10}, {3, 5}, {4, 9}, {6, 8}}, 1);
        check(2, new int[][] {{3, 6}, {0, 5}, {10, 12}, {1, 3}, {4, 9}, {2, 4}}, 0);
        check(1, new int[][] {{0, 4}, {1, 3}, {2, 9}}, 0);
        check(4, new int[][] {{5, 6}, {1, 3}}, 0);
        check(3, new int[][] {{0, 7}, {1, 2}, {2, 3}}, 1);
        check(2, new int[][] {{0, 5}, {2, 4}, {3, 8}, {4, 8}, {7, 9}}, 0);
        check(3, new int[][] {{0, 5}, {2, 3}, {5, 13}}, 0);
        check(100, new int[][] {{T - 1, T}}, 0);
        check(2, longOnes(8665), 1);             // around here the end times leave the int range
        check(2, longOnes(8666), 0);
        check(3, longOnes(13_994), 1);

        Random random = new Random(2402);
        for (int t = 0; t < 6000; t++) {
            int latest = 1 + random.nextInt(25);
            int[][] meetings = random(random, 1 + random.nextInt(Math.min(latest, 12)), latest, 1 + random.nextInt(12));
            int n = 1 + random.nextInt(5);
            check(n, meetings, most(byTicks(n, meetings)));
        }
        for (int n : new int[] {1, 2, 3, 99, 100}) {
            int[][] some = random(random, 2000, 3000, 20 * n);
            check(n, some, most(byTicks(n, some)));
        }
        for (int n : new int[] {1, 2, 7, 50, 100}) {
            check(n, longOnes(M));
            check(n, random(random, M, T, 5 * n));
            check(n, random(random, M, T, 10 * n));
            check(n, random(random, M, T, T));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
