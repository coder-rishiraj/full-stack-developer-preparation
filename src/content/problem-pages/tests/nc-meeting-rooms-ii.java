import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Meeting Rooms II page (run by `npm run problems:verify`).
 * LeetCode's version is premium and has no stored tests. So small answers come from a brute force
 * that really looks for a plan: it tries every way to put the meetings into 1, 2, 3, ... rooms.
 * Larger ones are compared with the count in every unit of time or have a known answer.
 * The largest inputs have n = 100,000. Counting at every start (method "runningAt") would need 10^10
 * checks there, so that rung gets n up to 5,000. The input must be unchanged after the call.
 */
class Tests {
    static int cases = 0;

    static boolean slow() {
        for (java.lang.reflect.Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("runningAt")) return true;
        }
        return false;
    }

    static void validate(int[][] intervals) {
        if (intervals.length > 100_000) throw new IllegalStateException("too many meetings: " + intervals.length);
        for (int[] m : intervals) {
            if (m.length != 2 || m[0] < 0 || m[0] >= m[1] || m[1] > 1_000_000) {
                throw new IllegalStateException("bad meeting: " + Arrays.toString(m));
            }
        }
    }

    /** The fewest rooms, by trying every assignment. Does not use the overlap argument. */
    static int byPlans(int[][] m) {
        int rooms = 0;
        while (!fits(m, new int[m.length], 0, rooms)) rooms++;
        return rooms;
    }

    static boolean fits(int[][] m, int[] room, int i, int rooms) {
        if (i == m.length) return true;
        for (int r = 0; r < rooms; r++) {
            boolean free = true;
            for (int j = 0; j < i; j++) {
                if (room[j] == r && Math.min(m[i][1], m[j][1]) > Math.max(m[i][0], m[j][0])) free = false;
            }
            room[i] = r;
            if (free && fits(m, room, i + 1, rooms)) return true;
        }
        return false;
    }

    static int byUnits(int[][] intervals) {
        int[] count = new int[2_000];
        int most = 0;
        for (int[] m : intervals) for (int t = m[0]; t < m[1]; t++) most = Math.max(most, ++count[t]);
        return most;
    }

    static void check(int expected, int[]... intervals) {
        validate(intervals);
        if (intervals.length > 5_000 && slow()) return;
        int[][] before = intervals.clone();
        String text = Arrays.deepToString(intervals);
        int got = new Solution().minMeetingRooms(intervals);
        String shown = text.length() > 300 ? text.substring(0, 300) + "..." : text;
        if (got != expected) throw new AssertionError(shown + ": expected " + expected + " but got " + got);
        for (int i = 0; i < before.length; i++) {
            if (before[i] != intervals[i]) throw new AssertionError("the input was reordered: " + shown);
        }
        if (!text.equals(Arrays.deepToString(intervals))) throw new AssertionError("the input was changed: " + shown);
        cases++;
    }

    static void refuse(int[]... intervals) {
        int before = cases;
        try {
            check(1, intervals);
        } catch (IllegalStateException e) {
            cases = before;
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(intervals));
    }

    public static void main(String[] args) {
        refuse(new int[] {5, 5});
        refuse(new int[] {6, 5});
        refuse(new int[] {-1, 5});
        refuse(new int[] {0, 1_000_001});
        refuse(new int[100_001][]);

        // Examples, dry runs, edge cases and mistakes on the page
        check(2, new int[] {0, 40}, new int[] {5, 10}, new int[] {15, 20});
        check(1, new int[] {4, 9});
        check(3, new int[] {2, 9}, new int[] {0, 5}, new int[] {5, 8}, new int[] {1, 3}, new int[] {8, 10}, new int[] {3, 6});
        check(0);
        check(1, new int[] {0, 8}, new int[] {8, 10});
        check(1, new int[] {8, 10}, new int[] {0, 8});
        check(3, new int[] {3, 5}, new int[] {3, 5}, new int[] {3, 5});
        check(3, new int[] {1, 10}, new int[] {2, 9}, new int[] {3, 8});
        check(2, new int[] {0, 10}, new int[] {1, 2}, new int[] {3, 4});
        check(2, new int[] {0, 10}, new int[] {1, 3}, new int[] {4, 6}, new int[] {7, 9});
        check(2, new int[] {0, 1_000_000}, new int[] {999_999, 1_000_000});
        check(2, new int[] {1, 5}, new int[] {2, 3}, new int[] {3, 4});
        check(2, new int[] {1, 4}, new int[] {2, 6}, new int[] {5, 8});

        // Every list of up to 3 meetings with times 0..4
        List<int[]> all = new ArrayList<>();
        for (int s = 0; s < 5; s++) for (int e = s + 1; e < 5; e++) all.add(new int[] {s, e});
        for (int[] a : all) for (int[] b : all) {
            check(byPlans(new int[][] {a, b}), a.clone(), b.clone());
            for (int[] c : all) check(byPlans(new int[][] {a, b, c}), a.clone(), b.clone(), c.clone());
        }

        // Random small calendars against all plans, larger ones against the count per unit
        Random random = new Random(235);
        for (int t = 0; t < 3_000; t++) {
            int[][] m = random(random, random.nextInt(8), 12, 6);
            int want = byPlans(m);
            if (want != byUnits(m)) throw new IllegalStateException("the brute forces disagree");
            check(want, m);
        }
        for (int t = 0; t < 40; t++) {
            int[][] m = random(random, 1_000, 1_900, 1 + 3 * t);
            check(byUnits(m), m);
        }

        // Large inputs with known answers: all together, one after the other, 250 groups
        for (int n : new int[] {5_000, 100_000}) {
            int[][] together = new int[n][], chain = new int[n][], groups = new int[n][];
            for (int i = 0; i < n; i++) {
                together[i] = new int[] {i, 1_000_000 - i};
                chain[i] = new int[] {10 * (n - 1 - i), 10 * (n - i)};
                int start = i % 250 * 4_000;
                groups[i] = new int[] {start + random.nextInt(2_000), start + 2_000 + random.nextInt(2_001)};
            }
            check(n, together);
            check(1, chain);
            check(n / 250, groups);
        }
        System.out.println("PASS " + cases + " cases");
    }

    static int[][] random(Random random, int n, int starts, int longest) {
        int[][] m = new int[n][];
        for (int i = 0; i < n; i++) {
            int s = random.nextInt(starts);
            m[i] = new int[] {s, Math.min(2_000, s + 1 + random.nextInt(longest))};
        }
        return m;
    }
}
